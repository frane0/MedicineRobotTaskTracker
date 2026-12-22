package com.medicinerobot.tasktracker.ui

import android.hardware.camera2.CaptureRequest
import android.util.Log
import android.util.Range
import android.util.Size
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.medicinerobot.tasktracker.task.MovementAnalysis
import com.medicinerobot.tasktracker.vision.VisionAnalyzer
import com.medicinerobot.tasktracker.vision.VisionFrame
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Telefon kamerasını önizleme, analiz ve isteğe bağlı video kaydına bağlar.
 * Analiz kamera iş parçacığında biter; arayüz güncellemesi ana iş parçacığına taşınır.
 * Analizör kareyi saklamamalıdır. Ses kaydı yoktur.
 */
@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun TaskCameraPreview(
    analyzer: VisionAnalyzer,
    onAnalysis: (MovementAnalysis) -> Unit,
    recording: Boolean,
    outputFile: File?,
    onVideoFinalized: (File?) -> Unit,
    onVideoUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentAnalyzer by rememberUpdatedState(analyzer)
    val currentOnAnalysis by rememberUpdatedState(onAnalysis)
    val currentOnVideoFinalized by rememberUpdatedState(onVideoFinalized)
    val currentOnVideoUnavailable by rememberUpdatedState(onVideoUnavailable)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val recorder = remember {
        Recorder.Builder()
            .setQualitySelector(
                QualitySelector.fromOrderedList(
                    listOf(Quality.HD, Quality.SD),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                ),
            )
            .build()
    }
    val videoCapture = remember { VideoCapture.withOutput(recorder) }
    val activeRecording = remember { AtomicReference<Recording?>(null) }
    var videoBound by remember { mutableStateOf(false) }
    var cameraBound by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            val provider = runCatching { cameraProviderFuture.get() }.getOrElse { error ->
                Log.e(TAG, "Kamera sağlayıcısı alınamadı", error)
                cameraError = "Kamera açılamadı"
                return@addListener
            }
            val analysisResolution = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1920, 1080),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    ),
                )
                .build()
            val previewBuilder = Preview.Builder()
                .setResolutionSelector(analysisResolution)
            Camera2Interop.Extender(previewBuilder)
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO,
                )
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                    Range(24, 30),
                )
            val preview = previewBuilder.build().also { useCase ->
                useCase.surfaceProvider = previewView.surfaceProvider
            }
            val analysisBuilder = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .setResolutionSelector(analysisResolution)
            Camera2Interop.Extender(analysisBuilder)
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO,
                )
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                    Range(24, 30),
                )
            val analysis = analysisBuilder.build()
            Log.i(TAG, "Analiz çözünürlüğü 1920x1080 hedefleniyor")
            analysis.setAnalyzer(executor) { image ->
                try {
                    val frame = VisionFrame(
                        timestampMillis = System.currentTimeMillis(),
                        width = image.width,
                        height = image.height,
                        rotationDegrees = image.imageInfo.rotationDegrees,
                        image = image,
                    )
                    val result = currentAnalyzer.analyze(frame)
                    mainExecutor.execute { currentOnAnalysis(result) }
                } catch (error: Exception) {
                    Log.e(TAG, "Kare analiz edilemedi", error)
                } finally {
                    image.close()
                }
            }
            try {
                provider.unbindAll()
                try {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                        videoCapture,
                    )
                    videoBound = true
                } catch (error: Exception) {
                    Log.w(TAG, "Video ile birlikte bağlanamadı, önizleme ve analiz kullanılacak", error)
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                    videoBound = false
                    currentOnVideoUnavailable("Bu cihazda video kaydı kamera ile birlikte açılamadı")
                }
                cameraError = null
                cameraBound = true
            } catch (error: Exception) {
                Log.e(TAG, "Kamera bağlanamadı", error)
                cameraError = "Kamera açılamadı"
                cameraBound = false
            }
        }, mainExecutor)
        onDispose {
            runCatching { activeRecording.getAndSet(null)?.stop() }
            runCatching {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            }
            executor.shutdown()
        }
    }

    LaunchedEffect(recording, outputFile, cameraBound, videoBound) {
        if (!cameraBound) return@LaunchedEffect
        if (recording && outputFile != null) {
            if (!videoBound) {
                currentOnVideoUnavailable("Bu cihazda video kaydı kamera ile birlikte açılamadı")
                return@LaunchedEffect
            }
            if (activeRecording.get() != null) return@LaunchedEffect
            outputFile.parentFile?.mkdirs()
            val pending = recorder.prepareRecording(
                context,
                FileOutputOptions.Builder(outputFile).build(),
            )
            val started = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    activeRecording.set(null)
                    if (event.hasError()) {
                        Log.e(TAG, "Video kaydı hata ile bitti: ${event.error}")
                        currentOnVideoFinalized(null)
                    } else {
                        currentOnVideoFinalized(outputFile)
                    }
                }
            }
            activeRecording.set(started)
        } else {
            activeRecording.getAndSet(null)?.stop()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
        cameraError?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

private const val TAG = "TaskCameraPreview"
