package io.github.caiyunweather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import io.github.caiyunweather.core.Text as Format

@Composable
private fun Header(title: String, range: String) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    Text(range, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Axis(labels: List<String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
    }
}

private fun <T> ends(values: List<T>): List<T> =
    if (values.size < 3) values else listOf(values.first(), values[values.size / 2], values.last())

/** Line chart; missing values leave a gap. */
@Composable
fun LineChart(title: String, series: List<List<Double?>>, labels: List<String>, unit: String) {
    val all = series.flatten().filterNotNull()
    if (all.isEmpty()) return
    val min = all.min()
    val max = all.max()
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Header(title, "最低 ${Format.num(min, 1)} · 最高 ${Format.num(max, 1)} $unit")
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(vertical = 8.dp)) {
            val span = (max - min).takeIf { it > 0 } ?: 1.0
            series.forEachIndexed { s, values ->
                val step = if (values.size > 1) size.width / (values.size - 1) else 0f
                fun point(i: Int, v: Double) =
                    Offset(i * step, (size.height * (1 - (v - min) / span)).toFloat())
                values.forEachIndexed { i, v ->
                    if (v == null) return@forEachIndexed
                    val previous = values.getOrNull(i - 1)
                    if (previous != null) {
                        drawLine(colors[s % colors.size], point(i - 1, previous), point(i, v), 2.dp.toPx())
                    }
                    if (values.size <= 24) drawCircle(colors[s % colors.size], 3.dp.toPx(), point(i, v))
                }
            }
        }
        Axis(ends(labels))
    }
}

@Composable
fun BarChart(title: String, values: List<Double?>, labels: List<String>, unit: String) {
    if (values.all { it == null }) return
    val max = values.filterNotNull().maxOrNull() ?: 0.0
    val color = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Header(title, if (max <= 0) "此时段无降水" else "最大 ${Format.num(max, 2)} $unit")
        Canvas(Modifier.fillMaxWidth().height(80.dp).padding(top = 8.dp)) {
            drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (max <= 0) return@Canvas
            val width = size.width / values.size
            values.forEachIndexed { i, v ->
                val h = (size.height * ((v ?: 0.0) / max)).toFloat()
                drawRect(color, Offset(i * width, size.height - h), Size(width * 0.8f, h))
            }
        }
        Axis(ends(labels))
    }
}
