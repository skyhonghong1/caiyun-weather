package io.github.caiyunweather.core

import kotlin.math.roundToInt

object Text {
    private val skycons = mapOf(
        "CLEAR_DAY" to ("晴" to "☀️"), "CLEAR_NIGHT" to ("晴" to "🌙"),
        "PARTLY_CLOUDY_DAY" to ("多云" to "⛅"), "PARTLY_CLOUDY_NIGHT" to ("多云" to "☁️"),
        "CLOUDY" to ("阴" to "☁️"),
        "LIGHT_HAZE" to ("轻度雾霾" to "🌫️"), "MODERATE_HAZE" to ("中度雾霾" to "🌫️"),
        "HEAVY_HAZE" to ("重度雾霾" to "🌫️"),
        "LIGHT_RAIN" to ("小雨" to "🌦️"), "MODERATE_RAIN" to ("中雨" to "🌧️"),
        "HEAVY_RAIN" to ("大雨" to "🌧️"), "STORM_RAIN" to ("暴雨" to "⛈️"),
        "FOG" to ("雾" to "🌫️"),
        "LIGHT_SNOW" to ("小雪" to "🌨️"), "MODERATE_SNOW" to ("中雪" to "🌨️"),
        "HEAVY_SNOW" to ("大雪" to "❄️"), "STORM_SNOW" to ("暴雪" to "❄️"),
        "DUST" to ("浮尘" to "🌪️"), "SAND" to ("沙尘" to "🌪️"), "WIND" to ("大风" to "💨"),
    )

    fun sky(code: String?) = skycons[code]?.first ?: code ?: "--"
    fun icon(code: String?) = skycons[code]?.second ?: "❔"

    /** Meteorological bearing: the direction the wind comes from. */
    fun windDirection(degrees: Double?): String {
        if (degrees == null) return ""
        val names = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
        val index = (((degrees % 360 + 360) % 360 + 22.5) / 45).toInt() % 8
        return names[index] + "风"
    }

    fun num(value: Double?, digits: Int = 0): String = when {
        value == null -> "--"
        digits == 0 -> value.roundToInt().toString()
        else -> "%.${digits}f".format(value)
    }

    fun percent(fraction: Double?) = if (fraction == null) "--" else "${(fraction * 100).roundToInt()}%"

    /** The API reports pressure in Pa. */
    fun pressure(pa: Double?) = if (pa == null) "--" else "${(pa / 100).roundToInt()} hPa"

    fun wind(w: Wind?, units: Units) =
        if (w == null) "--" else "${windDirection(w.direction)} ${num(w.speed)} ${units.speed}".trim()

    fun alertLevel(code: String) = when (code.takeLast(2)) {
        "00" -> "白色"; "01" -> "蓝色"; "02" -> "黄色"; "03" -> "橙色"; "04" -> "红色"; else -> ""
    }
}
