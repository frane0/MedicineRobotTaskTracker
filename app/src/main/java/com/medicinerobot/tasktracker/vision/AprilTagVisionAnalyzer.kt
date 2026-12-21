package com.medicinerobot.tasktracker.vision

import com.medicinerobot.tasktracker.task.Movement
import com.medicinerobot.tasktracker.task.MovementAnalysis

/**
 * Kamera karesinden AprilTag okur ve görev katmanının beklediği ölçümü üretir.
 * Kare yalnız [analyze] boyunca geçerlidir.
 */
class AprilTagVisionAnalyzer(
    private val detector: AprilTagDetector = AprilTagDetector(),
    private val tracker: TagSceneTracker = TagSceneTracker(),
) : VisionAnalyzer {

    fun reset() {
        tracker.reset()
    }

    override fun analyze(frame: VisionFrame): MovementAnalysis {
        val image = frame.image ?: return unmeasured()
        if (!detector.ready) return unmeasured()
        val gray = YuvGrayConverter.convert(image, frame.rotationDegrees)
        val tags = detector.detect(gray)
        return tracker.track(tags)
    }

    private fun unmeasured() = MovementAnalysis(
        movement = Movement.UNMEASURED,
        direction = null,
        confidence = 0f,
        loadSecure = null,
        displacementMeters = 0f,
        measured = false,
    )
}
