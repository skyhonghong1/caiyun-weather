package io.github.caiyunweather.data

import android.content.Context
import io.github.caiyunweather.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class Snapshot(val weather: Weather, val fetchedAt: Long)

class Repository(private val context: Context) {
    val store = Store(context)

    private fun file(location: Location, units: Units) =
        File(context.filesDir, "weather_${location.key}_${units.name}.json")

    fun cached(location: Location): Snapshot? = runCatching {
        val units = store.units
        val f = file(location, units)
        if (!f.exists()) return null
        val weather = Parser.parse(f.readText(), units)
        Snapshot(weather, f.lastModified())
    }.getOrNull()

    /** One API call per refresh. Throws [ApiException] with a message fit for the user. */
    suspend fun refresh(location: Location): Snapshot = withContext(Dispatchers.IO) {
        val token = store.token
        if (token.isEmpty()) throw ApiException("请先在设置中填写彩云 Token")
        val units = store.units
        store.countCall()
        val body = CaiyunApi.fetch(token, location.lon, location.lat, units)
        val weather = Parser.parse(body, units)
        file(location, units).writeText(body)
        Snapshot(weather, System.currentTimeMillis())
    }

    /** The cached "gps" file belongs to old coordinates once the device has moved. */
    fun discardGpsCache() {
        Units.entries.forEach { file(Location("", 0.0, 0.0, true), it).delete() }
    }

    val places: PlaceIndex by lazy {
        context.assets.open("places.tsv").bufferedReader().useLines { PlaceIndex.parse(it) }
    }

    private val regions: Regions by lazy {
        context.assets.open("regions.tsv").bufferedReader().useLines { Regions.parse(it) }
    }

    /** Turns a raw GPS fix into a location with API coordinates and a readable name. */
    suspend fun fromGps(lon: Double, lat: Double): Location = withContext(Dispatchers.Default) {
        // Outline test uses the raw fix; the sub-kilometre offset only matters right on a border.
        val (x, y) = if (regions.isMainland(lon, lat)) Gcj02.fromWgs84(lon, lat) else lon to lat
        val name = places.nearest(x, y)?.name?.substringAfter(' ') ?: "当前位置"
        Location(name, x, y, isGps = true)
    }
}
