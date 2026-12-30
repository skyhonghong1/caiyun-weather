package io.github.caiyunweather.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caiyunweather.core.*
import io.github.caiyunweather.core.Text as F
import io.github.caiyunweather.data.Snapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val UNAVAILABLE = "当前套餐不可用（接口未返回此项数据）"
private val pad = PaddingValues(16.dp)

private fun stamp(millis: Long) = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun Field(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(name, Modifier.weight(2f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(3f))
    }
}

private fun temp(v: Double?, u: Units) = "${F.num(v)}${u.temp}"
private fun measure(v: Double?, unit: String, digits: Int = 1) =
    if (v == null) "--" else "${F.num(v, digits)} $unit"

@Composable
fun NowTab(snapshot: Snapshot) {
    val w = snapshot.weather
    val u = w.units
    val now = w.realtime
    LazyColumn(contentPadding = pad) {
        item {
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${F.icon(now?.skycon)} ${temp(now?.temperature, u)}", fontSize = 48.sp)
                Text("${F.sky(now?.skycon)} · 体感 ${temp(now?.apparent, u)}")
                w.keypoint?.let { Text(it, Modifier.padding(top = 8.dp), fontWeight = FontWeight.Medium) }
                Text("${stamp(snapshot.fetchedAt)} 获取", style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            Section("未来 2 小时降水") {
                val m = w.minutely
                if (m == null) Text(UNAVAILABLE) else {
                    m.description?.let { Text(it) }
                    BarChart("逐分钟降水强度", m.precipitation,
                        listOf("现在", "1 小时", "2 小时"), u.nowPrecip)
                    if (m.probability.size == 4) {
                        m.probability.forEachIndexed { i, p ->
                            Field("${i * 30}–${(i + 1) * 30} 分钟概率", F.percent(p))
                        }
                    }
                }
            }
        }
        item {
            Section("实况") {
                if (now == null) Text(UNAVAILABLE) else {
                    Field("湿度", F.percent(now.humidity))
                    Field("风", F.wind(now.wind, u))
                    Field("气压", F.pressure(now.pressure))
                    Field("能见度", measure(now.visibility, u.visibility))
                    Field("云量", F.percent(now.cloudrate))
                    Field("短波辐射", measure(now.dswrf, "W/m²", 0))
                    Field("本地降水", measure(now.precipLocal, u.nowPrecip, 2))
                    Field("最近降水带", measure(now.nearestDistance, "km"))
                    Field("该处降水强度", measure(now.nearestIntensity, u.nowPrecip, 2))
                }
            }
        }
        item {
            Section("空气质量") {
                val air = now?.air
                if (air == null) Text(UNAVAILABLE) else {
                    Field("AQI（国标）", "${F.num(air.aqiChn)} ${air.descChn.orEmpty()}")
                    Field("AQI（美标）", F.num(air.aqiUsa))
                    Field("PM2.5", measure(air.pm25, "μg/m³", 0))
                    Field("PM10", measure(air.pm10, "μg/m³", 0))
                    Field("O₃", measure(air.o3, "μg/m³", 0))
                    Field("NO₂", measure(air.no2, "μg/m³", 0))
                    Field("SO₂", measure(air.so2, "μg/m³", 0))
                    Field("CO", measure(air.co, "mg/m³"))
                }
            }
        }
        item {
            Section("生活指数") {
                val today = w.daily?.firstOrNull()?.lifeIndex.orEmpty().toMap()
                val merged = today + listOfNotNull(
                    now?.comfort?.let { "舒适度" to it }, now?.ultraviolet?.let { "紫外线" to it })
                if (merged.isEmpty()) Text(UNAVAILABLE) else merged.forEach { (k, v) -> Field(k, v) }
            }
        }
    }
}

@Composable
fun HourlyTab(w: Weather) {
    val hourly = w.hourly
    if (hourly == null || hourly.hours.isEmpty()) {
        Text(UNAVAILABLE, Modifier.padding(16.dp))
        return
    }
    val u = w.units
    var open by remember { mutableStateOf<String?>(null) }
    val chart = hourly.hours.take(24)
    val labels = chart.map { it.time.substring(11, 16) }
    LazyColumn(contentPadding = pad) {
        item {
            hourly.description?.let { Text(it) }
            Text("本次返回 ${hourly.hours.size} 小时，点按某行查看详情", style = MaterialTheme.typography.labelSmall)
            LineChart("24 小时温度", listOf(chart.map { it.temperature }), labels, u.temp)
            BarChart("24 小时降水", chart.map { it.precip }, labels, u.precip)
        }
        items(hourly.hours, key = { it.time }) { h ->
            Column(Modifier.fillMaxWidth().clickable { open = if (open == h.time) null else h.time }
                .padding(vertical = 10.dp)) {
                Row {
                    Text("${h.time.substring(5, 10)} ${h.time.substring(11, 16)}", Modifier.weight(3f))
                    Text("${F.icon(h.skycon)} ${F.sky(h.skycon)}", Modifier.weight(3f))
                    Text(temp(h.temperature, u), Modifier.weight(2f))
                }
                if (open == h.time) {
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
            HorizontalDivider()
        }
    }
}

@Composable
fun DailyTab(w: Weather) {
    val days = w.daily
    if (days.isNullOrEmpty()) {
        Text(UNAVAILABLE, Modifier.padding(16.dp))
        return
    }
    val u = w.units
    var open by remember { mutableStateOf<String?>(null) }
    val labels = days.map { it.date.substring(5) }
    LazyColumn(contentPadding = pad) {
        item {
            Text("本次返回 ${days.size} 天，点按某天查看详情", style = MaterialTheme.typography.labelSmall)
            LineChart("最高 / 最低温度",
                listOf(days.map { it.all.temperature?.max }, days.map { it.all.temperature?.min }),
                labels, u.temp)
            BarChart("日均降水", days.map { it.all.precip?.avg }, labels, u.precip)
        }
        items(days, key = { it.date }) { d ->
            Column(Modifier.fillMaxWidth().clickable { open = if (open == d.date) null else d.date }
                .padding(vertical = 10.dp)) {
                Row {
                    Text(d.date.substring(5), Modifier.weight(2f))
                    Text("${F.icon(d.all.skycon)} ${F.sky(d.all.skycon)}", Modifier.weight(3f))
                    Text("${F.num(d.all.temperature?.min)}° / ${F.num(d.all.temperature?.max)}°", Modifier.weight(2f))
                }
                if (open == d.date) DayDetail(d, u)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun DayDetail(d: Day, u: Units) {
    listOf("全天" to d.all, "白天 08–20 时" to d.daytime, "夜间 20–08 时" to d.night).forEach { (title, s) ->
        Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
        Field("天气", F.sky(s.skycon))
        Field("温度", "${temp(s.temperature?.min, u)} ~ ${temp(s.temperature?.max, u)}")
        Field("风", F.wind(s.wind, u))
        Field("降水（均值）", measure(s.precip?.avg, u.precip, 2))
        Field("降水概率", s.precip?.probability?.let { "${F.num(it)}%" } ?: "--")
    }
    Text("其他", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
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

@Composable
fun AlertTab(w: Weather) {
    val alerts = w.alerts
    LazyColumn(contentPadding = pad) {
        when {
            alerts == null -> item { Text(UNAVAILABLE) }
            alerts.isEmpty() -> item { Text("接口未返回生效中的预警。请以当地气象部门发布为准。") }
            else -> items(alerts) { a ->
                Section(a.title) {
                    val level = F.alertLevel(a.code)
                    if (level.isNotEmpty()) Field("级别", level)
                    a.source?.let { Field("发布单位", it) }
                    a.published?.let { Field("发布时间", stamp(it * 1000)) }
                    Text(a.description, Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
