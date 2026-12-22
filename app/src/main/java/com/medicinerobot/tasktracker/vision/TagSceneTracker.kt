package com.medicinerobot.tasktracker.vision

import com.medicinerobot.tasktracker.task.Movement
import com.medicinerobot.tasktracker.task.MovementAnalysis
import com.medicinerobot.tasktracker.task.TravelDirection
import kotlin.math.abs

/**
 * Tespit edilen etiketlerden hareket, mesafe, kutu ve istasyon bilgisi üretir.
 * OpenCV kullanmaz; birim testleri sahte köşelerle çalışır.
 */
class TagSceneTracker(
    private val deadbandMeters: Float = 0.02f,
    private val boxNearMeters: Float = 0.18f,
    private val boxFarMeters: Float = 0.28f,
    private val dockMeters: Float = 0.30f,
    private val boxLostFrames: Int = 30,
    private val holdFrames: Int = 15,
) {
    private var lastRobot: Point2? = null
    private var lastHeading: Point2? = null
    private var lastHeadingDelta = 0f
    private var boxSeen = false
    private var boxMissing = 0
    private var loadSecure: Boolean? = null
    private val lastTags = mutableMapOf<Int, DetectedTag>()
    private val missCount = mutableMapOf<Int, Int>()

    fun reset() {
        lastRobot = null
        lastHeading = null
        lastHeadingDelta = 0f
        boxSeen = false
        boxMissing = 0
        loadSecure = null
        lastTags.clear()
        missCount.clear()
    }

    fun track(tags: List<DetectedTag>): MovementAnalysis {
        val held = withHold(tags)
        val byId = held.associateBy { it.id }
        val robot = byId[TagIds.ROBOT]
        val floor = held.filter { TagIds.isFloor(it.id) }.minByOrNull { it.id }
        val box = byId[TagIds.BOX]
        val station = byId[TagIds.STATION]
        val mapper = planeMapper(floor, robot)
        val load = updateLoad(robot, box, mapper)
        val docked = docked(robot, station, mapper)

        if (robot == null || mapper == null) {
            lastRobot = null
            lastHeading = null
            return unmeasured(load, docked, robotSeen = robot != null)
        }

        val robotWorld = mapper.map(robot.center)
        val heading = mapHeading(mapper, robot)
        val previous = lastRobot
        val previousHeading = lastHeading
        lastRobot = robotWorld
        lastHeading = heading

        if (previous == null || previousHeading == null) {
            return measuredSample(
                movement = Movement.STATIC,
                direction = null,
                confidence = mapper.confidence,
                load = load,
                step = 0f,
                robotWorld = robotWorld,
                docked = docked,
            )
        }

        val delta = robotWorld - previous
        val rawStep = delta.length()
        val headingDelta = headingDeltaDegrees(previousHeading, heading)
        val reversing = lastHeadingDelta != 0f && headingDelta != 0f &&
            lastHeadingDelta.sign() != headingDelta.sign()
        lastHeadingDelta = headingDelta

        val step = if (rawStep < deadbandMeters) 0f else rawStep
        val movement: Movement
        val direction: TravelDirection?
        if (step == 0f) {
            when {
                abs(headingDelta) >= 10f && reversing -> {
                    movement = Movement.RECOVERING
                    direction = null
                }
                abs(headingDelta) >= 8f -> {
                    movement = if (headingDelta > 0f) Movement.TURNING_LEFT else Movement.TURNING_RIGHT
                    direction = if (headingDelta > 0f) TravelDirection.LEFT else TravelDirection.RIGHT
                }
                else -> {
                    movement = Movement.STATIC
                    direction = null
                }
            }
        } else {
            val forward = previousHeading
            val right = forward.perp()
            val along = delta.dot(forward)
            val lateral = delta.dot(right)
            direction = if (abs(along) >= abs(lateral)) {
                if (along >= 0f) TravelDirection.FORWARD else TravelDirection.BACK
            } else {
                if (lateral >= 0f) TravelDirection.RIGHT else TravelDirection.LEFT
            }
            movement = when (direction) {
                TravelDirection.FORWARD -> Movement.MOVING_FORWARD
                TravelDirection.BACK -> Movement.MOVING_BACK
                TravelDirection.LEFT -> Movement.TURNING_LEFT
                TravelDirection.RIGHT -> Movement.TURNING_RIGHT
            }
        }

        return measuredSample(
            movement = movement,
            direction = direction,
            confidence = mapper.confidence,
            load = load,
            step = step,
            robotWorld = robotWorld,
            docked = docked,
        )
    }

    /**
     * Denge titremesinde bir iki kare kaybolan etiketi kısa süre elde tutar.
     * Tutulan karede yer değiştirme uydurulmaz; köşeler son görülen yerde kalır.
     */
    private fun withHold(tags: List<DetectedTag>): List<DetectedTag> {
        val seen = tags.associateBy { it.id }
        val ids = (lastTags.keys + seen.keys).toSet()
        val held = ArrayList<DetectedTag>(ids.size)
        for (id in ids) {
            val current = seen[id]
            if (current != null) {
                lastTags[id] = current
                missCount[id] = 0
                held.add(current)
            } else {
                val missed = (missCount[id] ?: 0) + 1
                missCount[id] = missed
                val previous = lastTags[id]
                if (previous != null && missed <= holdFrames) {
                    held.add(previous)
                } else {
                    lastTags.remove(id)
                    missCount.remove(id)
                }
            }
        }
        return held
    }

    private fun updateLoad(
        robot: DetectedTag?,
        box: DetectedTag?,
        mapper: PlaneMapper?,
    ): Boolean? {
        if (box != null) {
            boxSeen = true
            boxMissing = 0
            val near = isBoxNearRobot(robot, box, mapper)
            val far = isBoxFarFromRobot(robot, box, mapper)
            loadSecure = when {
                near -> true
                far -> false
                else -> loadSecure ?: true
            }
            return loadSecure
        }
        if (!boxSeen) return null
        boxMissing += 1
        if (boxMissing >= boxLostFrames) {
            loadSecure = false
        }
        return loadSecure
    }

    private fun isBoxNearRobot(
        robot: DetectedTag?,
        box: DetectedTag,
        mapper: PlaneMapper?,
    ): Boolean {
        if (robot == null) return true
        return if (mapper != null) {
            distance(mapper.map(robot.center), mapper.map(box.center)) <= boxNearMeters
        } else {
            distance(robot.center, box.center) <= robot.sidePixels * 2.2f
        }
    }

    private fun isBoxFarFromRobot(
        robot: DetectedTag?,
        box: DetectedTag,
        mapper: PlaneMapper?,
    ): Boolean {
        if (robot == null) return false
        return if (mapper != null) {
            distance(mapper.map(robot.center), mapper.map(box.center)) >= boxFarMeters
        } else {
            distance(robot.center, box.center) >= robot.sidePixels * 3.4f
        }
    }

    private fun docked(
        robot: DetectedTag?,
        station: DetectedTag?,
        mapper: PlaneMapper?,
    ): Boolean? {
        if (robot == null || station == null) {
            return if (robot == null && station == null) null else false
        }
        return if (mapper != null) {
            distance(mapper.map(robot.center), mapper.map(station.center)) <= dockMeters
        } else {
            distance(robot.center, station.center) <= robot.sidePixels * 3.5f
        }
    }

    private fun planeMapper(floor: DetectedTag?, robot: DetectedTag?): PlaneMapper? {
        if (floor != null && floor.sidePixels > 4f) {
            val size = TagIds.FLOOR_SIZE_METERS
            val homography = Homography.fromCorrespondences(
                floor.corners,
                listOf(
                    Point2(0f, 0f),
                    Point2(size, 0f),
                    Point2(size, size),
                    Point2(0f, size),
                ),
            )
            if (homography != null) {
                return PlaneMapper(confidence = 1f) { homography.map(it) }
            }
        }
        if (robot != null && robot.sidePixels > 4f) {
            val scale = TagIds.ROBOT_SIZE_METERS / robot.sidePixels
            return PlaneMapper(confidence = 0.65f) { point ->
                Point2(point.x * scale, point.y * scale)
            }
        }
        return null
    }

    private fun mapHeading(mapper: PlaneMapper, robot: DetectedTag): Point2 {
        val tip = robot.center + robot.forward
        return (mapper.map(tip) - mapper.map(robot.center)).normalized()
    }

    private fun measuredSample(
        movement: Movement,
        direction: TravelDirection?,
        confidence: Float,
        load: Boolean?,
        step: Float,
        robotWorld: Point2,
        docked: Boolean?,
    ) = MovementAnalysis(
        movement = movement,
        direction = direction,
        confidence = confidence,
        loadSecure = load,
        displacementMeters = step,
        measured = true,
        lastXMeters = robotWorld.x,
        lastYMeters = robotWorld.y,
        dockedVisually = docked,
        robotTagSeen = true,
    )

    private fun unmeasured(
        load: Boolean?,
        docked: Boolean?,
        robotSeen: Boolean,
    ) = MovementAnalysis(
        movement = Movement.UNMEASURED,
        direction = null,
        confidence = 0f,
        loadSecure = load,
        displacementMeters = 0f,
        measured = false,
        lastXMeters = null,
        lastYMeters = null,
        dockedVisually = docked,
        robotTagSeen = robotSeen,
    )

    private fun Float.sign(): Int = when {
        this > 0f -> 1
        this < 0f -> -1
        else -> 0
    }

    private class PlaneMapper(
        val confidence: Float,
        private val transform: (Point2) -> Point2,
    ) {
        fun map(point: Point2): Point2 = transform(point)
    }
}
