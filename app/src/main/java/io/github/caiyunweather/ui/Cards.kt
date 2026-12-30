package io.github.caiyunweather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caiyunweather.core.*
import io.github.caiyunweather.core.Text as F
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val UNAVAILABLE = "当前套餐不可用（接口未返回此项数据）"
private val Rain = Color(0xFFA8DDFF)
private val Warm = Color(0xFFFFC857)

private fun temp(v: Double?, u: Units) = "${F.num(v)}${u.temp}"
private fun measure(v: Double?, unit: String, digits: Int = 1) =
    if (v == null) "--" else "${F.num(v, digits)} $unit"

/** The current time at the queried place, as "yyyy-MM-ddTHH". */
fun placeHour(w: Weather): String {
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(System.currentTimeMillis() + w.tzShift * 1000L))
}

private fun dayName(date: String, today: String): String {
    if (date == today) return "今天"
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    val parsed = runCatching { format.parse(date) }.getOrNull() ?: return date.substring(5)
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = parsed }
    return listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[calendar.get(Calendar.DAY_OF_WEEK) - 1]
}

@Composable
fun AlertCard(alert: Alert) {
    var open by remember(alert.id) { mutableStateOf(false) }
    val color = when (F.alertLevel(alert.code)) {
        "红色" -> Color(0xFFB3261E)
        "橙色" -> Color(0xFFB45309)
        "黄色" -> Color(0xFF8A6D00)
        else -> Color(0xFF1D5C96)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(color)
            .clickable { open = !open }.padding(14.dp)
    ) {
        Text("⚠️ ${alert.title}", fontWeight = FontWeight.Bold)
        if (open) {
            alert.source?.let { Text(it, color = Faded, style = MaterialTheme.typography.bodySmall) }
            alert.published?.let {
                val time = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(it * 1000))
                Text("发布于 $time", color = Faded, style = MaterialTheme.typography.bodySmall)
            }
            Text(alert.description, Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
fun MinutelyCard(w: Weather, expired: Boolean) {
    Glass("分钟级降水") {
        val m = w.minutely
        when {
            m == null -> Text(UNAVAILABLE)
            expired -> Text("这份分钟级数据已超过 2 小时，请刷新")
            else -> {
                Text(m.description ?: "未来 2 小时降水")
                val max = m.precipitation.maxOrNull() ?: 0.0
                if (max > 0) {
                    Canvas(Modifier.fillMaxWidth().height(72.dp).padding(top = 10.dp)) {
                        val width = size.width / m.precipitation.size
                        m.precipitation.forEachIndexed { i, v ->
                            val h = (size.height * (v / max)).toFloat()
                            drawRect(Rain, Offset(i * width, size.height - h), Size(width * 0.8f, h))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("现在", "1 小时", "2 小时").forEach { Text(it, color = Faded, fontSize = 11.sp) }
                    }
                    Text("最大 ${F.num(max, 2)} ${w.units.nowPrecip}", color = Faded, fontSize = 12.sp)
                }
                if (m.probability.size == 4) {
                    Text(
                        "每半小时降水概率：" + m.probability.joinToString(" · ") { F.percent(it) },
                        Modifier.padding(top = 4.dp), color = Faded, fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun HourlyCard(w: Weather) {
    Glass("逐小时预报") {
        val now = placeHour(w)
        val hours = w.hourly?.hours?.filter { it.time.take(13) >= now }.orEmpty()
        if (hours.isEmpty()) {
            Text(if (w.hourly == null) UNAVAILABLE else "数据已过期，请刷新")
            return@Glass
        }
        val u = w.units
        var selected by remember { mutableStateOf<String?>(null) }
        w.hourly?.description?.let { Text(it, Modifier.padding(bottom = 8.dp)) }
        // One scale for the whole strip so the curve joins up between columns.
        val values = hours.mapNotNull { it.temperature }
        val min = values.minOrNull() ?: 0.0
        val span = ((values.maxOrNull() ?: 0.0) - min).takeIf { it > 0 } ?: 1.0
        LazyRow {
            items(hours.size) { i ->
                val h = hours[i]
                Column(
                    Modifier.width(58.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (selected == h.time) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                        .clickable { selected = if (selected == h.time) null else h.time }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val hour = h.time.substring(11, 13)
                    Text(if (hour == "00") h.time.substring(5, 10) else "${hour}时", color = Faded, fontSize = 12.sp)
                    Text(F.icon(h.skycon), fontSize = 22.sp)
                    Text("${F.num(h.temperature)}°")
                    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                        fun y(v: Double) = (size.height * 0.85 - (v - min) / span * size.height * 0.7).toFloat()
                        val v = h.temperature ?: return@Canvas
                        val centre = Offset(size.width / 2, y(v))
                        hours.getOrNull(i - 1)?.temperature?.let {
                            drawLine(Warm, Offset(0f, (y(it) + centre.y) / 2), centre, 2.dp.toPx())
                        }
                        hours.getOrNull(i + 1)?.temperature?.let {
                            drawLine(Warm, centre, Offset(size.width, (y(it) + centre.y) / 2), 2.dp.toPx())
                        }
                        drawCircle(Warm, 3.dp.toPx(), centre)
                    }
                    val p = h.probability
                    Text(if (p != null && p > 0) "${F.num(p)}%" else " ", color = Rain, fontSize = 11.sp)
                }
            }
        }
        val h = hours.firstOrNull { it.time == selected }
        if (h == null) {
            Text("左右滑动查看 ${hours.size} 小时，点按看详情", color = Faded, fontSize = 11.sp)
        } else {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.2f))
            Field("时间", "${h.time.substring(5, 10)} ${h.time.substring(11, 16)}  ${F.sky(h.skycon)}")
            Field("体感温度", temp(h.apparent, u))
            Field("降水", measure(h.precip, u.precip, 2))
            Field("降水概率", h.probability?.let { "${F.num(it)}%" } ?: "--")
            Field("风", F.wind(h.wind, u))
            Field("湿度", F.percent(h.humidity))
            Field("云量", F.percent(h.cloudrate))
            Field("气压", F.pressure(h.pressure))
            Field("能见度", measure(h.visibility, u.visibility))
            Field("短波辐射", measure(h.dswrf, "W/m²", 0))
            Field("AQI 国标/美标", "${F.num(h.aqiChn)} / ${F.num(h.aqiUsa)}")
            Field("PM2.5", measure(h.pm25, "μg/m³", 0))
        }
    }
}

@Composable
fun DailyCard(w: Weather) {
    Glass("逐日预报") {
        val today = placeHour(w).take(10)
        val days = w.daily?.filter { it.date >= today }.orEmpty()
        if (days.isEmpty()) {
            Text(if (w.daily == null) UNAVAILABLE else "数据已过期，请刷新")
            return@Glass
        }
        var open by remember { mutableStateOf<String?>(null) }
        val low = days.mapNotNull { it.all.temperature?.min }.minOrNull() ?: 0.0
        val high = days.mapNotNull { it.all.temperature?.max }.maxOrNull() ?: 0.0
        val span = (high - low).takeIf { it > 0 } ?: 1.0
        days.forEach { d ->
            val min = d.all.temperature?.min
            val max = d.all.temperature?.max
            Row(
                Modifier.fillMaxWidth().clickable { open = if (open == d.date) null else d.date }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.width(52.dp)) {
                    Text(dayName(d.date, today))
                    Text(d.date.substring(5), color = Faded, fontSize = 11.sp)
                }
                Text(F.icon(d.all.skycon), Modifier.width(34.dp), fontSize = 20.sp)
                Text("${F.num(min)}°", Modifier.width(38.dp), color = Faded)
                Canvas(Modifier.weight(1f).height(6.dp)) {
                    val radius = CornerRadius(size.height / 2)
                    drawRoundRect(Color.White.copy(alpha = 0.2f), cornerRadius = radius)
                    if (min != null && max != null) {
                        val start = ((min - low) / span * size.width).toFloat()
                        val width = ((max - min) / span * size.width).toFloat().coerceAtLeast(size.height)
                        drawRoundRect(Warm, Offset(start, 0f), Size(width, size.height), radius)
                    }
                }
                Text("${F.num(max)}°", Modifier.padding(start = 10.dp).width(36.dp))
            }
            if (open == d.date) DayDetail(d, w.units)
        }
    }
}

@Composable
private fun DayDetail(d: Day, u: Units) {
    listOf("全天" to d.all, "白天 08–20 时" to d.daytime, "夜间 20–08 时" to d.night).forEach { (title, s) ->
        Text(title, Modifier.padding(top = 8.dp), fontWeight = FontWeight.Bold)
        Field("天气", F.sky(s.skycon))
        Field("温度", "${temp(s.temperature?.min, u)} ~ ${temp(s.temperature?.max, u)}")
        Field("风", F.wind(s.wind, u))
        Field("降水（均值）", measure(s.precip?.avg, u.precip, 2))
        Field("降水概率", s.precip?.probability?.let { "${F.num(it)}%" } ?: "--")
    }
    Text("其他", Modifier.padding(top = 8.dp), fontWeight = FontWeight.Bold)
    Field("日出 / 日落", "${d.sunrise ?: "--"} / ${d.sunset ?: "--"}")
    Field("湿度（均值）", F.percent(d.humidity?.avg))
    Field("云量（均值）", F.percent(d.cloudrate?.avg))
    Field("气压（均值）", F.pressure(d.pressure?.avg))
    Field("能见度（均值）", measure(d.visibility?.avg, u.visibility))
    Field("短波辐射（均值）", measure(d.dswrf?.avg, "W/m²", 0))
    Field("PM2.5（均值）", measure(d.pm25?.avg, "μg/m³", 0))
    Field("AQI 国标（均值）", F.num(d.aqiChn?.avg))
    Field("AQI 美标（均值）", F.num(d.aqiUsa?.avg))
    d.lifeIndex.forEach { (name, desc) -> Field("$name 指数", desc) }
}

/** Rows follow the user's order. */
@Composable
fun DetailsCard(w: Weather, metrics: List<Entry<Metric>>) {
    Glass("实况详情") {
        val now = w.realtime
        val shown = metrics.filter { it.visible }.map { it.item }
        val u = w.units
        when {
            now == null -> Text(UNAVAILABLE)
            shown.isEmpty() -> Text("所有指标都已隐藏")
            else -> shown.forEachIndexed { i, metric ->
                if (i > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                val value = when (metric) {
                    Metric.APPARENT -> temp(now.apparent, u)
                    Metric.WIND -> F.wind(now.wind, u)
                    Metric.HUMIDITY -> F.percent(now.humidity)
                    Metric.PRESSURE -> F.pressure(now.pressure)
                    Metric.VISIBILITY -> measure(now.visibility, u.visibility)
                    Metric.CLOUD -> F.percent(now.cloudrate)
                    Metric.PRECIP -> measure(now.precipLocal, u.nowPrecip, 2)
                    Metric.NEAREST ->
                        if (now.nearestDistance == null) "--"
                        else "${measure(now.nearestDistance, "km")} · ${measure(now.nearestIntensity, u.nowPrecip, 2)}"
                    Metric.RADIATION -> measure(now.dswrf, "W/m²", 0)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(metric.icon, Modifier.width(32.dp))
                    Text(metric.title, Modifier.weight(1f), color = Faded)
                    Text(value)
                }
            }
        }
    }
}

private fun aqiColor(value: Double) = when {
    value <= 50 -> Color(0xFF7BE07B)
    value <= 100 -> Color(0xFFFFE066)
    value <= 150 -> Color(0xFFFFA94D)
    value <= 200 -> Color(0xFFFF6B6B)
    value <= 300 -> Color(0xFFC792EA)
    else -> Color(0xFFD9778A)
}

@Composable
fun AirCard(w: Weather) {
    Glass("空气质量") {
        val air = w.realtime?.air
        if (air == null) {
            Text(UNAVAILABLE)
            return@Glass
        }
        val aqi = air.aqiChn
        Row(verticalAlignment = Alignment.Bottom) {
            Text(F.num(aqi), fontSize = 40.sp, color = if (aqi == null) Color.White else aqiColor(aqi))
            Text("  ${air.descChn.orEmpty()} · 国标 AQI（美标 ${F.num(air.aqiUsa)}）", Modifier.padding(bottom = 8.dp), color = Faded)
        }
        listOf(
            listOf("PM2.5" to measure(air.pm25, "", 0), "PM10" to measure(air.pm10, "", 0), "O₃" to measure(air.o3, "", 0)),
            listOf("NO₂" to measure(air.no2, "", 0), "SO₂" to measure(air.so2, "", 0), "CO" to measure(air.co, "")),
        ).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                row.forEach { (name, value) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value)
                        Text(name, color = Faded, fontSize = 12.sp)
                    }
                }
            }
        }
        Text("单位 μg/m³，CO 为 mg/m³", Modifier.padding(top = 8.dp), color = Faded, fontSize = 11.sp)
    }
}

@Composable
fun LifeCard(w: Weather) {
    Glass("生活指数") {
        val today = placeHour(w).take(10)
        val now = w.realtime
        val merged = w.daily?.firstOrNull { it.date == today }?.lifeIndex.orEmpty().toMap() +
            listOfNotNull(now?.comfort?.let { "舒适度" to it }, now?.ultraviolet?.let { "紫外线" to it })
        if (merged.isEmpty()) Text(UNAVAILABLE)
        merged.toList().chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                pair.forEach { (name, desc) ->
                    Column(Modifier.weight(1f)) {
                        Text(desc, fontWeight = FontWeight.Medium)
                        Text(name, color = Faded, fontSize = 12.sp)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SunCard(w: Weather) {
    Glass("日出日落") {
        val today = placeHour(w).take(10)
        val day = w.daily?.firstOrNull { it.date == today }
        if (day == null) {
            Text(if (w.daily == null) UNAVAILABLE else "数据已过期，请刷新")
            return@Glass
        }
        Row(Modifier.fillMaxWidth()) {
            Text("🌅 日出 ${day.sunrise ?: "--"}", Modifier.weight(1f))
            Text("🌇 日落 ${day.sunset ?: "--"}", Modifier.weight(1f))
        }
    }
}
