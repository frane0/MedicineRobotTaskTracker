package com.medicinerobot.tasktracker.vision

import com.medicinerobot.tasktracker.task.Movement
import com.medicinerobot.tasktracker.task.TravelDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagSceneTrackerTest {

    @Test
    fun noRobotTag_isUnmeasured() {
        val tracker = TagSceneTracker()
        val sample = tracker.track(emptyList())
        assertFalse(sample.measured)
        assertEquals(Movement.UNMEASURED, sample.movement)
        assertEquals(0f, sample.displacementMeters, 0.0001f)
        assertNull(sample.loadSecure)
    }

    @Test
    fun firstRobotSighting_isMeasuredWithoutDistance() {
        val tracker = TagSceneTracker()
        val sample = tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f)))
        assertTrue(sample.measured)
        assertEquals(Movement.STATIC, sample.movement)
        assertEquals(0f, sample.displacementMeters, 0.0001f)
        assertTrue(sample.robotTagSeen)
    }

    @Test
    fun forwardMotion_accumulatesAlongTagHeading() {
        val tracker = TagSceneTracker()
        tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 240f)))
        val moved = tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 160f)))
        assertTrue(moved.measured)
        assertEquals(TravelDirection.FORWARD, moved.direction)
        assertEquals(Movement.MOVING_FORWARD, moved.movement)
        assertTrue(moved.displacementMeters > 0.05f)
    }

    @Test
    fun balanceJitter_staysInsideDeadband() {
        val tracker = TagSceneTracker(deadbandMeters = 0.02f)
        tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f)))
        val jitter = tracker.track(listOf(floorTag(), robotTag(cx = 201f, cy = 200.5f)))
        assertEquals(Movement.STATIC, jitter.movement)
        assertEquals(0f, jitter.displacementMeters, 0.0001f)
    }

    @Test
    fun missingFloor_stillMeasuresWithRobotScale() {
        val tracker = TagSceneTracker()
        val first = tracker.track(listOf(robotTag(cx = 120f, cy = 120f)))
        val second = tracker.track(listOf(robotTag(cx = 120f, cy = 15f)))
        assertTrue(first.measured)
        assertTrue(second.measured)
        assertEquals(0.65f, second.confidence, 0.001f)
        assertTrue(second.displacementMeters > 0.05f)
    }

    @Test
    fun boxLeavingRobot_marksLoadDropped() {
        val tracker = TagSceneTracker()
        tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f), boxTag(cx = 200f, cy = 200f)))
        val dropped = tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f), boxTag(cx = 500f, cy = 200f)))
        assertEquals(false, dropped.loadSecure)
    }

    @Test
    fun briefRobotLoss_keepsMeasurement() {
        val tracker = TagSceneTracker(holdFrames = 3)
        tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f)))
        val held = tracker.track(listOf(floorTag()))
        assertTrue(held.measured)
        assertTrue(held.robotTagSeen)
        assertEquals(0f, held.displacementMeters, 0.0001f)
    }

    @Test
    fun longRobotLoss_becomesUnmeasured() {
        val tracker = TagSceneTracker(holdFrames = 2)
        tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f)))
        tracker.track(listOf(floorTag()))
        tracker.track(listOf(floorTag()))
        val lost = tracker.track(listOf(floorTag()))
        assertFalse(lost.measured)
        assertFalse(lost.robotTagSeen)
    }

    @Test
    fun briefBoxFlicker_doesNotDropLoad() {
        val tracker = TagSceneTracker(holdFrames = 4, boxLostFrames = 6)
        tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f), boxTag(cx = 200f, cy = 200f)))
        repeat(5) {
            val sample = tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f)))
            assertEquals(true, sample.loadSecure)
        }
    }

    @Test
    fun boxNeverSeen_leavesLoadUnknown() {
        val tracker = TagSceneTracker()
        val sample = tracker.track(listOf(floorTag(), robotTag(cx = 200f, cy = 200f)))
        assertNull(sample.loadSecure)
    }

    @Test
    fun stationNearRobot_reportsDocked() {
        val tracker = TagSceneTracker()
        val sample = tracker.track(
            listOf(
                floorTag(),
                robotTag(cx = 200f, cy = 200f),
                stationTag(cx = 210f, cy = 205f),
            ),
        )
        assertEquals(true, sample.dockedVisually)
    }

    @Test
    fun homography_mapsFloorCornersToMeters() {
        val tag = floorTag()
        val size = TagIds.FLOOR_SIZE_METERS
        val homography = Homography.fromCorrespondences(
            tag.corners,
            listOf(Point2(0f, 0f), Point2(size, 0f), Point2(size, size), Point2(0f, size)),
        )
        requireNotNull(homography)
        val mapped = homography.map(tag.corners[2])
        assertEquals(size, mapped.x, 0.001f)
        assertEquals(size, mapped.y, 0.001f)
    }

    private fun floorTag() = square(TagIds.FLOOR_FIRST, cx = 80f, cy = 80f, side = 100f)

    private fun robotTag(cx: Float, cy: Float) = square(TagIds.ROBOT, cx, cy, side = 80f)

    private fun boxTag(cx: Float, cy: Float) = square(TagIds.BOX, cx, cy, side = 36f)

    private fun stationTag(cx: Float, cy: Float) = square(TagIds.STATION, cx, cy, side = 80f)

    private fun square(id: Int, cx: Float, cy: Float, side: Float): DetectedTag {
        val h = side / 2f
        return DetectedTag(
            id = id,
            corners = listOf(
                Point2(cx - h, cy - h),
                Point2(cx + h, cy - h),
                Point2(cx + h, cy + h),
                Point2(cx - h, cy + h),
            ),
        )
    }
}
