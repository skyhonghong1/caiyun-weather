package io.github.caiyunweather.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.caiyunweather.core.Units
import io.github.caiyunweather.data.Location

@Composable
fun PlacesScreen(model: MainViewModel, useGps: () -> Unit, done: () -> Unit) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { model.search("") }
    Column(Modifier.padding(16.dp)) {
        Button(onClick = { useGps(); done() }, Modifier.fillMaxWidth()) { Text("使用 GPS 定位") }
        OutlinedTextField(
            query, { query = it; model.search(it) }, Modifier.fillMaxWidth(),
            label = { Text("搜索中国市、区、县") }, singleLine = true,
        )
        LazyColumn {
            if (query.isBlank()) {
                model.location?.let { current ->
                    item {
                        TextButton(onClick = { model.toggleFavorite(current) }) {
                            Text(if (model.isFavorite(current)) "取消收藏当前地点" else "收藏当前地点：${current.name}")
                        }
                    }
                }
                items(model.favorites, key = { it.key }) { favorite ->
                    PlaceRow(favorite.name, { model.select(favorite); done() }) {
                        IconButton(onClick = { model.toggleFavorite(favorite) }) {
                            Icon(Icons.Default.Delete, "删除收藏")
                        }
                    }
                }
            } else {
                if (model.results.isEmpty()) item { Text("没有匹配的地点", Modifier.padding(16.dp)) }
                items(model.results, key = { it.name }) { place ->
                    val target = Location(place.name.substringAfter(' '), place.lon, place.lat)
                    PlaceRow(place.name, { model.select(target); done() }) {
                        IconButton(onClick = { model.toggleFavorite(target) }) {
                            Icon(
                                Icons.Default.Star, "收藏",
                                tint = if (model.isFavorite(target)) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(name: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f).padding(vertical = 12.dp))
        trailing()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
fun SettingsScreen(model: MainViewModel, editLayout: () -> Unit) {
    var token by remember { mutableStateOf(model.token()) }
    var visible by remember { mutableStateOf(false) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) model.changeNotify(true) else model.message = "未授予通知权限"
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        OutlinedTextField(
            token, { token = it }, Modifier.fillMaxWidth(), label = { Text("彩云天气 API Token") },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { model.saveToken(token) }) { Text("保存并测试") }
            TextButton(onClick = { visible = !visible }) { Text(if (visible) "隐藏" else "显示") }
        }
        Text(
            "在 platform.caiyunapp.com 注册后获取。Token 只加密保存在本机。",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = editLayout, Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text("首页显示与排序")
        }
        Choice("单位", Units.entries.map { it to it.title }, model.units, model::changeUnits)
        Choice("外观", listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色"), model.theme, model::changeTheme)
        Choice(
            "自动刷新",
            listOf(0 to "不刷新") + listOf(1, 3, 6, 12).map { it to "$it 小时" },
            model.interval, model::changeInterval,
        )
        Text(
            if (model.interval == 0) "只在点刷新、定位、首次打开某地点或测试 Token 时请求。"
            else "按间隔后台刷新；打开应用时数据超过 10 分钟也会刷新。",
            style = MaterialTheme.typography.bodySmall,
        )
        Text("今天本应用已请求 ${model.calls} 次（每次消耗 1 次额度）", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("降雨和预警通知", Modifier.weight(1f))
            Switch(model.notify && model.interval != 0, enabled = model.interval != 0, onCheckedChange = { on ->
                if (on && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else model.changeNotify(on)
            })
        }
        Text(
            "通知需要先开启自动刷新。系统可能延迟或阻止后台任务，请勿将本应用作为灾害预警渠道。" +
                "使用 GPS 地点时，后台沿用上次打开应用时的位置。",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "天气数据来自彩云天气。区县坐标来自 AreaCity-JsSpider-StatsGov（MIT）。",
            Modifier.padding(top = 24.dp), style = MaterialTheme.typography.bodySmall,
        )
    }
}
