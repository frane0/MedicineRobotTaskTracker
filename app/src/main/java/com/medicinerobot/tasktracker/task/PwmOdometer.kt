package com.medicinerobot.tasktracker.task

import kotlin.math.abs
import kotlin.math.sign

/**
 * Enkodersiz robot için PWM telemetrisinden tekerlek yolu tahmini.
 *
 * Durum JSON'undaki `l`/`r` sürücü çıkışı PWM'idir; ölü bant telafisi açıkken değer
 * ya 0'dır ya da kalkış tabanının (firmware ölçümü 35-37 PWM) üzerindedir. Taban
 * üstünün hıza orantılı olduğu varsayılır. Mutlak katsayı bilinemediği için
 * üst sınır tekerlek yarıçapı ve varsayılan azami devirden türetilir; gerçek ölçek
 * kamera ile yapılan füzyonda düzeltilir (ActiveEvaluation).
 *
 * Denge sırasında motorlar kısa süreli ters işaretli darbeler üretir. Bunları
 * filtrelemek için üç katman vardır: ölü bölge, işaretli ortalama üzerinde düşük
 * geçiren filtre ve ardışık örneklerde yön tutarlılığı şartı.
 */
class PwmOdometer(
    private val stallPwm: Float = STALL_PWM,
    private val maxPwm: Float = MAX_PWM,
    private val maxSpeedMetersPerSecond: Float = maxSpeedFromWheel(
        wheelRadiusMeters = WHEEL_RADIUS_METERS,
        maxWheelRpm = MAX_WHEEL_RPM,
    ),
    private val filterAlpha: Float = 0.35f,
    private val deadbandPwm: Float = 6f,
    private val minConsistentSamples: Int = 2,
) {
    private var filteredPwm = 0f
    private var lastSign = 0
    private var consistentSamples = 0

    /** Filtrelenmiş tahminden biriken tahmini tekerlek yolu, metre. */
    var distanceMeters = 0f
        private set

    fun reset() {
        filteredPwm = 0f
        lastSign = 0
        consistentSamples = 0
        distanceMeters = 0f
    }

    /** Bir telemetri örneğini işler; [dtSeconds] örnekler arası süredir. */
    fun onSample(leftPwm: Int, rightPwm: Int, dtSeconds: Float) {
        // Uzun boşluk (bağlantı kopması) yol olarak sayılmaz.
        if (dtSeconds <= 0f || dtSeconds > MAX_DT_SECONDS) return

        val meanExcess = (excessPwm(leftPwm) + excessPwm(rightPwm)) / 2f
        filteredPwm += filterAlpha * (meanExcess - filteredPwm)

        val sign = filteredPwm.sign.toInt()
        consistentSamples = when {
            sign == 0 -> 0
            sign == lastSign -> consistentSamples + 1
            else -> 1
        }
        lastSign = sign

        val moving = consistentSamples >= minConsistentSamples &&
            abs(filteredPwm) >= deadbandPwm
        if (!moving) return

        val normalized = (abs(filteredPwm) / (maxPwm - stallPwm)).coerceAtMost(1f)
        distanceMeters += sign * normalized * maxSpeedMetersPerSecond * dtSeconds
    }

    /** Kalkış tabanının altındaki PWM hareketsiz sayılır; üstü sürülen fazlalıktır. */
    private fun excessPwm(pwm: Int): Float {
        val value = pwm.toFloat()
        val magnitude = abs(value)
        if (magnitude <= stallPwm) return 0f
        return value.sign * (magnitude - stallPwm)
    }

    companion object {
        /** Firmware ölü bant tabanı; yüksüz kalkış gözlemi 35-37 PWM. */
        const val STALL_PWM = 37f
        const val MAX_PWM = 255f

        /** Tekerlek yarıçapı 3 cm; azami devir varsayımıyla üst sınır hız verir. */
        const val WHEEL_RADIUS_METERS = 0.03f
        const val MAX_WHEEL_RPM = 250f

        /** Telemetri ~100 ms'de bir gelir; bundan uzun boşluk entegre edilmez. */
        const val MAX_DT_SECONDS = 2f

        fun maxSpeedFromWheel(wheelRadiusMeters: Float, maxWheelRpm: Float): Float {
            val circumference = 2f * Math.PI.toFloat() * wheelRadiusMeters
            return circumference * maxWheelRpm / 60f
        }
    }
}
