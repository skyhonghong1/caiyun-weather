package io.github.caiyunweather.core

import kotlin.math.*

data class Place(val name: String, val lon: Double, val lat: Double)

/** Outlines of Chinese provinces (GCJ-02), used to decide whether to shift GPS fixes. */
class Regions private constructor(private val rings: List<Pair<Boolean, DoubleArray>>) {

    /** True only for mainland China; false for Hong Kong, Macau, Taiwan and abroad. */
    fun isMainland(lon: Double, lat: Double): Boolean {
        var mainland = false
        for ((isMain, ring) in rings) {
            if (!contains(ring, lon, lat)) continue
            if (!isMain) return false
            mainland = true
        }
        return mainland
    }

    private fun contains(r: DoubleArray, x: Double, y: Double): Boolean {
        var inside = false
        var j = r.size - 2
        var i = 0
        while (i < r.size) {
            val xi = r[i]; val yi = r[i + 1]; val xj = r[j]; val yj = r[j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
            i += 2
        }
        return inside
    }

    companion object {
        fun parse(lines: Sequence<String>) = Regions(
            lines.filter { it.isNotBlank() }.map { line ->
                val (kind, points) = line.split('\t', limit = 2)
                val values = points.split(',', ' ').map { it.toDouble() }.toDoubleArray()
                (kind == "M") to values
            }.toList()
        )
    }
}

object Gcj02 {
    private const val A = 6378245.0
    private const val EE = 0.00669342162296594323

    /** WGS-84 (what GPS reports) to GCJ-02. Returns longitude to latitude. */
    fun fromWgs84(lon: Double, lat: Double): Pair<Double, Double> {
        var dLat = transformLat(lon - 105.0, lat - 35.0)
        var dLon = transformLon(lon - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = dLat * 180.0 / (A * (1 - EE) / (magic * sqrtMagic) * PI)
        dLon = dLon * 180.0 / (A / sqrtMagic * cos(radLat) * PI)
        return (lon + dLon) to (lat + dLat)
    }

    private fun transformLat(x: Double, y: Double): Double {
        var r = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        r += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        r += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        r += (160.0 * sin(y / 12.0 * PI) + 320 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return r
    }

    private fun transformLon(x: Double, y: Double): Double {
        var r = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        r += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        r += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        r += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return r
    }
}

class PlaceIndex(private val places: List<Place>) {
    /** Every whitespace separated term must appear; shorter (higher level) names come first. */
    fun search(query: String, limit: Int = 50): List<Place> {
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        return places.asSequence()
            .filter { p -> terms.all { p.name.contains(it) } }
            .sortedWith(compareBy({ !it.name.substringAfterLast(' ').startsWith(terms.last()) }, { it.name.length }))
            .take(limit).toList()
    }

    /** Nearest district centre, or null when nothing is within [maxKm]. Used only as a label. */
    fun nearest(lon: Double, lat: Double, maxKm: Double = 80.0): Place? {
        val scale = cos(lat * PI / 180)
        fun distance(p: Place) = hypot((p.lon - lon) * scale, p.lat - lat) * 111.0
        return places.minByOrNull(::distance)?.takeIf { distance(it) <= maxKm }
    }

    companion object {
        fun parse(lines: Sequence<String>) = PlaceIndex(
            lines.filter { it.isNotBlank() }.map {
                val (name, lon, lat) = it.split('\t')
                Place(name, lon.toDouble(), lat.toDouble())
            }.toList()
        )
    }
}
