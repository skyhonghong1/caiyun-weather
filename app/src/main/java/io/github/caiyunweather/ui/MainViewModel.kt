package io.github.caiyunweather.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.caiyunweather.core.ApiException
import io.github.caiyunweather.core.Entry
import io.github.caiyunweather.core.Metric
import io.github.caiyunweather.core.Module
import io.github.caiyunweather.core.Place
import io.github.caiyunweather.core.Units
import io.github.caiyunweather.data.Location
import io.github.caiyunweather.data.Repository
import io.github.caiyunweather.data.Snapshot
import io.github.caiyunweather.location.Locator
import io.github.caiyunweather.notify.RefreshWorker
import io.github.caiyunweather.widget.WeatherWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = Repository(app)
    private val store = repository.store
    private val locator = Locator(app)
    private var job: Job? = null

    var location by mutableStateOf(store.current)
        private set
    var snapshot by mutableStateOf(location?.let(repository::cached))
        private set
    var loading by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var favorites by mutableStateOf(store.favorites)
        private set
    var theme by mutableStateOf(store.theme)
        private set
    var units by mutableStateOf(store.units)
        private set
    var interval by mutableStateOf(store.intervalHours)
        private set
    var notify by mutableStateOf(store.notify)
        private set
    var modules by mutableStateOf(store.modules)
        private set
    var metrics by mutableStateOf(store.metrics)
        private set
    var calls by mutableStateOf(store.callsToday)
        private set
    var hasToken by mutableStateOf(store.token.isNotEmpty())
        private set
    var results by mutableStateOf(emptyList<Place>())
        private set

    fun token() = store.token
    fun hasLocationPermission() = locator.hasPermission()

    /** On return to the app. In manual mode it never calls the API. */
    fun onResume() {
        // The background worker may have fetched newer data already.
        location?.let(repository::cached)?.let { snapshot = it }
        calls = store.callsToday
        if (interval == 0) return
        val old = snapshot?.let { System.currentTimeMillis() - it.fetchedAt > 10 * 60_000 } ?: true
        if (old && hasToken && !loading && location != null) refresh()
    }

    fun refresh() {
        val target = location ?: return
        start { if (target.isGps && locator.hasPermission()) locateAndLoad() else load(target) }
    }

    fun useGps() = start { locateAndLoad() }

    fun select(target: Location) {
        choose(target)
        // In manual mode a place that already has data is shown without a new call.
        if (interval == 0 && snapshot != null) {
            job?.cancel()
            loading = false
            message = null
        } else {
            start { load(target) }
        }
    }

    private fun choose(target: Location) {
        location = target
        store.current = target
        snapshot = repository.cached(target)
        WeatherWidget.update(getApplication())
    }

    private fun start(block: suspend () -> Unit) {
        job?.cancel()
        job = viewModelScope.launch {
            loading = true
            message = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                message = e.message
            } catch (e: Exception) {
                // Only the type: other messages could contain the request URL and token.
                message = "出错了（${e.javaClass.simpleName}）"
            } finally {
                if (job === coroutineContext[Job]) loading = false
            }
        }
    }

    private suspend fun locateAndLoad() {
        val fix = locator.locate()
        if (fix == null) {
            message = "定位失败，请检查定位权限和开关，或手动搜索城市"
            return
        }
        val target = repository.fromGps(fix.longitude, fix.latitude)
        val old = store.current
        if (old == null || !old.isGps || old.lon != target.lon || old.lat != target.lat) {
            repository.discardGpsCache()
        }
        choose(target)
        load(target)
    }

    private suspend fun load(target: Location) {
        if (store.token.isEmpty()) {
            message = "请先在设置中填写彩云 Token"
            return
        }
        try {
            snapshot = repository.refresh(target)
        } finally {
            calls = store.callsToday
        }
        WeatherWidget.update(getApplication())
    }

    fun search(query: String) {
        viewModelScope.launch {
            results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                repository.places.search(query)
            }
        }
    }

    fun toggleFavorite(target: Location) {
        val saved = target.copy(isGps = false)
        favorites = if (favorites.any { it.key == saved.key }) {
            favorites.filterNot { it.key == saved.key }
        } else {
            favorites + saved
        }
        store.favorites = favorites
    }

    fun isFavorite(target: Location) = favorites.any { it.key == target.copy(isGps = false).key }

    /** Saving a token also tests it with one real request. */
    fun saveToken(value: String) {
        store.token = value
        hasToken = store.token.isNotEmpty()
        if (!hasToken) {
            message = "Token 已清除"
            return
        }
        val target = location ?: Location("北京市", 116.4074, 39.9042)
        start {
            if (location == null) choose(target)
            load(target)
            message = "Token 可用"
        }
    }

    fun changeUnits(value: Units) {
        store.units = value
        units = value
        snapshot = location?.let(repository::cached)
        WeatherWidget.update(getApplication())
        onResume()
    }

    fun changeTheme(value: Int) {
        store.theme = value
        theme = value
    }

    fun changeInterval(value: Int) {
        store.intervalHours = value
        interval = value
        RefreshWorker.schedule(getApplication())
    }

    fun changeModules(value: List<Entry<Module>>) {
        store.modules = value
        modules = value
    }

    fun changeMetrics(value: List<Entry<Metric>>) {
        store.metrics = value
        metrics = value
    }

    fun changeNotify(value: Boolean) {
        store.notify = value
        notify = value
        RefreshWorker.schedule(getApplication())
    }
}
