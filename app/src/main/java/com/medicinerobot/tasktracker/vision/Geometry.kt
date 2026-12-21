package com.medicinerobot.tasktracker.vision

import kotlin.math.hypot
import kotlin.math.sqrt

data class Point2(
    val x: Float,
    val y: Float,
) {
    operator fun minus(other: Point2): Point2 = Point2(x - other.x, y - other.y)
    operator fun plus(other: Point2): Point2 = Point2(x + other.x, y + other.y)

    fun length(): Float = hypot(x, y)

    fun normalized(): Point2 {
        val len = length()
        return if (len < 1e-6f) Point2(0f, 1f) else Point2(x / len, y / len)
    }

    fun dot(other: Point2): Float = x * other.x + y * other.y

    fun perp(): Point2 = Point2(-y, x)
}

data class DetectedTag(
    val id: Int,
    val corners: List<Point2>,
) {
    init {
        require(corners.size == 4) { "AprilTag 4 köşe ister" }
    }

    val center: Point2
        get() = Point2(
            corners.map { it.x }.average().toFloat(),
            corners.map { it.y }.average().toFloat(),
        )

    /** Köşe 0-1 üst kenardır; etiket üstü robotun önüne bakacak şekilde yapıştırılır. */
    val forward: Point2
        get() {
            val topMid = Point2(
                (corners[0].x + corners[1].x) / 2f,
                (corners[0].y + corners[1].y) / 2f,
            )
            return (topMid - center).normalized()
        }

    val sidePixels: Float
        get() {
            val sides = listOf(
                (corners[0] - corners[1]).length(),
                (corners[1] - corners[2]).length(),
                (corners[2] - corners[3]).length(),
                (corners[3] - corners[0]).length(),
            )
            return sides.average().toFloat()
        }
}

data class GrayFrame(
    val width: Int,
    val height: Int,
    val pixels: ByteArray,
) {
    init {
        require(pixels.size == width * height)
    }
}

/**
 * Düzlem homografisi. Kaynak piksel, hedef metre.
 * En az 4 eşleşme gerekir; tek zemin etiketi yeter.
 */
class Homography private constructor(
    private val h: DoubleArray,
) {
    fun map(point: Point2): Point2 {
        val x = point.x.toDouble()
        val y = point.y.toDouble()
        val w = h[6] * x + h[7] * y + h[8]
        if (kotlin.math.abs(w) < 1e-12) return Point2(0f, 0f)
        return Point2(
            ((h[0] * x + h[1] * y + h[2]) / w).toFloat(),
            ((h[3] * x + h[4] * y + h[5]) / w).toFloat(),
        )
    }

    companion object {
        fun fromCorrespondences(source: List<Point2>, target: List<Point2>): Homography? {
            if (source.size < 4 || source.size != target.size) return null
            val a = Array(8) { DoubleArray(8) }
            val b = DoubleArray(8)
            for (i in 0 until 4) {
                val sx = source[i].x.toDouble()
                val sy = source[i].y.toDouble()
                val tx = target[i].x.toDouble()
                val ty = target[i].y.toDouble()
                val r1 = i * 2
                val r2 = r1 + 1
                a[r1][0] = sx
                a[r1][1] = sy
                a[r1][2] = 1.0
                a[r1][6] = -tx * sx
                a[r1][7] = -tx * sy
                b[r1] = tx
                a[r2][3] = sx
                a[r2][4] = sy
                a[r2][5] = 1.0
                a[r2][6] = -ty * sx
                a[r2][7] = -ty * sy
                b[r2] = ty
            }
            val solved = solve(a, b) ?: return null
            return Homography(
                doubleArrayOf(
                    solved[0], solved[1], solved[2],
                    solved[3], solved[4], solved[5],
                    solved[6], solved[7], 1.0,
                ),
            )
        }

        private fun solve(matrix: Array<DoubleArray>, rhs: DoubleArray): DoubleArray? {
            val n = rhs.size
            val m = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) matrix[r][c] else rhs[r] } }
            for (col in 0 until n) {
                var pivot = col
                for (row in col + 1 until n) {
                    if (kotlin.math.abs(m[row][col]) > kotlin.math.abs(m[pivot][col])) pivot = row
                }
                if (kotlin.math.abs(m[pivot][col]) < 1e-12) return null
                val tmp = m[col]
                m[col] = m[pivot]
                m[pivot] = tmp
                val diag = m[col][col]
                for (c in col..n) m[col][c] /= diag
                for (row in 0 until n) {
                    if (row == col) continue
                    val factor = m[row][col]
                    for (c in col..n) m[row][c] -= factor * m[col][c]
                }
            }
            return DoubleArray(n) { m[it][n] }
        }
    }
}

fun distance(a: Point2, b: Point2): Float = (a - b).length()

fun headingDeltaDegrees(from: Point2, to: Point2): Float {
    val cross = from.x * to.y - from.y * to.x
    val dot = from.dot(to).coerceIn(-1f, 1f)
    return Math.toDegrees(kotlin.math.atan2(cross.toDouble(), dot.toDouble())).toFloat()
}

fun rms(values: List<Float>): Float {
    if (values.isEmpty()) return 0f
    val sum = values.fold(0.0) { acc, v -> acc + v * v }
    return sqrt(sum / values.size).toFloat()
}
