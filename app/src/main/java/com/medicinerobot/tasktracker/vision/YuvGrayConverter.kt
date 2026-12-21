package com.medicinerobot.tasktracker.vision

import androidx.camera.core.ImageProxy

/**
 * CameraX YUV_420_888 karesinin Y düzlemini gri görüntüye çevirir ve
 * rotationDegrees ile dik konuma döndürür.
 */
object YuvGrayConverter {
    fun convert(image: ImageProxy, rotationDegrees: Int): GrayFrame {
        val width = image.width
        val height = image.height
        val yPlane = image.planes[0]
        val buffer = yPlane.buffer
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride
        val raw = ByteArray(width * height)
        val row = ByteArray(rowStride)
        for (y in 0 until height) {
            val rowStart = y * rowStride
            buffer.position(rowStart)
            val toRead = minOf(rowStride, buffer.remaining())
            buffer.get(row, 0, toRead)
            var out = y * width
            var input = 0
            repeat(width) {
                raw[out++] = row[input]
                input += pixelStride
            }
        }
        return rotate(GrayFrame(width, height, raw), rotationDegrees)
    }

    fun rotate(frame: GrayFrame, rotationDegrees: Int): GrayFrame {
        val turns = ((rotationDegrees % 360) + 360) % 360
        if (turns == 0) return frame
        val srcW = frame.width
        val srcH = frame.height
        val src = frame.pixels
        return when (turns) {
            90 -> {
                val dst = ByteArray(src.size)
                for (y in 0 until srcH) {
                    for (x in 0 until srcW) {
                        val nx = srcH - 1 - y
                        val ny = x
                        dst[ny * srcH + nx] = src[y * srcW + x]
                    }
                }
                GrayFrame(srcH, srcW, dst)
            }
            180 -> {
                val dst = ByteArray(src.size)
                for (i in src.indices) {
                    dst[src.lastIndex - i] = src[i]
                }
                GrayFrame(srcW, srcH, dst)
            }
            270 -> {
                val dst = ByteArray(src.size)
                for (y in 0 until srcH) {
                    for (x in 0 until srcW) {
                        val nx = y
                        val ny = srcW - 1 - x
                        dst[ny * srcH + nx] = src[y * srcW + x]
                    }
                }
                GrayFrame(srcH, srcW, dst)
            }
            else -> frame
        }
    }
}
