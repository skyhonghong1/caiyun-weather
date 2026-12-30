package io.github.caiyunweather

import io.github.caiyunweather.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CoreTest {
    // Hand-written in the documented v2.6 shape; not a captured response.
    private val sample = """
    {"status":"ok","tzshift":28800,"result":{
     "realtime":{"temperature":3.4,"skycon":"CLOUDY","humidity":0.5,"wind":{"speed":10,"direction":90},
       "air_quality":{"pm25":12,"aqi":{"chn":30,"usa":50}},"life_index":{"comfort":{"index":1,"desc":"冷"}}},
     "hourly":{"description":"阴","temperature":[{"datetime":"2026-12-30T10:00+08:00","value":3},
       {"datetime":"2026-12-30T11:00+08:00","value":4}],
       "precipitation":[{"datetime":"2026-12-30T11:00+08:00","value":0.5,"probability":60}],
       "skycon":[{"datetime":"2026-12-30T11:00+08:00","value":"LIGHT_RAIN"}]},
     "daily":{"temperature":[{"date":"2026-12-30T00:00+08:00","max":5,"min":-2,"avg":1}],
       "wind":[{"date":"2026-12-30T00:00+08:00","avg":{"speed":8,"direction":0}}],
       "astro":[{"date":"2026-12-30T00:00+08:00","sunrise":{"time":"07:36"},"sunset":{"time":"16:59"}}],
       "life_index":{"dressing":[{"date":"2026-12-30T00:00+08:00","index":"7","desc":"寒冷"}]}},
     "forecast_keypoint":"今天阴"}}
    """

    @Test fun parsesAndMarksMissingBlocks() {
        val w = Parser.parse(sample, Units.METRIC)
        assertNull(w.minutely)
        assertNull(w.alerts)
        assertEquals(3.4, w.realtime!!.temperature!!, 0.0)
        assertNull(w.realtime!!.pressure)
        assertEquals(30.0, w.realtime!!.air!!.aqiChn!!, 0.0)
        assertNull(w.hourly!!.hours[0].precip)
        assertEquals(60.0, w.hourly!!.hours[1].probability!!, 0.0)
        val day = w.daily!!.single()
        assertEquals(-2.0, day.all.temperature!!.min!!, 0.0)
        assertEquals(8.0, day.all.wind!!.speed!!, 0.0)
        assertEquals("07:36", day.sunrise)
        assertEquals(listOf("穿衣" to "寒冷"), day.lifeIndex)
    }

    @Test fun parsesAlertsAndMinutely() {
        val body = """{"status":"ok","result":{"minutely":{"precipitation_2h":[0,0,0.4],"probability":[0.2]},
          "alert":{"content":[{"alertId":"a1","code":"0202","title":"暴雨黄色预警","pubtimestamp":1}]}}}"""
        val w = Parser.parse(body, Units.METRIC)
        assertEquals("a1", w.alerts!!.single().id)
        assertEquals("黄色", Text.alertLevel(w.alerts!!.single().code))
        assertEquals("约 2 分钟后有降水", RainRule.message(w))
    }

    @Test fun rainFallsBackToHourly() {
        assertTrue(RainRule.message(Parser.parse(sample, Units.METRIC))!!.startsWith("11:00"))
    }

    @Test(expected = ApiException::class) fun failedStatusThrows() {
        Parser.parse("""{"status":"failed","error":"token is invalid"}""", Units.METRIC)
    }

    @Test fun errorTextAndUrl() {
        assertTrue(CaiyunApi.describe(401, """{"error":"bad token"}""").contains("bad token"))
        assertTrue(CaiyunApi.url("abc", 116.4, 39.9, Units.METRIC, true)
            .startsWith("https://api.caiyunapp.com/v2.6/abc/116.4000,39.9000/weather?"))
    }

    @Test fun windNames() {
        assertEquals("北风", Text.windDirection(359.0))
        assertEquals("东风", Text.windDirection(90.0))
    }

    private fun asset(name: String) = File("src/main/assets/$name").readLines().asSequence()

    @Test fun mainlandDetection() {
        val regions = Regions.parse(asset("regions.tsv"))
        assertTrue("Beijing", regions.isMainland(116.40, 39.90))
        assertTrue("Shenzhen Futian", regions.isMainland(114.055, 22.541))
        assertTrue("Urumqi", regions.isMainland(87.62, 43.83))
        assertFalse("Hong Kong Central", regions.isMainland(114.158, 22.282))
        assertFalse("Macau", regions.isMainland(113.55, 22.19))
        assertFalse("Taipei", regions.isMainland(121.56, 25.04))
        assertFalse("Tokyo", regions.isMainland(139.69, 35.68))
        assertFalse("Seoul", regions.isMainland(126.98, 37.57))
    }

    @Test fun gcjShiftIsAFewHundredMetres() {
        val (lon, lat) = Gcj02.fromWgs84(116.3912, 39.9073)
        assertEquals(116.3974, lon, 0.001)
        assertEquals(39.9087, lat, 0.001)
    }

    @Test fun searchAndNearest() {
        val index = PlaceIndex.parse(asset("places.tsv"))
        assertEquals("北京市 朝阳区", index.search("北京 朝阳").first().name)
        assertTrue(index.search("深圳").first().name.endsWith("深圳市"))
        assertTrue(index.nearest(114.055, 22.541)!!.name.contains("深圳"))
        assertNull(index.nearest(139.69, 35.68))
        assertTrue(index.search(" ").isEmpty())
    }
}
