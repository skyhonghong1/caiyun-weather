package io.github.caiyunweather.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private enum class Screen { WEATHER, PLACES, SETTINGS, LAYOUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(model: MainViewModel, dark: Boolean) {
    var screen by rememberSaveable { mutableStateOf(Screen.WEATHER) }
    BackHandler(screen != Screen.WEATHER) { screen = Screen.WEATHER }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) model.useGps() else model.message = "未授予定位权限，可手动搜索城市"
    }
    val useGps: () -> Unit = {
        if (model.hasLocationPermission()) model.useGps() else permission.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    val weatherPage = screen == Screen.WEATHER
    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !weatherPage && !dark
            isAppearanceLightNavigationBars = !weatherPage && !dark
        }
    }
    val background = if (weatherPage) {
        Modifier.background(skyBrush(model.snapshot?.weather?.realtime?.skycon, dark))
    } else {
        Modifier.background(MaterialTheme.colorScheme.background)
    }
    val content = if (weatherPage) Color.White else MaterialTheme.colorScheme.onBackground

    Box(Modifier.fillMaxSize().then(background)) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = content,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when (screen) {
                                Screen.WEATHER -> model.location?.let { if (it.isGps) "📍 ${it.name}" else it.name } ?: "彩云天气"
                                Screen.PLACES -> "选择地点"
                                Screen.SETTINGS -> "设置"
                                Screen.LAYOUT -> "显示与排序"
                            },
                            maxLines = 1,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = content,
                        navigationIconContentColor = content,
                        actionIconContentColor = content,
                    ),
                    navigationIcon = {
                        if (!weatherPage) IconButton(onClick = { screen = Screen.WEATHER }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    },
                    actions = {
                        if (weatherPage) {
                            IconButton(onClick = { model.refresh() }, enabled = !model.loading) {
                                Icon(Icons.Default.Refresh, "刷新")
                            }
                            IconButton(onClick = { screen = Screen.PLACES }) { Icon(Icons.Default.LocationOn, "地点") }
                            IconButton(onClick = { screen = Screen.SETTINGS }) { Icon(Icons.Default.Settings, "设置") }
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (model.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                model.message?.let {
                    Text(
                        it, Modifier.padding(16.dp, 8.dp),
                        color = if (weatherPage) Color(0xFFFFD54F) else MaterialTheme.colorScheme.error,
                    )
                }
                when (screen) {
                    Screen.PLACES -> PlacesScreen(model, useGps) { screen = Screen.WEATHER }
                    Screen.SETTINGS -> SettingsScreen(model) { screen = Screen.LAYOUT }
                    Screen.LAYOUT -> LayoutScreen(model)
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
                            snapshot == null -> Welcome(if (model.loading) "正在获取天气…" else "暂无数据", "刷新") {
                                model.refresh()
                            }
                            else -> WeatherPage(model, snapshot) { screen = Screen.LAYOUT }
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
