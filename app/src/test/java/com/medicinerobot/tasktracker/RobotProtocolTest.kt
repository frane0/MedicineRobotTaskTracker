package com.medicinerobot.tasktracker

import com.medicinerobot.tasktracker.robot.RobotParam
import com.medicinerobot.tasktracker.robot.RobotProtocol
import com.medicinerobot.tasktracker.robot.RobotSettings
import com.medicinerobot.tasktracker.robot.RobotStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotProtocolTest {

    @Test
    fun statusJsonParsesAllFields() {
        val json = "{\"st\":\"AKTIF\",\"cal\":37,\"a\":1.234,\"e\":-0.5,\"l\":12,\"r\":30,\"tr\":0.125," +
            "\"yr\":3.5,\"tp\":2.0,\"tf\":false,\"rev\":7,\"busy\":false,\"ready\":true,\"notice\":\"Denge etkin.\"," +
            "\"period\":5000,\"telemetry\":100,\"ref\":1.5,\"gx\":0.1,\"gy\":0.2,\"gz\":0.3," +
            "\"savedCal\":true,\"calReady\":true,\"calSavedCurrent\":true}"
        val status = RobotStatus.parse(json)!!
        assertEquals("AKTIF", status.state)
        assertEquals(37, status.calibrationPercent)
        assertEquals(1.234, status.angleRoll, 1e-9)
        assertEquals(12, status.leftPwm)
        assertEquals(30, status.rightPwm)
        assertEquals(7, status.revision)
        assertTrue(status.ready)
        assertTrue(status.savedCalibration)
        assertTrue(status.calibrationMatchesSaved)
        assertTrue(status.isActive)
        assertEquals("Denge etkin.", status.notice)
    }

    @Test
    fun brokenStatusJsonReturnsNull() {
        assertNull(RobotStatus.parse("{not json"))
    }

    @Test
    fun statusJsonReadsOptionalBatteryAndCharging() {
        val json = "{\"st\":\"AKTIF\",\"a\":1.0,\"bat\":64,\"chg\":true}"
        val status = RobotStatus.parse(json)!!
        assertEquals(64, status.batteryPercent)
        assertEquals(true, status.charging)
        assertEquals(1.0, status.angleRoll, 1e-9)
    }

    @Test
    fun statusJsonWithoutBatteryLeavesChargingUnknown() {
        val status = RobotStatus.parse("{\"st\":\"AKTIF\",\"a\":1.25}")!!
        assertNull(status.batteryPercent)
        assertNull(status.charging)
        assertEquals(1.25, status.angleRoll, 1e-9)
    }

    @Test
    fun settingsBodyUsesSchemaRevisionAndOrder() {
        val settings = RobotSettings.parse(
            "{\"schema\":3677245441,\"revision\":2,\"busy\":false,\"params\":[" +
                paramJson("Kp", 14.0, 15.5) + "," +
                paramJson("MAX_PWM", 200.0, 200.0, kind = 1) + "," +
                paramJson("DB_ENABLE", 1.0, 1.0, kind = 2) + "]}"
        )!!
        val body = RobotProtocol.settingsBody(
            settings,
            mapOf("Kp" to "15.5", "MAX_PWM" to "200", "DB_ENABLE" to "1"),
        )
        assertEquals("3677245441,2,15.5,200,1", body)
    }

    @Test
    fun settingsBodyFallsBackToCurrentOnBlankDraft() {
        val settings = RobotSettings.parse(
            "{\"schema\":3677245441,\"revision\":1,\"busy\":false,\"params\":[" +
                paramJson("Kp", 14.0, 14.0) + "]}"
        )!!
        assertEquals("3677245441,1,14", RobotProtocol.settingsBody(settings, mapOf("Kp" to "")))
    }

    @Test
    fun driveCommandClampsToHundred() {
        assertEquals("k,100,-100", RobotProtocol.drive(150, -200))
        assertEquals("k,0,0", RobotProtocol.drive(0, 0))
        assertEquals("t,2", RobotProtocol.motorTest(5))
    }

    @Test
    fun heartbeatSendsDriveOnlyWhileDirectionHeld() {
        assertEquals("k,60,0", RobotProtocol.heartbeat(60, 0, directionHeld = true))
        assertEquals("k,0,0", RobotProtocol.heartbeat(0, 0, directionHeld = true))
        assertEquals("s", RobotProtocol.heartbeat(0, 0, directionHeld = false))
        assertEquals("s", RobotProtocol.heartbeat(60, -60, directionHeld = false))
    }

    @Test
    fun formatValueAvoidsScientificNotation() {
        assertEquals("200", RobotProtocol.formatValue(200.0))
        assertEquals("0.0001", RobotProtocol.formatValue(0.0001))
        assertEquals("0.001", RobotProtocol.formatValue(0.001))
    }

    @Test
    fun validationAcceptsSaneDraft() {
        val settings = settingsWith(defaultKeys)
        assertNull(RobotProtocol.validate(settings, draftOf(settings, emptyMap())))
    }

    @Test
    fun validationRejectsDeadBandOrder() {
        val settings = settingsWith(defaultKeys)
        val draft = draftOf(settings, emptyMap()) + mapOf("DB_GATE_ON" to "1", "DB_GATE_OFF" to "3")
        val error = RobotProtocol.validate(settings, draft)
        assertTrue(error!!.contains("Ölü bant"))
    }

    @Test
    fun validationRejectsOutOfRangeValue() {
        val settings = settingsWith(defaultKeys)
        val draft = draftOf(settings, emptyMap()) + mapOf("Kp" to "9999")
        val error = RobotProtocol.validate(settings, draft)
        assertTrue(error!!.contains("aralığında"))
    }

    @Test
    fun validationRejectsNonIntegerForIntegerKind() {
        val settings = settingsWith(defaultKeys)
        val draft = draftOf(settings, emptyMap()) + mapOf("MAX_PWM" to "200.5")
        assertTrue(RobotProtocol.validate(settings, draft)!!.contains("tam sayı"))
    }

    @Test
    fun dirtyKeysDetectsChangedDraft() {
        val settings = settingsWith(defaultKeys)
        val draft = draftOf(settings, emptyMap()) + mapOf("Kp" to "15")
        assertEquals(listOf("Kp"), RobotProtocol.dirtyKeys(settings, draft))
    }

    private val defaultKeys = mapOf(
        "Kp" to 14.0,
        "MAX_PWM" to 200.0,
        "DB_GATE_ON" to 3.0,
        "DB_GATE_OFF" to 1.0,
        "DB_LEFT_POS" to 37.0,
        "DB_LEFT_NEG" to 37.0,
        "DB_RIGHT_POS" to 37.0,
        "DB_RIGHT_NEG" to 37.0,
        "CONTROL_PERIOD_US" to 5000.0,
        "DRIVE_MIN" to 25.0,
        "DRIVE_SPEED" to 65.0,
        "LEFT_MIN_POS" to 5.0,
        "LEFT_MIN_NEG" to 5.0,
        "RIGHT_MIN_POS" to 10.0,
        "RIGHT_MIN_NEG" to 16.0,
        "MOTOR_TEST_PWM" to 70.0,
        "TURN_MAX_PWM" to 60.0,
        "ACTIVATION_ANGLE" to 3.0,
        "TARGET_MAX" to 2.5,
        "TRIM_LIMIT" to 2.0,
        "STOP_ANGLE" to 45.0,
        "YAW_IDLE_LIMIT" to 15.0,
        "YAW_ACTIVE_LIMIT" to 40.0,
    )

    private fun paramJson(key: String, original: Double, value: Double, kind: Int = 0): String =
        "{\"key\":\"$key\",\"label\":\"$key\",\"group\":\"g\",\"unit\":\"\",\"hint\":\"\"," +
            "\"original\":$original,\"value\":$value,\"min\":0,\"max\":999,\"step\":0.1,\"kind\":$kind}"

    private fun settingsWith(keys: Map<String, Double>): RobotSettings = RobotSettings(
        schema = 3677245441,
        revision = 1,
        busy = false,
        params = keys.map { (key, value) ->
            RobotParam(
                key = key,
                label = key,
                group = "g",
                unit = "",
                hint = "",
                original = value,
                value = value,
                min = 0.0,
                max = if (key == "Kp") 150.0 else 100_000.0,
                step = 0.1,
                kind = if (key == "MAX_PWM" || key == "CONTROL_PERIOD_US") 1 else 0,
            )
        },
        rawJson = "{}",
    )

    private fun draftOf(settings: RobotSettings, overrides: Map<String, String>): Map<String, String> =
        settings.params.associate { it.key to RobotProtocol.formatValue(it.value) } + overrides
}
