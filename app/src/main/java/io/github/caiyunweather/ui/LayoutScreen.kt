package io.github.caiyunweather.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.caiyunweather.core.Entry
import io.github.caiyunweather.core.Layout

@Composable
fun LayoutScreen(model: MainViewModel) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("用箭头调整顺序，用开关隐藏。修改立即生效。", style = MaterialTheme.typography.bodySmall)
        Text("首页卡片", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
        Arrange(model.modules, { it.title }, model::changeModules)
        Text("实况详情里的指标", Modifier.padding(top = 24.dp), style = MaterialTheme.typography.titleMedium)
        Arrange(model.metrics, { it.title }, model::changeMetrics)
    }
}

@Composable
private fun <T> Arrange(list: List<Entry<T>>, title: (T) -> String, onChange: (List<Entry<T>>) -> Unit) {
    list.forEachIndexed { i, entry ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title(entry.item), Modifier.weight(1f))
            IconButton(onClick = { onChange(Layout.move(list, i, -1)) }, enabled = i > 0) {
                Icon(Icons.Default.KeyboardArrowUp, "上移")
            }
            IconButton(onClick = { onChange(Layout.move(list, i, 1)) }, enabled = i < list.lastIndex) {
                Icon(Icons.Default.KeyboardArrowDown, "下移")
            }
            Switch(entry.visible, { on ->
                onChange(list.mapIndexed { j, e -> if (j == i) e.copy(visible = on) else e })
            })
        }
    }
}
