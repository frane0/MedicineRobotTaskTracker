package com.medicinerobot.tasktracker.task

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.medicinerobot.tasktracker.robot.RobotConnection
import com.medicinerobot.tasktracker.robot.RobotStatus
import com.medicinerobot.tasktracker.vision.AprilTagVisionAnalyzer
import com.medicinerobot.tasktracker.vision.VisionAnalyzer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class TaskPhase {
    SELECT,
    RUNNING,
    RESULT,
}

data class TaskUiState(
    val phase: TaskPhase = TaskPhase.SELECT,
    val task: TaskType? = null,
    val metrics: TaskMetrics? = null,
    val vision: MovementAnalysis? = null,
    val result: TaskResult? = null,
    val savedPath: String? = null,
    val videoPath: String? = null,
    val videoNote: String? = null,
    val recording: Boolean = false,
    val recordingFile: File? = null,
    val records: List<SavedResult> = emptyList(),
    val connected: Boolean = false,
    val tiltDegrees: Float? = null,
    val batteryPercent: Int? = null,
    val charging: Boolean? = null,
    val statusAtMillis: Long = 0L,
)

class TaskViewModel(application: Application) : AndroidViewModel(application) {

    /**
     * Görüntü işleme bağlama noktası. AprilTag analizörü kamera karelerini okur.
     */
    private val tagAnalyzer = AprilTagVisionAnalyzer()
    val analyzer: VisionAnalyzer = tagAnalyzer

    private val store = JsonResultStore.from(application)
    private val _uiState = MutableStateFlow(TaskUiState(records = store.loadAll()))
    val uiState: StateFlow<TaskUiState> = _uiState.asStateFlow()

    private var evaluation: ActiveEvaluation? = null
    private var ticker: Job? = null

    fun onRobotSample(connection: RobotConnection, status: RobotStatus?, statusAtMillis: Long) {
        val connected = connection is RobotConnection.Connected
        if (connected && status != null) {
            evaluation?.onTelemetry(
                RobotSample(
                    tiltDegrees = status.angleRoll.toFloat(),
                    batteryPercent = status.batteryPercent,
                    charging = status.charging,
                    leftPwm = status.leftPwm,
                    rightPwm = status.rightPwm,
                ),
                System.currentTimeMillis(),
            )
        }
        _uiState.update {
            it.copy(
                connected = connected,
                tiltDegrees = status?.angleRoll?.toFloat(),
                batteryPercent = status?.batteryPercent,
                charging = status?.charging,
                statusAtMillis = if (status == null) 0L else statusAtMillis,
            )
        }
    }

    fun onVision(sample: MovementAnalysis) {
        evaluation?.onVision(sample)
        _uiState.update { it.copy(vision = sample) }
    }

    fun startTask(type: TaskType) {
        ticker?.cancel()
        tagAnalyzer.reset()
        val now = System.currentTimeMillis()
        val video = store.videoFile(now)
        evaluation = ActiveEvaluation(type, now)
        _uiState.update {
            it.copy(
                phase = TaskPhase.RUNNING,
                task = type,
                metrics = null,
                vision = null,
                result = null,
                savedPath = null,
                videoPath = null,
                videoNote = null,
                recording = true,
                recordingFile = video,
            )
        }
        ticker = viewModelScope.launch {
            while (isActive) {
                val nowTick = System.currentTimeMillis()
                val current = evaluation
                if (current != null) {
                    val metrics = current.tick(nowTick)
                    if (current.isComplete) {
                        finish(nowTick, userStopped = false)
                        return@launch
                    }
                    _uiState.update { it.copy(metrics = metrics) }
                }
                delay(TICK_MS)
            }
        }
    }

    fun endTask() {
        finish(System.currentTimeMillis(), userStopped = true)
    }

    fun markLoadDropped() {
        evaluation?.markLoadDropped()
        finish(System.currentTimeMillis(), userStopped = false)
    }

    fun onVideoFinalized(file: File?) {
        val path = file?.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        _uiState.update {
            it.copy(
                videoPath = path ?: it.videoPath,
                videoNote = if (path == null && it.videoNote == null) {
                    "Video kaydı yazılamadı"
                } else {
                    it.videoNote
                },
                records = store.loadAll(),
            )
        }
    }

    fun onVideoUnavailable(reason: String) {
        _uiState.update { it.copy(videoNote = reason, recording = false) }
    }

    fun newTest() {
        tagAnalyzer.reset()
        _uiState.update {
            it.copy(
                phase = TaskPhase.SELECT,
                task = null,
                metrics = null,
                vision = null,
                result = null,
                savedPath = null,
                videoPath = null,
                videoNote = null,
                recording = false,
                recordingFile = null,
            )
        }
    }

    override fun onCleared() {
        ticker?.cancel()
        super.onCleared()
    }

    private fun finish(now: Long, userStopped: Boolean) {
        val current = evaluation ?: return
        evaluation = null
        val result = current.finish(now, userStopped)
        val file = store.save(result)
        _uiState.update {
            it.copy(
                phase = TaskPhase.RESULT,
                result = result,
                savedPath = file.absolutePath,
                records = store.loadAll(),
                metrics = null,
                recording = false,
            )
        }
        ticker?.cancel()
        ticker = null
    }

    private companion object {
        const val TICK_MS = 200L
    }
}
