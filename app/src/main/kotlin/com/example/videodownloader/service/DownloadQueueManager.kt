package com.example.videodownloader.service

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadPausedException
import com.example.videodownloader.data.DownloadQueueStore
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.NetworkConnectivityMonitor
import com.example.videodownloader.data.NetworkTransportStatus
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.PersistedDownloadQueueState
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.formatDownloadError
import com.example.videodownloader.data.isTransientDownloadError
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DownloadQueueState(
  val activeTask: QueuedDownloadTask? = null,
  val pausedTask: PausedDownloadTask? = null,
  val queuedTasks: List<QueuedDownloadTask> = emptyList(),
  val progressPercent: Float = 0f,
  val etaSeconds: Long = -1L,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val lastFailedUrl: String? = null,
  val lastFailedOrigin: DownloadOrigin? = null,
  val completedBannerItem: DownloadedItem? = null,
) {
  val isDownloading: Boolean
    get() = activeTask != null

  val isPaused: Boolean
    get() = activeTask == null && pausedTask != null
}

/** Coordinates sequential execution, pausing, resuming, and cancellation of queued downloads. */
class DownloadQueueManager(
  private val repository: VideoRepository,
  private val engineInitState: StateFlow<EngineInitState>,
  private val scope: CoroutineScope,
  private val onStartForegroundService: () -> Unit = {},
  private val onTaskCompleted: (DownloadedItem) -> Unit = {},
  private val onPausedStateCleared: () -> Unit = {},
  private val onPausedStateShown: (PausedDownloadTask, Int) -> Unit = { _, _ -> },
  private val queueStore: DownloadQueueStore? = null,
  private val networkMonitor: NetworkConnectivityMonitor? = null,
  initialWifiOnly: Boolean = false,
  private val retryDelayMsProvider: (attempt: Int) -> Long = { attempt -> attempt * 2_000L },
) {
  private val stateLock = Any()
  private val _state = MutableStateFlow(DownloadQueueState())
  val state: StateFlow<DownloadQueueState> = _state.asStateFlow()

  private val _completedEvents = Channel<DownloadedItem>(Channel.BUFFERED)
  val completedEvents = _completedEvents.receiveAsFlow()

  @Volatile private var workerJob: Job? = null
  @Volatile private var activeExecutionJob: Job? = null
  @Volatile private var pauseRequestedTaskId: String? = null
  @Volatile private var pauseForWifiTaskId: String? = null
  @Volatile private var pauseForNetworkTaskId: String? = null
  @Volatile private var activeCancelRequestedId: String? = null
  @Volatile private var resumingTaskId: String? = null
  @Volatile private var wifiOnlyEnabled: Boolean = initialWifiOnly

  init {
    restorePersistedQueue()
    observeNetworkChanges()
  }

  fun setWifiOnlyEnabled(enabled: Boolean) {
    wifiOnlyEnabled = enabled
    if (enabled) {
      if (_state.value.activeTask != null && isBlockedByWifiOnly()) {
        pauseActiveForWifi()
      }
    } else if (_state.value.pausedTask?.waitingForWifi == true) {
      resumePaused()
    }
  }

  fun enqueue(options: DownloadRequestOptions) {
    enqueueAll(listOf(options))
  }

  fun enqueueAll(optionsList: List<DownloadRequestOptions>) {
    if (optionsList.isEmpty()) return
    val newTasks =
      optionsList.map { options ->
        QueuedDownloadTask(id = UUID.randomUUID().toString(), options = options)
      }
    val wifiBlocked = isBlockedByWifiOnly()
    var shouldStartWorker = false
    var shownPausedPair: Pair<PausedDownloadTask, Int>? = null

    updateState(persist = true) { current ->
      when {
        current.isPaused -> {
          current.copy(
            queuedTasks = current.queuedTasks + newTasks,
            errorMessage = null,
            lastFailedUrl = null,
            lastFailedOrigin = null,
            statusMessage =
              when {
                current.pausedTask?.waitingForWifi == true ->
                  if (newTasks.size == 1) "Added to queue (waiting for Wi-Fi)"
                  else "Added ${newTasks.size} items (waiting for Wi-Fi)"
                current.pausedTask?.waitingForNetwork == true ->
                  if (newTasks.size == 1) "Added to queue (waiting for network)"
                  else "Added ${newTasks.size} items (waiting for network)"
                newTasks.size == 1 -> "Added to queue (paused)"
                else -> "Added ${newTasks.size} items to queue (paused)"
              },
          )
        }
        wifiBlocked && current.activeTask == null -> {
          val head = newTasks.first()
          val tail = newTasks.drop(1)
          val paused =
            PausedDownloadTask(
              task = head,
              progressPercent = 0f,
              etaSeconds = -1L,
              statusMessage = "Waiting for Wi-Fi",
              waitingForWifi = true,
            )
          shownPausedPair = paused to (current.queuedTasks.size + tail.size)
          current.copy(
            pausedTask = paused,
            queuedTasks = current.queuedTasks + tail,
            progressPercent = 0f,
            etaSeconds = -1L,
            statusMessage = "Waiting for Wi-Fi",
            errorMessage = null,
            lastFailedUrl = null,
            lastFailedOrigin = null,
          )
        }
        else -> {
          shouldStartWorker = true
          current.copy(
            queuedTasks = current.queuedTasks + newTasks,
            errorMessage = null,
            lastFailedUrl = null,
            lastFailedOrigin = null,
            statusMessage =
              when {
                current.activeTask == null && newTasks.size == 1 -> "Preparing download..."
                current.activeTask == null -> "Preparing ${newTasks.size} downloads..."
                newTasks.size == 1 -> "Added to queue"
                else -> "Added ${newTasks.size} items to queue"
              },
          )
        }
      }
    }

    shownPausedPair?.let { (paused, count) -> onPausedStateShown(paused, count) }
    if (shouldStartWorker) {
      onStartForegroundService()
      ensureWorkerRunning()
    }
  }

  fun clearQueued() {
    updateState(persist = true) { it.copy(queuedTasks = emptyList()) }
  }

  fun removeFromQueue(taskId: String) {
    updateState(persist = true) { state ->
      state.copy(queuedTasks = state.queuedTasks.filterNot { it.id == taskId })
    }
  }

  fun pauseActive() {
    pauseActiveInternal(waitingForWifi = false, waitingForNetwork = false)
  }

  private fun pauseActiveForWifi() {
    pauseActiveInternal(waitingForWifi = true, waitingForNetwork = false)
  }

  private fun pauseActiveForNetwork() {
    pauseActiveInternal(waitingForWifi = false, waitingForNetwork = true)
  }

  private fun pauseActiveInternal(
    waitingForWifi: Boolean,
    waitingForNetwork: Boolean,
  ) {
    val active: QueuedDownloadTask
    val execJob: Job?
    val wJob: Job?
    synchronized(stateLock) {
      active = _state.value.activeTask ?: return
      pauseRequestedTaskId = active.id
      pauseForWifiTaskId = if (waitingForWifi) active.id else null
      pauseForNetworkTaskId = if (waitingForNetwork) active.id else null
      execJob = activeExecutionJob
      wJob = workerJob
    }
    repository.pause(active.id)

    if (execJob != null) {
      execJob.cancel()
    } else {
      wJob?.cancel()
      synchronized(stateLock) {
        if (workerJob === wJob) workerJob = null
      }
      markTaskPaused(active, waitingForWifi = waitingForWifi, waitingForNetwork = waitingForNetwork)
    }
  }

  fun resumePaused() {
    val paused = _state.value.pausedTask ?: return
    if (isBlockedByWifiOnly()) {
      updateState(persist = true) { current ->
        val updatedPaused =
          paused.copy(
            statusMessage = "Waiting for Wi-Fi (disable Wi-Fi only in Settings to resume on cellular)",
            waitingForWifi = true,
            waitingForNetwork = false,
          )
        current.copy(
          pausedTask = updatedPaused,
          statusMessage = updatedPaused.statusMessage,
          errorMessage = null,
        )
      }
      return
    }
    pauseRequestedTaskId = null
    pauseForWifiTaskId = null
    pauseForNetworkTaskId = null
    activeCancelRequestedId = null
    resumingTaskId = paused.task.id
    onPausedStateCleared()
    updateState(persist = true) {
      it.copy(
        pausedTask = null,
        queuedTasks = listOf(paused.task) + it.queuedTasks,
        progressPercent = paused.progressPercent,
        etaSeconds = -1L,
        statusMessage = "Resuming download...",
        errorMessage = null,
        lastFailedUrl = null,
        lastFailedOrigin = null,
      )
    }
    onStartForegroundService()
    ensureWorkerRunning()
  }

  fun cancelPaused() {
    val paused = _state.value.pausedTask ?: return
    if (pauseRequestedTaskId == paused.task.id) {
      pauseRequestedTaskId = null
    }
    if (pauseForWifiTaskId == paused.task.id) {
      pauseForWifiTaskId = null
    }
    if (pauseForNetworkTaskId == paused.task.id) {
      pauseForNetworkTaskId = null
    }
    repository.cancel(paused.task.id)
    onPausedStateCleared()
    updateState(persist = true) {
      it.copy(
        pausedTask = null,
        progressPercent = 0f,
        etaSeconds = -1L,
        statusMessage = "Download cancelled",
        errorMessage = null,
        lastFailedUrl = null,
        lastFailedOrigin = null,
      )
    }
    if (_state.value.queuedTasks.isNotEmpty() && !isBlockedByWifiOnly()) {
      onStartForegroundService()
      ensureWorkerRunning()
    } else if (_state.value.queuedTasks.isNotEmpty()) {
      val nextHead = _state.value.queuedTasks.first()
      var shownPausedPair: Pair<PausedDownloadTask, Int>? = null
      updateState(persist = true) { current ->
        val nextPaused =
          PausedDownloadTask(
            task = nextHead,
            progressPercent = 0f,
            etaSeconds = -1L,
            statusMessage = "Waiting for Wi-Fi",
            waitingForWifi = true,
          )
        val remaining = current.queuedTasks.drop(1)
        shownPausedPair = nextPaused to remaining.size
        current.copy(
          pausedTask = nextPaused,
          queuedTasks = remaining,
          statusMessage = "Waiting for Wi-Fi",
        )
      }
      shownPausedPair?.let { (nextPaused, count) -> onPausedStateShown(nextPaused, count) }
    }
  }

  fun cancelActive() {
    val activeId: String
    val execJob: Job?
    val wJob: Job?
    synchronized(stateLock) {
      activeId = _state.value.activeTask?.id ?: return
      activeCancelRequestedId = activeId
      if (pauseRequestedTaskId == activeId) pauseRequestedTaskId = null
      if (pauseForWifiTaskId == activeId) pauseForWifiTaskId = null
      if (pauseForNetworkTaskId == activeId) pauseForNetworkTaskId = null
      execJob = activeExecutionJob
      wJob = workerJob
    }
    repository.cancel(activeId)
    if (execJob != null) {
      execJob.cancel()
    } else {
      wJob?.cancel()
    }
  }

  fun cancelAll() {
    val pausedId = _state.value.pausedTask?.task?.id
    pauseRequestedTaskId = null
    pauseForWifiTaskId = null
    pauseForNetworkTaskId = null
    resumingTaskId = null
    updateState(persist = true) {
      it.copy(
        queuedTasks = emptyList(),
        pausedTask = null,
        statusMessage = if (pausedId != null && it.activeTask == null) "Download cancelled" else it.statusMessage,
      )
    }
    if (pausedId != null) {
      repository.cancel(pausedId)
    }
    onPausedStateCleared()
    cancelActive()
  }

  fun dismissCompletedBanner() {
    updateState { it.copy(completedBannerItem = null) }
  }

  fun clearError() {
    updateState { it.copy(errorMessage = null, lastFailedUrl = null, lastFailedOrigin = null) }
  }

  private fun observeNetworkChanges() {
    val monitor = networkMonitor ?: return
    scope.launch {
      monitor.status.drop(1).collect { status ->
        when (status) {
          NetworkTransportStatus.METERED_OR_MOBILE -> {
            if (wifiOnlyEnabled && _state.value.activeTask != null) {
              pauseActiveForWifi()
            } else if (!wifiOnlyEnabled && _state.value.pausedTask?.waitingForNetwork == true) {
              resumePaused()
            }
          }
          NetworkTransportStatus.UNMETERED_WIFI -> {
            val paused = _state.value.pausedTask
            if (paused != null && (paused.waitingForWifi || paused.waitingForNetwork)) {
              resumePaused()
            }
          }
          NetworkTransportStatus.OFFLINE -> {
            if (_state.value.activeTask != null) {
              pauseActiveForNetwork()
            }
          }
        }
      }
    }
  }

  private fun isBlockedByWifiOnly(): Boolean {
    val monitor = networkMonitor ?: return false
    return wifiOnlyEnabled && monitor.status.value != NetworkTransportStatus.UNMETERED_WIFI
  }

  private fun ensureWorkerRunning() {
    synchronized(stateLock) {
      if (workerJob?.isActive == true) return
      workerJob =
        scope.launch {
          try {
            while (true) {
              if (_state.value.pausedTask != null) break

              var selectedTask: QueuedDownloadTask? = null
              var isResuming = false
              var resumeFloorPercent = 0f
              var blockedHeadForWifi = false
              var shouldBreak = false

              updateState(persist = true) { current ->
                val nextTask = current.queuedTasks.firstOrNull()
                if (nextTask == null) {
                  shouldBreak = true
                  current.copy(activeTask = null)
                } else if (isBlockedByWifiOnly()) {
                  blockedHeadForWifi = true
                  shouldBreak = true
                  current.copy(
                    activeTask = null,
                    pausedTask =
                      PausedDownloadTask(
                        task = nextTask,
                        progressPercent = 0f,
                        etaSeconds = -1L,
                        statusMessage = "Waiting for Wi-Fi",
                        waitingForWifi = true,
                      ),
                    queuedTasks = current.queuedTasks.drop(1),
                    progressPercent = 0f,
                    etaSeconds = -1L,
                    statusMessage = "Waiting for Wi-Fi",
                  )
                } else {
                  selectedTask = nextTask
                  isResuming = (nextTask.id == resumingTaskId)
                  resumeFloorPercent = if (isResuming) current.progressPercent else 0f
                  if (isResuming) {
                    resumingTaskId = null
                  }
                  current.copy(
                    activeTask = nextTask,
                    queuedTasks = current.queuedTasks.drop(1),
                    progressPercent = if (isResuming) current.progressPercent else 0f,
                    etaSeconds = -1L,
                    statusMessage = if (isResuming) "Resuming download..." else "Preparing download...",
                    errorMessage = null,
                  )
                }
              }

              if (shouldBreak || blockedHeadForWifi) break
              val nextTask = selectedTask ?: break

              try {
                val init = engineInitState.first { it !is EngineInitState.Initializing }
                if (init is EngineInitState.Error) {
                  updateState(persist = true) {
                    it.copy(
                      activeTask = null,
                      queuedTasks = emptyList(),
                      statusMessage = null,
                      errorMessage = init.message,
                    )
                  }
                  break
                }
              } catch (_: CancellationException) {
                if (pauseRequestedTaskId == nextTask.id) {
                  markTaskPaused(
                    nextTask,
                    waitingForWifi = (pauseForWifiTaskId == nextTask.id),
                    waitingForNetwork = (pauseForNetworkTaskId == nextTask.id),
                  )
                } else {
                  updateState(
                    persist = true,
                    persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
                  ) {
                    it.copy(
                      activeTask = null,
                      statusMessage = "Download cancelled",
                      errorMessage = null,
                      lastFailedUrl = null,
                      lastFailedOrigin = null,
                    )
                  }
                }
                break
              }

              if (activeCancelRequestedId == nextTask.id) {
                activeCancelRequestedId = null
                updateState(
                  persist = true,
                  persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
                ) {
                  it.copy(
                    activeTask = null,
                    statusMessage = "Download cancelled",
                    errorMessage = null,
                  )
                }
                continue
              }

              runSingleTask(nextTask, resumeFloorPercent)
              if (_state.value.pausedTask != null) break
            }
          } finally {
            synchronized(stateLock) {
              workerJob = null
            }
          }
        }
    }
  }

  private suspend fun runSingleTask(
    task: QueuedDownloadTask,
    initialFloorPercent: Float = 0f,
  ) {
    var currentFloorPercent = initialFloorPercent
    var retryAttempt = 0

    while (true) {
      var awaitingResumeProgress = currentFloorPercent > 0f
      var lastPersistedPercent = currentFloorPercent
      var lastPersistedAtMs = System.currentTimeMillis()
      var completed = false
      var transientFailure: Exception? = null

      val job =
        scope.launch {
          try {
            repository.download(task.options, task.id).collect { event ->
              when (event) {
                is DownloadEvent.Progress -> {
                  val now = System.currentTimeMillis()
                  var shouldPersist = false
                  var computedPercent = _state.value.progressPercent
                  updateState { current ->
                    val incoming = event.progress.percent
                    val nextPercent =
                      when {
                        incoming < 0f -> current.progressPercent
                        awaitingResumeProgress && incoming < currentFloorPercent -> currentFloorPercent
                        else -> {
                          awaitingResumeProgress = false
                          incoming.coerceIn(0f, 100f)
                        }
                      }
                    computedPercent = nextPercent
                    shouldPersist =
                      abs(nextPercent - lastPersistedPercent) >= 1f ||
                        (now - lastPersistedAtMs >= PROGRESS_PERSIST_INTERVAL_MS)
                    current.copy(
                      progressPercent = nextPercent,
                      etaSeconds = event.progress.etaSeconds,
                      statusMessage = event.progress.statusLine.ifBlank { "Downloading..." },
                    )
                  }
                  if (shouldPersist) {
                    lastPersistedPercent = computedPercent
                    lastPersistedAtMs = now
                    persistCurrentState()
                  }
                }
                is DownloadEvent.Completed -> {
                  completed = true
                  updateState(
                    persist = true,
                    persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
                  ) {
                    it.copy(
                      progressPercent = 100f,
                      etaSeconds = 0L,
                      statusMessage = null,
                      lastFailedUrl = null,
                      lastFailedOrigin = null,
                      completedBannerItem = event.item,
                    )
                  }
                  onTaskCompleted(event.item)
                  _completedEvents.trySend(event.item)
                }
              }
            }
          } catch (_: DownloadPausedException) {
            markTaskPaused(
              task,
              waitingForWifi = (pauseForWifiTaskId == task.id),
              waitingForNetwork = (pauseForNetworkTaskId == task.id),
            )
          } catch (_: CancellationException) {
            if (pauseRequestedTaskId == task.id) {
              markTaskPaused(
                task,
                waitingForWifi = (pauseForWifiTaskId == task.id),
                waitingForNetwork = (pauseForNetworkTaskId == task.id),
              )
            } else {
              updateState(
                persist = true,
                persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
              ) {
                it.copy(
                  statusMessage = "Download cancelled",
                  errorMessage = null,
                  lastFailedUrl = null,
                  lastFailedOrigin = null,
                )
              }
            }
          } catch (e: Exception) {
            if (pauseRequestedTaskId == task.id) {
              markTaskPaused(
                task,
                waitingForWifi = (pauseForWifiTaskId == task.id),
                waitingForNetwork = (pauseForNetworkTaskId == task.id),
              )
            } else if (isTransientDownloadError(e) &&
              networkMonitor?.status?.value == NetworkTransportStatus.OFFLINE
            ) {
              markTaskPaused(task, waitingForWifi = false, waitingForNetwork = true)
            } else if (isTransientDownloadError(e) && retryAttempt < MAX_TRANSIENT_RETRIES) {
              transientFailure = e
            } else {
              repository.cancel(task.id)
              updateState(
                persist = true,
                persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
              ) {
                it.copy(
                  statusMessage = null,
                  errorMessage = formatDownloadError(e.message, task.options.url),
                  lastFailedUrl = task.options.pageUrl ?: task.options.url,
                  lastFailedOrigin = task.options.origin,
                )
              }
            }
          }
        }
      synchronized(stateLock) {
        activeExecutionJob = job
        if (pauseRequestedTaskId == task.id || activeCancelRequestedId == task.id) {
          job.cancel()
        }
      }
      job.join()
      synchronized(stateLock) {
        activeExecutionJob = null
      }

      if (completed || _state.value.pausedTask != null || pauseRequestedTaskId == task.id) {
        if (pauseRequestedTaskId == task.id) pauseRequestedTaskId = null
        if (pauseForWifiTaskId == task.id) pauseForWifiTaskId = null
        if (pauseForNetworkTaskId == task.id) pauseForNetworkTaskId = null
        break
      }

      if (transientFailure != null) {
        if (networkMonitor?.status?.value == NetworkTransportStatus.OFFLINE) {
          markTaskPaused(task, waitingForWifi = false, waitingForNetwork = true)
          break
        }
        if (isBlockedByWifiOnly() && networkMonitor?.status?.value == NetworkTransportStatus.METERED_OR_MOBILE) {
          markTaskPaused(task, waitingForWifi = true)
          break
        }
        retryAttempt++
        currentFloorPercent = _state.value.progressPercent
        val delayMs = retryDelayMsProvider(retryAttempt).coerceAtLeast(0L)
        updateState(persist = true) {
          it.copy(
            progressPercent = currentFloorPercent,
            etaSeconds = -1L,
            statusMessage = "Connection interrupted. Retrying ($retryAttempt/$MAX_TRANSIENT_RETRIES)...",
            errorMessage = null,
          )
        }
        val waitJob = scope.launch { delay(delayMs) }
        synchronized(stateLock) {
          activeExecutionJob = waitJob
          if (pauseRequestedTaskId == task.id || activeCancelRequestedId == task.id) {
            waitJob.cancel()
          }
        }
        try {
          waitJob.join()
        } finally {
          synchronized(stateLock) {
            activeExecutionJob = null
          }
        }

        if (pauseRequestedTaskId == task.id) {
          markTaskPaused(
            task,
            waitingForWifi = (pauseForWifiTaskId == task.id),
            waitingForNetwork = (pauseForNetworkTaskId == task.id),
          )
          break
        }
        if (waitJob.isCancelled) {
          updateState(
            persist = true,
            persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
          ) {
            it.copy(
              statusMessage = "Download cancelled",
              errorMessage = null,
              lastFailedUrl = null,
              lastFailedOrigin = null,
            )
          }
          break
        }
        if (networkMonitor?.status?.value == NetworkTransportStatus.OFFLINE) {
          markTaskPaused(task, waitingForWifi = false, waitingForNetwork = true)
          break
        }
        if (isBlockedByWifiOnly() && networkMonitor?.status?.value == NetworkTransportStatus.METERED_OR_MOBILE) {
          markTaskPaused(task, waitingForWifi = true)
          break
        }
        continue
      }

      break
    }
  }

  private fun markTaskPaused(
    task: QueuedDownloadTask,
    waitingForWifi: Boolean = false,
    waitingForNetwork: Boolean = false,
  ) {
    pauseRequestedTaskId = null
    pauseForWifiTaskId = null
    pauseForNetworkTaskId = null
    val statusText =
      when {
        waitingForWifi -> "Paused — waiting for Wi-Fi"
        waitingForNetwork -> "Paused — waiting for connection"
        else -> "Paused"
      }
    updateState(persist = true) {
      it.copy(
        activeTask = null,
        pausedTask =
          PausedDownloadTask(
            task = task,
            progressPercent = it.progressPercent,
            etaSeconds = -1L,
            statusMessage = statusText,
            waitingForWifi = waitingForWifi,
            waitingForNetwork = waitingForNetwork,
          ),
        etaSeconds = -1L,
        statusMessage = statusText,
        errorMessage = null,
      )
    }
  }

  private fun restorePersistedQueue() {
    val restored = runCatching { queueStore?.load() }.getOrNull() ?: return
    val initialPaused =
      when {
        restored.pausedTask != null ->
          restored.pausedTask.copy(
            etaSeconds = -1L,
            statusMessage = restored.pausedTask.statusMessage ?: "Paused",
          )
        restored.activeTask != null ->
          PausedDownloadTask(
            task = restored.activeTask,
            progressPercent = restored.activeProgressPercent.coerceIn(0f, 100f),
            etaSeconds = -1L,
            statusMessage = "Paused after restart",
          )
        restored.queuedTasks.isNotEmpty() ->
          PausedDownloadTask(
            task = restored.queuedTasks.first(),
            progressPercent = 0f,
            etaSeconds = -1L,
            statusMessage = "Paused after restart",
          )
        else -> null
      }
    val initialQueue =
      if (restored.pausedTask == null && restored.activeTask == null && restored.queuedTasks.isNotEmpty()) {
        restored.queuedTasks.drop(1)
      } else {
        restored.queuedTasks
      }
    if (initialPaused == null && initialQueue.isEmpty()) return

    synchronized(stateLock) {
      val next =
        DownloadQueueState(
          pausedTask = initialPaused,
          queuedTasks = initialQueue,
          progressPercent = initialPaused?.progressPercent ?: 0f,
          etaSeconds = -1L,
          statusMessage = initialPaused?.statusMessage,
        )
      _state.value = next
      if (restored.activeTask != null || (restored.pausedTask == null && initialPaused != null)) {
        persistStateLocked(next)
      }
    }
  }

  private fun persistCurrentState() {
    synchronized(stateLock) {
      persistStateLocked(_state.value)
    }
  }

  private inline fun updateState(
    persist: Boolean = false,
    crossinline persistedOverride: (DownloadQueueState) -> DownloadQueueState = { it },
    crossinline transform: (DownloadQueueState) -> DownloadQueueState,
  ) {
    synchronized(stateLock) {
      val next = transform(_state.value)
      _state.value = next
      if (persist) {
        persistStateLocked(persistedOverride(next))
      }
    }
  }

  private fun persistStateLocked(state: DownloadQueueState) {
    val store = queueStore ?: return
    val snapshot =
      PersistedDownloadQueueState(
        activeTask = state.activeTask,
        activeProgressPercent = state.progressPercent.coerceIn(0f, 100f),
        pausedTask = state.pausedTask,
        queuedTasks = state.queuedTasks,
      )
    runCatching {
      if (snapshot.isEmpty) {
        store.clear()
      } else {
        store.save(snapshot)
      }
    }
  }

  private companion object {
    const val PROGRESS_PERSIST_INTERVAL_MS = 3_000L
    const val MAX_TRANSIENT_RETRIES = 3
  }
}
