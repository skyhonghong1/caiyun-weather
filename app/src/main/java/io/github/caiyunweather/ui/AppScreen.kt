package io.github.caiyunweather.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private enum class Screen { WEATHER, PLACES, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(model: MainViewModel) {
    var screen by rememberSaveable { mutableStateOf(Screen.WEATHER) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(screen != Screen.WEATHER) { screen = Screen.WEATHER }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) model.useGps() else model.message = "未授予定位权限，可手动搜索城市"
    }
    val useGps = {
        if (model.hasLocationPermission()) model.useGps() else permission.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (screen) {
                            Screen.WEATHER -> model.location?.name ?: "彩云天气"
                            Screen.PLACES -> "选择地点"
                            Screen.SETTINGS -> "设置"
                        },
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    if (screen != Screen.WEATHER) IconButton(onClick = { screen = Screen.WEATHER }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    if (screen == Screen.WEATHER) {
                        IconButton(onClick = { model.refresh() }) { Icon(Icons.Default.Refresh, "刷新") }
                        IconButton(onClick = { screen = Screen.PLACES }) { Icon(Icons.Default.LocationOn, "地点") }
                        IconButton(onClick = { screen = Screen.SETTINGS }) { Icon(Icons.Default.Settings, "设置") }
                    }
                },
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (model.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            model.message?.let {
                Text(it, Modifier.padding(16.dp, 8.dp), color = MaterialTheme.colorScheme.error)
            }
            when (screen) {
                Screen.PLACES -> PlacesScreen(model, useGps) { screen = Screen.WEATHER }
                Screen.SETTINGS -> SettingsScreen(model)
                Screen.WEATHER -> {
                    val snapshot = model.snapshot
                    when {
                        !model.hasToken -> Welcome("填写你的彩云天气 Token 后即可使用。", "去设置") {
                            screen = Screen.SETTINGS
                        }
                        model.location == null -> {
                            Welcome("请选择要查看的地点。", "GPS 定位", useGps)
                            Welcome("", "搜索城市") { screen = Screen.PLACES }
                        }
                        snapshot == null -> Welcome(if (model.loading) "正在获取天气…" else "暂无数据", "重试") {
                            model.refresh()
                        }
                        else -> {
                            val titles = listOf("实况", "逐小时", "逐日", "预警")
                            TabRow(selectedTabIndex = tab) {
                                titles.forEachIndexed { i, title ->
                                    val count = if (i == 3) snapshot.weather.alerts?.size ?: 0 else 0
                                    Tab(selected = tab == i, onClick = { tab = i },
                                        text = { Text(if (count > 0) "$title($count)" else title) })
                                }
                            }
                            when (tab) {
                                0 -> NowTab(snapshot)
                                1 -> HourlyTab(snapshot.weather)
                                2 -> DailyTab(snapshot.weather)
                                else -> AlertTab(snapshot.weather)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Welcome(text: String, button: String, onClick: () -> Unit) {
    Column(Modifier.padding(24.dp, 12.dp)) {
        if (text.isNotEmpty()) Text(text)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onClick) { Text(button) }
    }
}
