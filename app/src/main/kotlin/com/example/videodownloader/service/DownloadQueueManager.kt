package com.example.videodownloader.service

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadPausedException
import com.example.videodownloader.data.DownloadQueueStore
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.PersistedDownloadQueueState
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.formatDownloadError
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
  private val queueStore: DownloadQueueStore? = null,
) {
  private val stateLock = Any()
  private val _state = MutableStateFlow(DownloadQueueState())
  val state: StateFlow<DownloadQueueState> = _state.asStateFlow()

  private val _completedEvents = Channel<DownloadedItem>(Channel.BUFFERED)
  val completedEvents = _completedEvents.receiveAsFlow()

  private var workerJob: Job? = null
  private var activeExecutionJob: Job? = null
  @Volatile private var pauseRequestedTaskId: String? = null
  @Volatile private var resumingTaskId: String? = null

  init {
    restorePersistedQueue()
  }

  fun enqueue(options: DownloadRequestOptions) {
    val task = QueuedDownloadTask(id = UUID.randomUUID().toString(), options = options)
    var currentlyPaused = false
    updateState(persist = true) {
      currentlyPaused = it.isPaused
      it.copy(
        queuedTasks = it.queuedTasks + task,
        errorMessage = null,
        lastFailedUrl = null,
        statusMessage =
          when {
            currentlyPaused -> "Added to queue (paused)"
            it.activeTask == null -> "Preparing download..."
            else -> "Added to queue"
          },
      )
    }
    if (!currentlyPaused) {
      onStartForegroundService()
      ensureWorkerRunning()
    }
  }

  fun enqueueAll(optionsList: List<DownloadRequestOptions>) {
    if (optionsList.isEmpty()) return
    val newTasks =
      optionsList.map { options ->
        QueuedDownloadTask(id = UUID.randomUUID().toString(), options = options)
      }
    var currentlyPaused = false
    updateState(persist = true) {
      currentlyPaused = it.isPaused
      it.copy(
        queuedTasks = it.queuedTasks + newTasks,
        errorMessage = null,
        lastFailedUrl = null,
        statusMessage =
          when {
            currentlyPaused -> "Added ${newTasks.size} items to queue (paused)"
            it.activeTask == null -> "Preparing ${newTasks.size} downloads..."
            else -> "Added ${newTasks.size} items to queue"
          },
      )
    }
    if (!currentlyPaused) {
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
    val current = _state.value
    val active = current.activeTask ?: return
    pauseRequestedTaskId = active.id
    repository.pause(active.id)

    val execJob = activeExecutionJob
    if (execJob != null) {
      execJob.cancel()
    } else {
      workerJob?.cancel()
      workerJob = null
      updateState(persist = true) {
        it.copy(
          activeTask = null,
          pausedTask =
            PausedDownloadTask(
              task = active,
              progressPercent = current.progressPercent,
              etaSeconds = -1L,
              statusMessage = "Paused",
            ),
          etaSeconds = -1L,
          statusMessage = "Paused",
        )
      }
    }
  }

  fun resumePaused() {
    val paused = _state.value.pausedTask ?: return
    pauseRequestedTaskId = null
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
      )
    }
    if (_state.value.queuedTasks.isNotEmpty()) {
      onStartForegroundService()
      ensureWorkerRunning()
    }
  }

  fun cancelActive() {
    val activeId = _state.value.activeTask?.id ?: return
    if (pauseRequestedTaskId == activeId) {
      pauseRequestedTaskId = null
    }
    repository.cancel(activeId)
    activeExecutionJob?.cancel()
  }

  fun cancelAll() {
    val pausedId = _state.value.pausedTask?.task?.id
    pauseRequestedTaskId = null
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
    updateState { it.copy(errorMessage = null, lastFailedUrl = null) }
  }

  private fun ensureWorkerRunning() {
    if (workerJob?.isActive == true) return
    workerJob =
      scope.launch {
        while (true) {
          if (_state.value.pausedTask != null) break
          var selectedTask: QueuedDownloadTask? = null
          var isResuming = false
          var resumeFloorPercent = 0f

          updateState(persist = true) { current ->
            val nextTask = current.queuedTasks.firstOrNull()
            if (nextTask == null) {
              current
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

          val nextTask = selectedTask ?: break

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

          runSingleTask(nextTask, resumeFloorPercent)
          if (_state.value.pausedTask != null) break
        }
        updateState(persist = true) { it.copy(activeTask = null) }
      }
  }

  private suspend fun runSingleTask(
    task: QueuedDownloadTask,
    resumeFloorPercent: Float = 0f,
  ) {
    var awaitingResumeProgress = resumeFloorPercent > 0f
    var lastPersistedPercent = resumeFloorPercent
    var lastPersistedAtMs = System.currentTimeMillis()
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
                      awaitingResumeProgress && incoming < resumeFloorPercent -> resumeFloorPercent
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
                updateState(
                  persist = true,
                  persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
                ) {
                  it.copy(
                    progressPercent = 100f,
                    etaSeconds = 0L,
                    statusMessage = null,
                    lastFailedUrl = null,
                    completedBannerItem = event.item,
                  )
                }
                onTaskCompleted(event.item)
                _completedEvents.trySend(event.item)
              }
            }
          }
        } catch (_: DownloadPausedException) {
          markTaskPaused(task)
        } catch (_: CancellationException) {
          if (pauseRequestedTaskId == task.id) {
            markTaskPaused(task)
          } else {
            updateState(
              persist = true,
              persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
            ) {
              it.copy(
                statusMessage = "Download cancelled",
                errorMessage = null,
                lastFailedUrl = null,
              )
            }
          }
        } catch (e: Exception) {
          if (pauseRequestedTaskId == task.id) {
            markTaskPaused(task)
          } else {
            updateState(
              persist = true,
              persistedOverride = { it.copy(activeTask = null, progressPercent = 0f) },
            ) {
              it.copy(
                statusMessage = null,
                errorMessage = formatDownloadError(e.message, task.options.url),
                lastFailedUrl = task.options.pageUrl ?: task.options.url,
              )
            }
          }
        }
      }
    activeExecutionJob = job
    job.join()
    activeExecutionJob = null
    if (pauseRequestedTaskId == task.id) {
      pauseRequestedTaskId = null
    }
  }

  private fun markTaskPaused(task: QueuedDownloadTask) {
    pauseRequestedTaskId = null
    updateState(persist = true) {
      it.copy(
        activeTask = null,
        pausedTask =
          PausedDownloadTask(
            task = task,
            progressPercent = it.progressPercent,
            etaSeconds = -1L,
            statusMessage = "Paused",
          ),
        etaSeconds = -1L,
        statusMessage = "Paused",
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
  }
}
