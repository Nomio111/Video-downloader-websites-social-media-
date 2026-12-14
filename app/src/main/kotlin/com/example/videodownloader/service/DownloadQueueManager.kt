package com.example.videodownloader.service

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadPausedException
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.formatDownloadError
import java.util.UUID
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
) {
  private val _state = MutableStateFlow(DownloadQueueState())
  val state: StateFlow<DownloadQueueState> = _state.asStateFlow()

  private val _completedEvents = Channel<DownloadedItem>(Channel.BUFFERED)
  val completedEvents = _completedEvents.receiveAsFlow()

  private var workerJob: Job? = null
  private var activeExecutionJob: Job? = null
  @Volatile private var pauseRequestedTaskId: String? = null
  @Volatile private var resumingTaskId: String? = null

  fun enqueue(options: DownloadRequestOptions) {
    val task = QueuedDownloadTask(id = UUID.randomUUID().toString(), options = options)
    val currentlyPaused = _state.value.isPaused
    _state.update {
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

  fun removeFromQueue(taskId: String) {
    _state.update { state ->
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
      _state.update {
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
    _state.update {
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
    _state.update {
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
    _state.update {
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
    _state.update { it.copy(completedBannerItem = null) }
  }

  fun clearError() {
    _state.update { it.copy(errorMessage = null, lastFailedUrl = null) }
  }

  private fun ensureWorkerRunning() {
    if (workerJob?.isActive == true) return
    workerJob =
      scope.launch {
        while (true) {
          if (_state.value.pausedTask != null) break
          val nextTask = _state.value.queuedTasks.firstOrNull() ?: break
          val isResuming = (nextTask.id == resumingTaskId)
          val resumeFloorPercent = if (isResuming) _state.value.progressPercent else 0f
          if (isResuming) {
            resumingTaskId = null
          }

          _state.update {
            it.copy(
              activeTask = nextTask,
              queuedTasks = it.queuedTasks.drop(1),
              progressPercent = if (isResuming) it.progressPercent else 0f,
              etaSeconds = -1L,
              statusMessage = if (isResuming) "Resuming download..." else "Preparing download...",
              errorMessage = null,
            )
          }

          val init = engineInitState.first { it !is EngineInitState.Initializing }
          if (init is EngineInitState.Error) {
            _state.update {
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
        _state.update { it.copy(activeTask = null) }
      }
  }

  private suspend fun runSingleTask(
    task: QueuedDownloadTask,
    resumeFloorPercent: Float = 0f,
  ) {
    var awaitingResumeProgress = resumeFloorPercent > 0f
    val job =
      scope.launch {
        try {
          repository.download(task.options, task.id).collect { event ->
            when (event) {
              is DownloadEvent.Progress -> {
                _state.update {
                  val incoming = event.progress.percent
                  val nextPercent =
                    when {
                      incoming < 0f -> it.progressPercent
                      awaitingResumeProgress && incoming < resumeFloorPercent -> resumeFloorPercent
                      else -> {
                        awaitingResumeProgress = false
                        incoming.coerceIn(0f, 100f)
                      }
                    }
                  it.copy(
                    progressPercent = nextPercent,
                    etaSeconds = event.progress.etaSeconds,
                    statusMessage = event.progress.statusLine.ifBlank { "Downloading..." },
                  )
                }
              }
              is DownloadEvent.Completed -> {
                _state.update {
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
            _state.update {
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
            _state.update {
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
    _state.update {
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
}
