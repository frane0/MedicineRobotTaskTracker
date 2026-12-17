package com.medicinerobot.tasktracker.ui

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import java.util.concurrent.Executors

/**
 * Telefon kamerasını önizleme ve analiz kullanımına bağlar.
 * Analiz kamera iş parçacığında biter; arayüz güncellemesi ana iş parçacığına taşınır.
 * Analizör kareyi saklamamalıdır.
 */
@Composable
fun TaskCameraPreview(
    analyzer: VisionAnalyzer,
    onAnalysis: (MovementAnalysis) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentAnalyzer by rememberUpdatedState(analyzer)
    val currentOnAnalysis by rememberUpdatedState(onAnalysis)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    var cameraError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            val provider = runCatching { cameraProviderFuture.get() }.getOrElse { error ->
                Log.e(TAG, "Kamera sağlayıcısı alınamadı", error)
                cameraError = "Kamera açılamadı"
                return@addListener
            }
            val preview = Preview.Builder().build().also { useCase ->
                useCase.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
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
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
                cameraError = null
            } catch (error: Exception) {
                Log.e(TAG, "Kamera bağlanamadı", error)
                cameraError = "Kamera açılamadı"
            }
        }, mainExecutor)
        onDispose {
            runCatching {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            }
            executor.shutdown()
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
