package com.medicinerobot.tasktracker.vision

import androidx.camera.core.ImageProxy
import com.medicinerobot.tasktracker.task.MovementAnalysis

/**
 * Tek bir kamera karesinin yorumu.
 *
 * [image] yalnız [VisionAnalyzer.analyze] çağrısı boyunca geçerlidir. Analizör kareyi
 * saklamamalıdır; çağıran taraf analiz bitince kareyi kapatır.
 */
data class VisionFrame(
    val timestampMillis: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val image: ImageProxy? = null,
)

fun interface VisionAnalyzer {
    fun analyze(frame: VisionFrame): MovementAnalysis
}
