package com.medicinerobot.tasktracker.task

import kotlin.math.abs

/**
 * Seçilen görevin canlı metriklerini tutar ve geçti/kaldı kararını üretir.
 *
 * Mesafe iki kaynaktan füzyonla üretilir. Kamera yer değiştirmesi temel yolu verir;
 * enkoder olmadığı için PWM telemetrisi [PwmOdometer] ile tahmini tekerlek yolu
 * üretir. Kamera ölçtüğü her karede iki yol arasındaki fark yavaşça düzeltilir;
 * kamera kareyi ölçemediğinde yol PWM tahmininden birikmeye devam eder. Böylece
 * kısa vadede ağırlık tekerlek tarafında kalır, ölçek kameraya bağlı kalır.
 * PWM telemetrisi hiç gelmezse mesafe yalnız kamera yer değiştirmesinden artar.
 * Karar görev bittikten sonra değiştirilemez.
 */
class ActiveEvaluation(
    val task: TaskType,
    val startedAt: Long,
) {
    private var visionDistanceMeters = 0f
    private val pwmOdometer = PwmOdometer()
    private var pwmTelemetrySeen = false
    private var lastTelemetryAt: Long? = null
    private var pwmCorrection = 0f
    private var distanceBaseline = 0f
    private var movement = Movement.UNMEASURED
    private var direction: TravelDirection? = null
    private var hasMoved = false
    private var everMeasured = false
    private var tiltDegrees: Float? = null
    private var tiltMin = Float.POSITIVE_INFINITY
    private var tiltMax = Float.NEGATIVE_INFINITY
    private var tiltSum = 0.0
    private var tiltCount = 0
    private var tiltExceeded = false
    private var loadDropped = false
    private var batteryStart: Int? = null
    private var batteryEnd: Int? = null
    private var batteryPercent: Int? = null
    private var charging: Boolean? = null
    private var chargingKnown = false
    private var chargingAt: Long? = null
    private var phase = Phase.BALANCE
    private var dockStartedAt: Long? = null
    private var lastOutcome = Outcome.IN_PROGRESS
    private var lastXMeters: Float? = null
    private var lastYMeters: Float? = null
    private var dockedVisually: Boolean? = null
    private var loadSecure: Boolean? = null
    private var robotTagSeen = false

    var isComplete: Boolean = false
        private set

    @Synchronized
    fun onTelemetry(sample: RobotSample, now: Long) {
        sample.batteryPercent?.let { percent ->
            if (batteryStart == null) batteryStart = percent
            batteryEnd = percent
            batteryPercent = percent
        }
        sample.tiltDegrees?.let { tilt ->
            tiltDegrees = tilt
            tiltMin = minOf(tiltMin, tilt)
            tiltMax = maxOf(tiltMax, tilt)
            tiltSum += tilt
            tiltCount += 1
            if (abs(tilt) > TILT_LIMIT_DEGREES) tiltExceeded = true
        }
        sample.charging?.let { isCharging ->
            chargingKnown = true
            charging = isCharging
            val recordCharge = task != TaskType.INTEGRATED || phase == Phase.DOCK
            if (recordCharge && isCharging && chargingAt == null) chargingAt = now
        }
        val leftPwm = sample.leftPwm
        val rightPwm = sample.rightPwm
        if (leftPwm != null && rightPwm != null) {
            val previous = lastTelemetryAt
            lastTelemetryAt = now
            pwmTelemetrySeen = true
            if (previous != null) {
                pwmOdometer.onSample(leftPwm, rightPwm, (now - previous) / 1000f)
            }
        }
    }

    @Synchronized
    fun onVision(sample: MovementAnalysis) {
        if (sample.loadSecure == false) loadDropped = true
        sample.loadSecure?.let { loadSecure = it }
        sample.dockedVisually?.let { dockedVisually = it }
        robotTagSeen = sample.robotTagSeen
        sample.lastXMeters?.let { lastXMeters = it }
        sample.lastYMeters?.let { lastYMeters = it }
        if (!sample.measured) return
        everMeasured = true
        movement = sample.movement
        val travel = sample.direction
        if (travel == TravelDirection.FORWARD || travel == TravelDirection.BACK ||
            travel == TravelDirection.LEFT || travel == TravelDirection.RIGHT
        ) {
            direction = travel
        }
        val step = sample.displacementMeters.coerceAtLeast(0f)
        if (step > 0f) {
            visionDistanceMeters += step
            if (pwmTelemetrySeen && step <= MAX_CALIBRATION_STEP_METERS) {
                // Kamera ölçeği PWM tahminini yavaşça düzeltir; tek sıçrayış ezmez.
                val target = visionDistanceMeters - pwmOdometer.distanceMeters
                pwmCorrection += CORRECTION_ALPHA * (target - pwmCorrection)
            }
            if (task != TaskType.INTEGRATED || phase == Phase.TRAVEL) hasMoved = true
        }
    }

    /** Füzyon sonucu toplam yol: PWM tahmini + kamera düzeltmesi. */
    private fun distanceMeters(): Float {
        if (!pwmTelemetrySeen) return visionDistanceMeters
        return pwmOdometer.distanceMeters + pwmCorrection
    }

    @Synchronized
    fun markLoadDropped() {
        loadDropped = true
    }

    @Synchronized
    fun tick(now: Long): TaskMetrics {
        advanceIntegratedPhase(now)
        lastOutcome = judge(now, userStopped = false)
        if (lastOutcome != Outcome.IN_PROGRESS) isComplete = true
        return metrics(now, lastOutcome)
    }

    @Synchronized
    fun finish(now: Long, userStopped: Boolean): TaskResult {
        val outcome = if (lastOutcome == Outcome.IN_PROGRESS) {
            judge(now, userStopped)
        } else {
            lastOutcome
        }
        isComplete = true
        lastOutcome = outcome
        val elapsed = (now - startedAt).coerceAtLeast(0L)
        val average = if (tiltCount == 0) null else (tiltSum / tiltCount).toFloat()
        return TaskResult(
            taskType = task,
            startedAtMillis = startedAt,
            endedAtMillis = now,
            durationMillis = elapsed,
            batteryStartPercent = batteryStart,
            batteryEndPercent = batteryEnd,
            tiltMinDegrees = if (tiltCount == 0) null else tiltMin,
            tiltMaxDegrees = if (tiltCount == 0) null else tiltMax,
            tiltAverageDegrees = average,
            distanceMeters = distanceMeters(),
            direction = direction,
            chargingSeen = chargingAt != null,
            passed = outcome == Outcome.PASS,
            outcome = outcome,
            details = details(outcome),
            lastXMeters = lastXMeters,
            lastYMeters = lastYMeters,
            dockedVisually = dockedVisually,
            loadSecure = if (loadDropped) false else loadSecure,
        )
    }

    private fun advanceIntegratedPhase(now: Long) {
        if (task != TaskType.INTEGRATED) return
        when (phase) {
            Phase.BALANCE -> {
                val balanced = now - startedAt >= BALANCE_MS &&
                    !tiltExceeded &&
                    !loadDropped &&
                    tiltCount > 0
                if (balanced) {
                    phase = Phase.TRAVEL
                    distanceBaseline = distanceMeters()
                    hasMoved = false
                }
            }
            Phase.TRAVEL -> {
                val traveled = distanceMeters() - distanceBaseline
                val settled = movement == Movement.STATIC &&
                    hasMoved &&
                    traveled in DISTANCE_MIN..DISTANCE_MAX
                if (settled) {
                    phase = Phase.DOCK
                    dockStartedAt = now
                }
            }
            Phase.DOCK -> Unit
        }
    }

    private fun judge(now: Long, userStopped: Boolean): Outcome {
        if (loadDropped) return Outcome.FAIL_LOAD_DROP
        val elapsed = now - startedAt
        return when (task) {
            TaskType.STATIC_BALANCE -> judgeStatic(elapsed, userStopped)
            TaskType.NAVIGATION -> judgeNavigation(elapsed, userStopped)
            TaskType.CHARGING -> judgeCharging(elapsed, userStopped)
            TaskType.INTEGRATED -> judgeIntegrated(now, userStopped)
        }
    }

    private fun judgeStatic(elapsed: Long, userStopped: Boolean): Outcome = when {
        tiltExceeded -> Outcome.FAIL_TILT
        elapsed >= STATIC_TARGET_MS && tiltCount == 0 -> Outcome.FAIL_TILT
        elapsed >= STATIC_TARGET_MS -> Outcome.PASS
        userStopped -> Outcome.FAIL_TIME
        else -> Outcome.IN_PROGRESS
    }

    private fun judgeNavigation(elapsed: Long, userStopped: Boolean): Outcome = when {
        !everMeasured && (userStopped || elapsed >= NAV_TIMEOUT_MS) -> Outcome.FAIL_UNMEASURED
        everMeasured && distanceMeters() >= DISTANCE_MIN && hasMoved &&
            direction.isTravelAxis() -> Outcome.PASS
        userStopped -> Outcome.FAIL_DISTANCE
        elapsed >= NAV_TIMEOUT_MS -> Outcome.FAIL_TIMEOUT
        else -> Outcome.IN_PROGRESS
    }

    private fun judgeCharging(elapsed: Long, userStopped: Boolean): Outcome {
        val seenAt = chargingAt
        return when {
            seenAt != null && seenAt - startedAt <= CHARGE_LIMIT_MS -> Outcome.PASS
            elapsed > CHARGE_LIMIT_MS -> Outcome.FAIL_CHARGE
            userStopped -> Outcome.FAIL_CHARGE
            else -> Outcome.IN_PROGRESS
        }
    }

    private fun judgeIntegrated(now: Long, userStopped: Boolean): Outcome {
        if (tiltExceeded) return Outcome.FAIL_TILT
        val traveled = distanceMeters() - distanceBaseline
        if (phase == Phase.TRAVEL && traveled > DISTANCE_MAX) return Outcome.FAIL_DISTANCE
        if (phase == Phase.DOCK) {
            val dockStart = dockStartedAt
            val seenAt = chargingAt
            if (seenAt != null && dockStart != null && seenAt - dockStart <= CHARGE_LIMIT_MS) {
                return Outcome.PASS
            }
            if (dockStart != null && now - dockStart > CHARGE_LIMIT_MS) return Outcome.FAIL_CHARGE
            if (userStopped) return Outcome.FAIL_CHARGE
            return Outcome.IN_PROGRESS
        }
        if (now - startedAt > INTEGRATED_TIMEOUT_MS) {
            return when {
                tiltCount == 0 -> Outcome.FAIL_TILT
                phase == Phase.TRAVEL && !everMeasured -> Outcome.FAIL_UNMEASURED
                else -> Outcome.FAIL_TIMEOUT
            }
        }
        if (userStopped) {
            return when {
                phase == Phase.BALANCE -> Outcome.FAIL_TIME
                phase == Phase.TRAVEL && !everMeasured -> Outcome.FAIL_UNMEASURED
                else -> Outcome.FAIL_DISTANCE
            }
        }
        return Outcome.IN_PROGRESS
    }

    private fun metrics(now: Long, outcome: Outcome): TaskMetrics {
        return TaskMetrics(
            elapsedMillis = (now - startedAt).coerceAtLeast(0L),
            distanceMeters = distanceMeters(),
            tiltDegrees = tiltDegrees,
            tiltMinDegrees = if (tiltCount == 0) null else tiltMin,
            tiltMaxDegrees = if (tiltCount == 0) null else tiltMax,
            movement = movement,
            direction = direction,
            batteryPercent = batteryPercent,
            charging = charging,
            outcome = outcome,
            details = details(outcome),
            lastXMeters = lastXMeters,
            lastYMeters = lastYMeters,
            dockedVisually = dockedVisually,
            loadSecure = if (loadDropped) false else loadSecure,
            robotTagSeen = robotTagSeen,
        )
    }

    private fun details(outcome: Outcome): String = when (outcome) {
        Outcome.IN_PROGRESS -> when {
            task == TaskType.INTEGRATED && phase == Phase.BALANCE -> "Denge bekleniyor"
            task == TaskType.INTEGRATED && phase == Phase.TRAVEL -> "Taşıma izleniyor"
            task == TaskType.INTEGRATED && phase == Phase.DOCK -> "Şarj bekleniyor"
            else -> "Görev sürüyor"
        }
        Outcome.PASS -> "Görev başarıyla tamamlandı"
        Outcome.FAIL_TIME -> "Süre koşulu sağlanmadı"
        Outcome.FAIL_DISTANCE -> if (task == TaskType.NAVIGATION) {
            "Gereken 0,8 m yol tamamlanamadı"
        } else {
            "Kat edilen mesafe 0,8–1,2 m aralığında değil"
        }
        Outcome.FAIL_TILT -> if (tiltCount == 0) {
            "Eğim verisi alınamadı"
        } else {
            "Eğim ±10° sınırının dışına çıktı"
        }
        Outcome.FAIL_LOAD_DROP -> "İlaç kutusu taşınırken düştü"
        Outcome.FAIL_TIMEOUT -> "Görev süre sınırını aştı"
        Outcome.FAIL_CHARGE -> if (chargingKnown) {
            "Şarj 5 saniye içinde başlamadı"
        } else {
            "Şarj bilgisi alınamadı"
        }
        Outcome.FAIL_UNMEASURED -> "Hareket kameradan ölçülmedi"
    }

    private fun TravelDirection?.isTravelAxis(): Boolean =
        this == TravelDirection.FORWARD || this == TravelDirection.BACK

    private enum class Phase {
        BALANCE,
        TRAVEL,
        DOCK,
    }

    private companion object {
        const val TILT_LIMIT_DEGREES = 10f
        const val STATIC_TARGET_MS = 30_000L
        const val DISTANCE_MIN = 0.8f
        const val DISTANCE_MAX = 1.2f
        const val NAV_TIMEOUT_MS = 60_000L
        const val CHARGE_LIMIT_MS = 5_000L
        const val BALANCE_MS = 5_000L
        const val INTEGRATED_TIMEOUT_MS = 90_000L

        /** Kamera düzeltmesinin bir karedeki en yüksek adımı; etiket sıçramasını süzer. */
        const val MAX_CALIBRATION_STEP_METERS = 0.10f

        /** Kamera-PWM farkının her ölçülen karede kapanma oranı. */
        const val CORRECTION_ALPHA = 0.15f
    }
}
