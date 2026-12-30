package io.github.caiyunweather.core

/** A null field means the API did not return it (not available for this token or location). */
data class Weather(
    val realtime: Realtime?,
    val minutely: Minutely?,
    val hourly: Hourly?,
    val daily: List<Day>?,
    val alerts: List<Alert>?,
    val keypoint: String?,
    val units: Units,
    /** Offset of the queried place from UTC, in seconds. */
    val tzShift: Int,
)

data class Realtime(
    val temperature: Double?, val apparent: Double?, val skycon: String?,
    val humidity: Double?, val cloudrate: Double?, val pressure: Double?,
    val visibility: Double?, val dswrf: Double?, val wind: Wind?,
    val precipLocal: Double?, val nearestDistance: Double?, val nearestIntensity: Double?,
    val air: Air?, val comfort: String?, val ultraviolet: String?,
)

data class Wind(val speed: Double?, val direction: Double?)

data class Air(
    val pm25: Double?, val pm10: Double?, val o3: Double?, val no2: Double?,
    val so2: Double?, val co: Double?, val aqiChn: Double?, val aqiUsa: Double?,
    val descChn: String?,
)

data class Minutely(val precipitation: List<Double>, val probability: List<Double>, val description: String?)

data class Hourly(val description: String?, val hours: List<Hour>)

data class Hour(
    val time: String, val temperature: Double?, val apparent: Double?, val skycon: String?,
    val precip: Double?, val probability: Double?, val wind: Wind?, val humidity: Double?,
    val cloudrate: Double?, val pressure: Double?, val visibility: Double?, val dswrf: Double?,
    val aqiChn: Double?, val aqiUsa: Double?, val pm25: Double?,
)

data class Range(val max: Double?, val min: Double?, val avg: Double?, val probability: Double? = null)

/** Whole day, 08:00-20:00, or 20:00-08:00. */
data class Segment(val temperature: Range?, val wind: Wind?, val precip: Range?, val skycon: String?)

data class Day(
    val date: String, val all: Segment, val daytime: Segment, val night: Segment,
    val humidity: Range?, val cloudrate: Range?, val pressure: Range?, val visibility: Range?,
    val dswrf: Range?, val pm25: Range?, val aqiChn: Range?, val aqiUsa: Range?,
    val sunrise: String?, val sunset: String?,
    /** Name to description, e.g. "穿衣" to "热". */
    val lifeIndex: List<Pair<String, String>>,
)

data class Alert(
    val id: String, val code: String, val title: String, val description: String,
    val source: String?, val published: Long?,
)

/** Value of the API's `unit` parameter plus the labels that go with it. */
enum class Units(
    val param: String, val title: String, val temp: String, val speed: String,
    val visibility: String, val precip: String, val nowPrecip: String,
) {
    METRIC("metric:v2", "公制", "°C", "km/h", "km", "mm/h", "mm/h"),
    // Imperial realtime/minutely precipitation is a 0-1 radar intensity, not inches.
    IMPERIAL("imperial", "英制", "°F", "mph", "mi", "in/h", "(雷达强度)"),
}
