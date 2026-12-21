package com.medicinerobot.tasktracker.robot

import java.math.BigDecimal

/**
 * ESP32 web arayüzüyle aynı tel protokol:
 * - WebSocket metin komutları (/ws)
 * - Ayar CSV'si: schema,revision,deger0,deger1,... (/api/settings POST gövdesi)
 * - Web arayüzündeki validateDraft kurallarının birebir karşılığı
 */
object RobotProtocol {
    const val SSID = "DengeRobot"
    const val PASSWORD = "robot1234"
    const val HOST = "192.168.4.1"
    const val WS_URL = "ws://$HOST/ws"
    const val SETTINGS_URL = "http://$HOST/api/settings"

    const val CMD_START = "a"
    const val CMD_STOP = "x"
    const val CMD_CALIBRATE = "c"
    const val CMD_SAVE_CALIBRATION = "cs"
    const val CMD_LOAD_CALIBRATION = "cl"
    const val CMD_CALIBRATE_GYRO = "cg"
    const val CMD_STATUS_SNAPSHOT = "s"

    fun motorTest(side: Int): String = "t,${side.coerceIn(0, 2)}"

    /** k,<sürüş>,<dönüş> — değerler -100..100 dışına çıkarılmaz. */
    fun drive(drive: Int, turn: Int): String =
        "k,${drive.coerceIn(-100, 100)},${turn.coerceIn(-100, 100)}"

    /**
     * Kalp atışında gönderilecek metin. Yön basılıyken sürüş komutu, değilken yalnız durum
     * isteği (`s`). Robot `s`'ye de durum JSON'u ile cevap verir ama sürüşü değiştirmez;
     * böylece eldivenin `k` komutu telefonun `k,0,0`'ı tarafından silinmez.
     */
    fun heartbeat(drive: Int, turn: Int, directionHeld: Boolean): String =
        if (directionHeld) drive(drive, turn) else CMD_STATUS_SNAPSHOT

    /** POST gövdesi: schema,revision, ardından tüm değerler sırayla. */
    fun settingsBody(settings: RobotSettings, draft: Map<String, String>): String =
        buildString {
            append(settings.schema).append(',').append(settings.revision)
            for (param in settings.params) {
                val raw = draft[param.key]?.trim().orEmpty()
                val value = raw.toDoubleOrNull() ?: param.value
                append(',').append(formatValue(value))
            }
        }

    /** strtof'in güvenle okuyacağı düz ondalık gösterim (bilimsel gösterim yok). */
    fun formatValue(value: Double): String =
        BigDecimal(value.toString()).stripTrailingZeros().toPlainString()

    /**
     * Web arayüzündeki validateDraft ile aynı kurallar; hata varsa Türkçe mesaj döner.
     * Taslakta boş/geçersiz değer, kayıttaki mevcut değerle devam etmek yerine hatadır.
     */
    fun validate(settings: RobotSettings, draft: Map<String, String>): String? {
        fun valueOf(key: String): Double {
            val param = settings.param(key)
            val raw = draft[key]?.trim().orEmpty()
            return when {
                param == null -> Double.NaN
                raw.isEmpty() -> param.value
                else -> raw.toDoubleOrNull() ?: Double.NaN
            }
        }

        for (param in settings.params) {
            val raw = draft[param.key]?.trim().orEmpty()
            val value = if (raw.isEmpty()) param.value else raw.toDoubleOrNull() ?: Double.NaN
            if (!value.isFinite() || value < param.min || value > param.max) {
                return "${param.label}: ${formatValue(param.min)}–${formatValue(param.max)} aralığında " +
                    (if (param.kind != 0) "tam sayı" else "sayı") + " girin."
            }
            if (param.kind != 0 && value != value.toLong().toDouble()) {
                return "${param.label}: tam sayı girin."
            }
        }

        val maxPwm = valueOf("MAX_PWM")
        if (valueOf("DB_GATE_OFF") >= valueOf("DB_GATE_ON") || valueOf("DB_GATE_ON") >= maxPwm) {
            return "Ölü bant eşikleri OFF < ON < MAX_PWM olmalı."
        }
        for (key in listOf("DB_LEFT_POS", "DB_LEFT_NEG", "DB_RIGHT_POS", "DB_RIGHT_NEG")) {
            if (valueOf(key) > maxPwm) return "Kalkış tabanı MAX_PWM değerini aşamaz."
        }
        val period = valueOf("CONTROL_PERIOD_US")
        if (period != period.toLong().toDouble() || period.toLong() % 1000L != 0L) {
            return "Kontrol periyodu 1000 µs katları olmalı."
        }
        if (valueOf("DRIVE_MIN") > valueOf("DRIVE_SPEED")) {
            return "En küçük sürüş isteği, tam sürüş isteğini aşamaz."
        }
        for (key in listOf("LEFT_MIN_POS", "LEFT_MIN_NEG", "RIGHT_MIN_POS", "RIGHT_MIN_NEG", "MOTOR_TEST_PWM", "TURN_MAX_PWM")) {
            if (valueOf(key) > maxPwm) return "$key değeri MAX_PWM değerini aşamaz."
        }
        for (key in listOf("ACTIVATION_ANGLE", "TARGET_MAX", "TRIM_LIMIT")) {
            if (valueOf(key) >= valueOf("STOP_ANGLE")) return "$key değeri STOP_ANGLE değerinden küçük olmalı."
        }
        if (valueOf("YAW_IDLE_LIMIT") > valueOf("YAW_ACTIVE_LIMIT")) {
            return "Boşta yön sınırı hareket sınırını aşamaz."
        }
        return null
    }

    /** Web dirtyItems ile aynı yaklaşık eşitlik: küçük farkları değişiklik saymaz. */
    fun near(a: Double, b: Double): Boolean =
        kotlin.math.abs(a - b) <= kotlin.math.max(1e-6, kotlin.math.abs(b) * 1e-6)

    fun dirtyKeys(settings: RobotSettings, draft: Map<String, String>): List<String> =
        settings.params.filter { param ->
            val raw = draft[param.key]?.trim().orEmpty()
            val value = if (raw.isEmpty()) param.value else raw.toDoubleOrNull() ?: Double.NaN
            !near(value, param.value)
        }.map { it.key }
}
