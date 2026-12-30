package io.github.caiyunweather.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caiyunweather.core.Module
import io.github.caiyunweather.core.Text as F
import io.github.caiyunweather.data.Snapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WeatherPage(model: MainViewModel, snapshot: Snapshot, editLayout: () -> Unit) {
    val w = snapshot.weather
    val now = w.realtime
    val age = System.currentTimeMillis() - snapshot.fetchedAt
    val today = w.daily?.firstOrNull { it.date == placeHour(w).take(10) }?.all?.temperature
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(F.icon(now?.skycon), fontSize = 56.sp)
                Text("${F.num(now?.temperature)}°", fontSize = 96.sp, fontWeight = FontWeight.Thin)
                Text(F.sky(now?.skycon), fontSize = 20.sp)
                if (today != null) {
                    Text("最高 ${F.num(today.max)}°  最低 ${F.num(today.min)}°", color = Faded)
                }
                w.keypoint?.let { Text(it, Modifier.padding(top = 10.dp), textAlign = TextAlign.Center) }
                val time = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(snapshot.fetchedAt))
                Text(
                    if (age > 3_600_000) "$time 的数据，已过去 ${age / 3_600_000} 小时，请刷新" else "$time 更新",
                    Modifier.padding(top = 6.dp),
                    color = if (age > 3_600_000) Color(0xFFFFD54F) else Faded,
                    fontSize = 12.sp,
                )
            }
        }
        // Alerts are safety information: always on top and not hideable.
        items(w.alerts.orEmpty().distinctBy { it.id }, key = { "alert-${it.id}" }) { AlertCard(it) }
        items(model.modules.filter { it.visible }, key = { it.item.name }) { entry ->
            when (entry.item) {
                Module.MINUTELY -> MinutelyCard(w, age > 2 * 3_600_000)
                Module.HOURLY -> HourlyCard(w)
                Module.DAILY -> DailyCard(w)
                Module.DETAILS -> DetailsCard(w, model.metrics)
                Module.AIR -> AirCard(w)
                Module.LIFE -> LifeCard(w)
                Module.SUN -> SunCard(w)
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when {
                        w.alerts == null -> "气象预警：当前套餐不可用"
                        w.alerts.isEmpty() -> "接口未返回生效中的预警，请以气象部门发布为准"
                        else -> "预警请以气象部门发布为准"
                    },
                    color = Faded, fontSize = 12.sp,
                )
                TextButton(onClick = editLayout) { Text("编辑显示与排序", color = Color.White) }
                Text("数据来自彩云天气", color = Faded, fontSize = 12.sp)
            }
        }
    }
}
