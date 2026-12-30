package io.github.caiyunweather.core

import kotlinx.serialization.json.*

private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
private fun JsonElement?.arr(): JsonArray? = this as? JsonArray
private fun JsonObject?.o(key: String): JsonObject? = this?.get(key).obj()
private fun JsonObject?.a(key: String): JsonArray? = this?.get(key).arr()
private fun JsonElement?.num(): Double? = (this as? JsonPrimitive)?.doubleOrNull
private fun JsonElement?.text(): String? =
    (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.takeIf { it.isNotBlank() }
private fun JsonObject?.n(key: String): Double? = this?.get(key).num()
private fun JsonObject?.s(key: String): String? = this?.get(key).text()

class ApiException(message: String, val httpCode: Int = 0) : Exception(message)

object Parser {
    fun parse(body: String, units: Units): Weather {
        val root = try {
            Json.parseToJsonElement(body).obj()
        } catch (e: Exception) {
            null
        } ?: throw ApiException("返回内容不是有效的 JSON")
        if (root.s("status") != "ok") {
            throw ApiException("彩云接口返回错误：${root.s("error") ?: root.s("status") ?: "未知"}")
        }
        val result = root.o("result") ?: throw ApiException("返回内容缺少 result")
        return Weather(
            realtime = result.o("realtime")?.let(::realtime),
            minutely = result.o("minutely")?.let(::minutely),
            hourly = result.o("hourly")?.let(::hourly),
            daily = result.o("daily")?.let(::daily),
            alerts = result.o("alert")?.a("content")?.mapNotNull { it.obj()?.let(::alert) },
            keypoint = result.s("forecast_keypoint"),
            units = units,
            tzShift = root.n("tzshift")?.toInt() ?: 28800,
        )
    }

    private fun wind(o: JsonObject?) = o?.let { Wind(it.n("speed"), it.n("direction")) }

    private fun realtime(r: JsonObject): Realtime {
        val precip = r.o("precipitation")
        val air = r.o("air_quality")
        val life = r.o("life_index")
        return Realtime(
            r.n("temperature"), r.n("apparent_temperature"), r.s("skycon"),
            r.n("humidity"), r.n("cloudrate"), r.n("pressure"),
            r.n("visibility"), r.n("dswrf"), wind(r.o("wind")),
            precip.o("local").n("intensity"),
            precip.o("nearest").n("distance"),
            precip.o("nearest").n("intensity"),
            air?.let {
                Air(
                    it.n("pm25"), it.n("pm10"), it.n("o3"), it.n("no2"), it.n("so2"), it.n("co"),
                    it.o("aqi").n("chn"), it.o("aqi").n("usa"), it.o("description").s("chn"),
                )
            },
            life.o("comfort").s("desc"),
            life.o("ultraviolet").s("desc"),
        )
    }

    private fun minutely(m: JsonObject): Minutely? {
        val values = (m.a("precipitation_2h") ?: m.a("precipitation"))?.map { it.num() ?: 0.0 }
        if (values.isNullOrEmpty()) return null
        return Minutely(
            values,
            m.a("probability")?.mapNotNull { it.num() }.orEmpty(),
            m.s("description"),
        )
    }

    private fun hourly(h: JsonObject): Hourly {
        // Index every series by its datetime so a missing series or entry does not shift the rest.
        fun index(array: JsonArray?) = array.orEmpty().mapNotNull { it.obj() }
            .mapNotNull { o -> o.s("datetime")?.let { it to o } }.toMap()

        val temp = index(h.a("temperature"))
        val apparent = index(h.a("apparent_temperature"))
        val sky = index(h.a("skycon"))
        val precip = index(h.a("precipitation"))
        val wind = index(h.a("wind"))
        val humidity = index(h.a("humidity"))
        val cloud = index(h.a("cloudrate"))
        val pressure = index(h.a("pressure"))
        val visibility = index(h.a("visibility"))
        val dswrf = index(h.a("dswrf"))
        val aqi = index(h.o("air_quality").a("aqi"))
        val pm25 = index(h.o("air_quality").a("pm25"))
        val hours = temp.keys.map { t ->
            Hour(
                t, temp[t].n("value"), apparent[t].n("value"), sky[t].s("value"),
                precip[t].n("value"), precip[t].n("probability"), wind(wind[t]),
                humidity[t].n("value"), cloud[t].n("value"), pressure[t].n("value"),
                visibility[t].n("value"), dswrf[t].n("value"),
                aqi[t].o("value").n("chn"), aqi[t].o("value").n("usa"), pm25[t].n("value"),
            )
        }
        return Hourly(h.s("description"), hours)
    }

    private fun daily(d: JsonObject): List<Day> {
        fun index(array: JsonArray?) = array.orEmpty().mapNotNull { it.obj() }
            .mapNotNull { o -> o.s("date")?.let { it.take(10) to o } }.toMap()

        fun range(o: JsonObject?) =
            o?.let { Range(it.n("max"), it.n("min"), it.n("avg"), it.n("probability")) }

        val series = d.keys.filter { d[it] is JsonArray }.associateWith { index(d.a(it)) }
        fun at(key: String, date: String) = series[key]?.get(date)
        fun segment(suffix: String, date: String) = Segment(
            range(at("temperature$suffix", date)),
            // Daily wind is {max:{speed,direction}, min, avg}.
            wind(at("wind$suffix", date).o("avg")),
            range(at("precipitation$suffix", date)),
            at("skycon$suffix", date).s("value"),
        )

        val air = d.o("air_quality")
        val pm25 = index(air.a("pm25"))
        val aqi = index(air.a("aqi"))
        fun aqiRange(date: String, standard: String) = aqi[date]?.let {
            Range(it.o("max").n(standard), it.o("min").n(standard), it.o("avg").n(standard))
        }
        val astro = index(d.a("astro"))
        val life = d.o("life_index")
        val lifeNames = listOf(
            "comfort" to "舒适度", "dressing" to "穿衣", "ultraviolet" to "紫外线",
            "carWashing" to "洗车", "coldRisk" to "感冒",
        )
        val lifeSeries = lifeNames.map { (key, name) -> name to index(life.a(key)) }
        val dates = series["temperature"]?.keys ?: series["skycon"]?.keys ?: emptySet()

        return dates.map { date ->
            Day(
                date, segment("", date), segment("_08h_20h", date), segment("_20h_32h", date),
                range(at("humidity", date)), range(at("cloudrate", date)),
                range(at("pressure", date)), range(at("visibility", date)),
                range(at("dswrf", date)), range(pm25[date]),
                aqiRange(date, "chn"), aqiRange(date, "usa"),
                astro[date].o("sunrise").s("time"), astro[date].o("sunset").s("time"),
                lifeSeries.mapNotNull { (name, m) -> m[date].s("desc")?.let { name to it } },
            )
        }
    }

    private fun alert(a: JsonObject): Alert {
        val title = a.s("title") ?: "气象预警"
        return Alert(
            a.s("alertId") ?: "$title-${a.n("pubtimestamp")}",
            a.s("code").orEmpty(), title, a.s("description").orEmpty(),
            a.s("source"), a.n("pubtimestamp")?.toLong(),
        )
    }
}
