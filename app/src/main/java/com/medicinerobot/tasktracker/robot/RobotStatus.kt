package com.medicinerobot.tasktracker.robot

import org.json.JSONObject

/**
 * ESP32'deki publishStatus() tarafından üretilen durum JSON'unun Kotlin karşılığı.
 * Alan adları firmware ile aynıdır; eksik alan tolere edilir.
 */
data class RobotStatus(
    val state: String,
    val calibrationPercent: Int,
    val angleRoll: Double,
    val error: Double,
    val leftPwm: Int,
    val rightPwm: Int,
    val trim: Double,
    val yawRate: Double,
    val turnPwm: Double,
    val turnFault: Boolean,
    val revision: Long,
    val busy: Boolean,
    val ready: Boolean,
    val notice: String,
    val controlPeriodUs: Int,
    val telemetryMs: Int,
    val reference: Double,
    val gyroXOffset: Double,
    val gyroYOffset: Double,
    val gyroZOffset: Double,
    val savedCalibration: Boolean,
    val calibrationReady: Boolean,
    val calibrationMatchesSaved: Boolean,
    /** Firmware `bat` alanını gönderene kadar null kalır. */
    val batteryPercent: Int? = null,
    /** Firmware `chg` alanını gönderene kadar null kalır. */
    val charging: Boolean? = null,
) {
    val isActive: Boolean get() = state == STATE_ACTIVE
    val isCalibrating: Boolean get() = state == STATE_CALIBRATING

    companion object {
        const val STATE_CLOSED = "KAPALI"
        const val STATE_ACTIVE = "AKTIF"
        const val STATE_CALIBRATING = "KALIBRASYON"
        const val STATE_MOTOR_TEST = "MOTOR TESTI"

        /** publishStatus() çıktısını ayrıştırır; bozuk yanıtta null döner. */
        fun parse(text: String): RobotStatus? = try {
            val o = JSONObject(text)
            RobotStatus(
                state = o.optString("st"),
                calibrationPercent = o.optInt("cal"),
                angleRoll = o.optDouble("a"),
                error = o.optDouble("e"),
                leftPwm = o.optInt("l"),
                rightPwm = o.optInt("r"),
                trim = o.optDouble("tr"),
                yawRate = o.optDouble("yr"),
                turnPwm = o.optDouble("tp"),
                turnFault = o.optBoolean("tf"),
                revision = o.optLong("rev"),
                busy = o.optBoolean("busy"),
                ready = o.optBoolean("ready"),
                notice = o.optString("notice"),
                controlPeriodUs = o.optInt("period"),
                telemetryMs = o.optInt("telemetry"),
                reference = o.optDouble("ref"),
                gyroXOffset = o.optDouble("gx"),
                gyroYOffset = o.optDouble("gy"),
                gyroZOffset = o.optDouble("gz"),
                savedCalibration = o.optBoolean("savedCal"),
                calibrationReady = o.optBoolean("calReady"),
                calibrationMatchesSaved = o.optBoolean("calSavedCurrent"),
                batteryPercent = if (o.has("bat") && !o.isNull("bat")) o.optInt("bat") else null,
                charging = if (o.has("chg") && !o.isNull("chg")) o.optBoolean("chg") else null,
            )
        } catch (_: Exception) {
            null
        }
    }
}
