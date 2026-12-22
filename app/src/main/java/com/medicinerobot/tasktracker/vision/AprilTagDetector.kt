package com.medicinerobot.tasktracker.vision

import android.util.Log
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.CLAHE
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.DetectorParameters
import org.opencv.objdetect.Objdetect

/** OpenCV ArUco dedektörü ile tag36h11 AprilTag arar. Küçük ve uzak etiketler için ayarlıdır. */
class AprilTagDetector {
    private val detector: ArucoDetector?
    private val clahe: CLAHE?

    init {
        if (ensureOpenCv()) {
            val dictionary = Objdetect.getPredefinedDictionary(Objdetect.DICT_APRILTAG_36h11)
            val parameters = DetectorParameters().apply {
                set_cornerRefinementMethod(Objdetect.CORNER_REFINE_APRILTAG)
                set_adaptiveThreshWinSizeMin(3)
                set_adaptiveThreshWinSizeMax(43)
                set_adaptiveThreshWinSizeStep(4)
                set_minMarkerPerimeterRate(0.008)
                set_maxMarkerPerimeterRate(4.0)
                set_polygonalApproxAccuracyRate(0.05)
                set_minCornerDistanceRate(0.02)
                set_minDistanceToBorder(1)
                set_minMarkerDistanceRate(0.02)
                set_perspectiveRemovePixelPerCell(3)
                set_aprilTagMinClusterPixels(3)
                set_aprilTagMaxLineFitMse(20f)
                set_aprilTagMinWhiteBlackDiff(4)
            }
            detector = ArucoDetector(dictionary, parameters)
            clahe = Imgproc.createCLAHE(2.5, Size(8.0, 8.0))
        } else {
            Log.e(TAG, "OpenCV yüklenemedi")
            detector = null
            clahe = null
        }
    }

    val ready: Boolean get() = detector != null

    fun detect(frame: GrayFrame): List<DetectedTag> {
        val active = detector ?: return emptyList()
        val image = Mat(frame.height, frame.width, CvType.CV_8UC1)
        val enhanced = Mat()
        val ids = Mat()
        val corners = ArrayList<Mat>()
        return try {
            image.put(0, 0, frame.pixels)
            clahe?.apply(image, enhanced) ?: image.copyTo(enhanced)
            active.detectMarkers(enhanced, corners, ids)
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
            enhanced.release()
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
