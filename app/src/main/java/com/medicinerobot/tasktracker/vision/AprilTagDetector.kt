package com.medicinerobot.tasktracker.vision

import android.util.Log
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.DetectorParameters
import org.opencv.objdetect.Objdetect

/** OpenCV ArUco dedektörü ile tag36h11 AprilTag arar. */
class AprilTagDetector {
    private val detector: ArucoDetector?

    init {
        detector = if (ensureOpenCv()) {
            val dictionary = Objdetect.getPredefinedDictionary(Objdetect.DICT_APRILTAG_36h11)
            val parameters = DetectorParameters().apply {
                set_cornerRefinementMethod(Objdetect.CORNER_REFINE_APRILTAG)
            }
            ArucoDetector(dictionary, parameters)
        } else {
            Log.e(TAG, "OpenCV yüklenemedi")
            null
        }
    }

    val ready: Boolean get() = detector != null

    fun detect(frame: GrayFrame): List<DetectedTag> {
        val active = detector ?: return emptyList()
        val image = Mat(frame.height, frame.width, CvType.CV_8UC1)
        val ids = Mat()
        val corners = ArrayList<Mat>()
        return try {
            image.put(0, 0, frame.pixels)
            active.detectMarkers(image, corners, ids)
            if (ids.empty()) {
                emptyList()
            } else {
                buildList {
                    val count = maxOf(ids.rows(), ids.cols())
                    for (i in 0 until count) {
                        val cell = if (ids.rows() >= ids.cols()) ids.get(i, 0) else ids.get(0, i)
                        val id = cell?.getOrNull(0)?.toInt() ?: continue
                        val cornerMat = corners.getOrNull(i) ?: continue
                        val points = readCorners(cornerMat) ?: continue
                        add(DetectedTag(id, points))
                    }
                }
            }
        } catch (error: Exception) {
            Log.e(TAG, "AprilTag tespiti başarısız", error)
            emptyList()
        } finally {
            image.release()
            ids.release()
            corners.forEach { it.release() }
        }
    }

    private fun readCorners(cornerMat: Mat): List<Point2>? {
        if (cornerMat.total() < 4) return null
        val points = ArrayList<Point2>(4)
        for (i in 0 until 4) {
            val cell = when {
                cornerMat.rows() == 1 -> cornerMat.get(0, i)
                cornerMat.cols() == 1 -> cornerMat.get(i, 0)
                else -> cornerMat.get(0, i) ?: cornerMat.get(i, 0)
            } ?: return null
            if (cell.size < 2) return null
            points.add(Point2(cell[0].toFloat(), cell[1].toFloat()))
        }
        return points
    }

    companion object {
        private const val TAG = "AprilTagDetector"

        @Volatile
        private var loaded: Boolean? = null

        fun ensureOpenCv(): Boolean {
            loaded?.let { return it }
            synchronized(this) {
                loaded?.let { return it }
                val ok = OpenCVLoader.initLocal()
                loaded = ok
                return ok
            }
        }
    }
}
