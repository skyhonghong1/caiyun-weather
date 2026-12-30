package io.github.caiyunweather.core

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

object CaiyunApi {
    fun url(token: String, lon: Double, lat: Double, units: Units, alert: Boolean): String {
        val t = URLEncoder.encode(token.trim(), "UTF-8")
        val position = String.format(Locale.US, "%.4f,%.4f", lon, lat)
        return "https://api.caiyunapp.com/v2.6/$t/$position/weather" +
            "?lang=zh_CN&unit=${units.param}&dailysteps=15&hourlysteps=360&alert=$alert"
    }

    /** Returns the raw response body. Error messages never contain the URL, which holds the token. */
    fun fetch(token: String, lon: Double, lat: Double, units: Units): String {
        return try {
            request(url(token, lon, lat, units, alert = true))
        } catch (e: ApiException) {
            // Some plans may reject the alert flag outright; try once without it.
            if (e.httpCode != 400 && e.httpCode != 422) throw e
            request(url(token, lon, lat, units, alert = false))
        }
    }

    private fun request(address: String): String {
        try {
            val connection = URL(address).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            try {
                val code = connection.responseCode
                if (code in 200..299) {
                    return connection.inputStream.bufferedReader().use { it.readText() }
                }
                val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw ApiException(describe(code, body), code)
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            throw ApiException("网络请求失败，请检查网络连接（${e.javaClass.simpleName}）")
        }
    }

    fun describe(code: Int, body: String): String {
        val detail = Regex("\"error\"\\s*:\\s*\"([^\"]{1,100})\"").find(body)?.groupValues?.get(1)
        val reason = when (code) {
            401, 403 -> "Token 无效或没有权限"
            429 -> "调用次数已用完或请求过于频繁"
            else -> "接口请求失败"
        }
        return "$reason（HTTP $code${detail?.let { "：$it" }.orEmpty()}）"
    }
}
