package com.medicinerobot.tasktracker.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveEvaluationTest {

    @Test
    fun staticBalance_passesWhenTiltStaysInsideLimit() {
        val eval = ActiveEvaluation(TaskType.STATIC_BALANCE, startedAt = 0L)
        eval.onTelemetry(sample(tilt = 1f), now = 0L)
        assertEquals(Outcome.IN_PROGRESS, eval.tick(0L).outcome)
        eval.onTelemetry(sample(tilt = 2f), now = 30_000L)
        val metrics = eval.tick(30_000L)
        assertEquals(Outcome.PASS, metrics.outcome)
        assertTrue(eval.isComplete)
    }

    @Test
    fun staticBalance_failsWhenTiltExceedsLimit() {
        val eval = ActiveEvaluation(TaskType.STATIC_BALANCE, startedAt = 0L)
        eval.onTelemetry(sample(tilt = 12f), now = 200L)
        assertEquals(Outcome.FAIL_TILT, eval.tick(200L).outcome)
    }

    @Test
    fun staticBalance_failsWhenStoppedEarly() {
        val eval = ActiveEvaluation(TaskType.STATIC_BALANCE, startedAt = 0L)
        eval.onTelemetry(sample(tilt = 1f), now = 1_000L)
        eval.tick(1_000L)
        val result = eval.finish(now = 1_000L, userStopped = true)
        assertEquals(Outcome.FAIL_TIME, result.outcome)
        assertFalse(result.passed)
    }

    @Test
    fun navigation_passesInsideDistanceWindow() {
        val eval = ActiveEvaluation(TaskType.NAVIGATION, startedAt = 0L)
        eval.onVision(measured(Movement.MOVING_FORWARD, TravelDirection.FORWARD, 0.5f))
        eval.onVision(measured(Movement.MOVING_FORWARD, TravelDirection.FORWARD, 0.5f))
        eval.onVision(measured(Movement.STATIC, TravelDirection.FORWARD, 0f))
        val metrics = eval.tick(1_000L)
        assertEquals(Outcome.PASS, metrics.outcome)
        assertEquals(1f, metrics.distanceMeters, 0.01f)
    }

    @Test
    fun navigation_failsWhenDistanceExceedsWindow() {
        val eval = ActiveEvaluation(TaskType.NAVIGATION, startedAt = 0L)
        eval.onVision(measured(Movement.MOVING_FORWARD, TravelDirection.FORWARD, 1.3f))
        assertEquals(Outcome.FAIL_DISTANCE, eval.tick(100L).outcome)
    }

    @Test
    fun navigation_doesNotPassWithoutMeasurement() {
        val eval = ActiveEvaluation(TaskType.NAVIGATION, startedAt = 0L)
        eval.onVision(
            MovementAnalysis(
                movement = Movement.UNMEASURED,
                direction = null,
                confidence = 0f,
                loadSecure = null,
                displacementMeters = 0f,
                measured = false,
            ),
        )
        val metrics = eval.tick(60_000L)
        assertEquals(Outcome.FAIL_UNMEASURED, metrics.outcome)
        assertEquals(0f, metrics.distanceMeters, 0.001f)
    }

    @Test
    fun charging_passesWhenChargeStartsWithinFiveSeconds() {
        val eval = ActiveEvaluation(TaskType.CHARGING, startedAt = 0L)
        eval.onTelemetry(sample(tilt = 1f, charging = false), now = 0L)
        eval.onTelemetry(sample(tilt = 1f, charging = true), now = 4_000L)
        assertEquals(Outcome.PASS, eval.tick(4_000L).outcome)
    }

    @Test
    fun charging_failsWhenChargeFieldIsAbsent() {
        val eval = ActiveEvaluation(TaskType.CHARGING, startedAt = 0L)
        eval.onTelemetry(RobotSample(tiltDegrees = 1f, batteryPercent = null, charging = null), now = 0L)
        val metrics = eval.tick(5_001L)
        assertEquals(Outcome.FAIL_CHARGE, metrics.outcome)
        assertEquals("Şarj bilgisi alınamadı", metrics.details)
    }

    @Test
    fun integrated_passesBalanceTravelAndCharge() {
        val eval = ActiveEvaluation(TaskType.INTEGRATED, startedAt = 0L)
        eval.onTelemetry(sample(tilt = 1f, charging = false), now = 0L)
        assertEquals(Outcome.IN_PROGRESS, eval.tick(0L).outcome)
        eval.onTelemetry(sample(tilt = 1f, charging = false), now = 5_000L)
        assertEquals("Taşıma izleniyor", eval.tick(5_000L).details)
        eval.onVision(measured(Movement.MOVING_FORWARD, TravelDirection.FORWARD, 1f))
        eval.onVision(measured(Movement.STATIC, TravelDirection.FORWARD, 0f))
        assertEquals("Şarj bekleniyor", eval.tick(6_000L).details)
        eval.onTelemetry(sample(tilt = 1f, charging = true), now = 8_000L)
        val metrics = eval.tick(8_000L)
        assertEquals(Outcome.PASS, metrics.outcome)
        assertEquals(1f, metrics.distanceMeters, 0.01f)
    }

    @Test
    fun loadDrop_failsTheTask() {
        val eval = ActiveEvaluation(TaskType.STATIC_BALANCE, startedAt = 0L)
        eval.onTelemetry(sample(tilt = 1f), now = 100L)
        eval.markLoadDropped()
        assertEquals(Outcome.FAIL_LOAD_DROP, eval.tick(100L).outcome)
    }

    private fun sample(tilt: Float, charging: Boolean? = false, battery: Int? = 80) = RobotSample(
        tiltDegrees = tilt,
        batteryPercent = battery,
        charging = charging,
    )

    private fun measured(movement: Movement, direction: TravelDirection, meters: Float) = MovementAnalysis(
        movement = movement,
        direction = direction,
        confidence = 1f,
        loadSecure = true,
        displacementMeters = meters,
        measured = true,
    )
}
