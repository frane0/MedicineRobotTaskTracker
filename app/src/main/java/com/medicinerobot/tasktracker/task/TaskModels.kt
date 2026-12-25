package com.medicinerobot.tasktracker.task

/** Şartname 5.2'de telefondan seçilen dört görev. */
enum class TaskType {
    STATIC_BALANCE,
    NAVIGATION,
    CHARGING,
    INTEGRATED,
}

/** Kameradan gelen hareket sınıfı. Ölçüm yokken [UNMEASURED] kalır. */
enum class Movement {
    UNMEASURED,
    STATIC,
    MOVING_FORWARD,
    MOVING_BACK,
    TURNING_LEFT,
    TURNING_RIGHT,
    RECOVERING,
}

enum class TravelDirection {
    FORWARD,
    BACK,
    LEFT,
    RIGHT,
}

enum class Outcome {
    IN_PROGRESS,
    PASS,
    FAIL_TIME,
    FAIL_DISTANCE,
    FAIL_TILT,
    FAIL_LOAD_DROP,
    FAIL_TIMEOUT,
    FAIL_CHARGE,
    FAIL_UNMEASURED,
}

/** Robot telemetrisinin görev katmanına aktarılan kısmı. Bilinmeyen alanlar null kalır. */
data class RobotSample(
    val tiltDegrees: Float?,
    val batteryPercent: Int?,
    val charging: Boolean?,
    /** Durum JSON'undaki `l`; enkoder yokken tekerlek yolu tahmini için kullanılır. */
    val leftPwm: Int? = null,
    /** Durum JSON'undaki `r`; enkoder yokken tekerlek yolu tahmini için kullanılır. */
    val rightPwm: Int? = null,
)

/**
 * Bir kamera karesinin yorumu.
 *
 * [measured] false ise yer değiştirme mesafeye eklenmez. Stub bu değeri false bırakır;
 * gerçek analizör ölçtüğü karede true döner.
 */
data class MovementAnalysis(
    val movement: Movement,
    val direction: TravelDirection?,
    val confidence: Float,
    val loadSecure: Boolean?,
    val displacementMeters: Float,
    val measured: Boolean,
    val lastXMeters: Float? = null,
    val lastYMeters: Float? = null,
    val dockedVisually: Boolean? = null,
    val robotTagSeen: Boolean = false,
)

data class TaskMetrics(
    val elapsedMillis: Long,
    val distanceMeters: Float,
    val tiltDegrees: Float?,
    val tiltMinDegrees: Float?,
    val tiltMaxDegrees: Float?,
    val movement: Movement,
    val direction: TravelDirection?,
    val batteryPercent: Int?,
    val charging: Boolean?,
    val outcome: Outcome,
    val details: String,
    val lastXMeters: Float? = null,
    val lastYMeters: Float? = null,
    val dockedVisually: Boolean? = null,
    val loadSecure: Boolean? = null,
    val robotTagSeen: Boolean = false,
)

/** Yazıldıktan sonra geçti diye değiştirilmeyen görev kaydı. */
data class TaskResult(
    val schemaVersion: Int = 2,
    val taskType: TaskType,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val durationMillis: Long,
    val batteryStartPercent: Int?,
    val batteryEndPercent: Int?,
    val tiltMinDegrees: Float?,
    val tiltMaxDegrees: Float?,
    val tiltAverageDegrees: Float?,
    val distanceMeters: Float,
    val direction: TravelDirection?,
    val chargingSeen: Boolean,
    val passed: Boolean,
    val outcome: Outcome,
    val details: String,
    val lastXMeters: Float? = null,
    val lastYMeters: Float? = null,
    val dockedVisually: Boolean? = null,
    val loadSecure: Boolean? = null,
)
