package io.github.caiyunweather.core

object RainRule {
    /** Text of a rain reminder, or null when no rain is expected soon. */
    fun message(w: Weather): String? {
        val threshold = if (w.units == Units.METRIC) 0.1 else 0.03
        w.minutely?.let { m ->
            val first = m.precipitation.indexOfFirst { it >= threshold }
            if (first < 0) return null
            return m.description ?: if (first == 0) "当前正在降水" else "约 $first 分钟后有降水"
        }
        // Without minute data fall back to the next three hourly steps.
        val hourThreshold = if (w.units == Units.METRIC) 0.1 else 0.004
        val hour = w.hourly?.hours?.take(3)?.firstOrNull { (it.precip ?: 0.0) >= hourThreshold }
            ?: return null
        return "${hour.time.substring(11, 16)} 前后可能有降水（${Text.sky(hour.skycon)}）"
    }
}
