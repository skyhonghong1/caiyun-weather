package io.github.caiyunweather.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.caiyunweather.core.Entry
import io.github.caiyunweather.core.Layout
import io.github.caiyunweather.core.Metric
import io.github.caiyunweather.core.Module
import io.github.caiyunweather.core.Units
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Coordinates are stored ready to send to the API (GCJ-02 in mainland China, WGS-84 elsewhere). */
data class Location(val name: String, val lon: Double, val lat: Double, val isGps: Boolean = false) {
    val key: String get() = if (isGps) "gps" else "%.4f_%.4f".format(java.util.Locale.US, lon, lat)

    fun toJson(): JSONObject =
        JSONObject().put("name", name).put("lon", lon).put("lat", lat).put("gps", isGps)

    companion object {
        fun fromJson(o: JSONObject) =
            Location(o.getString("name"), o.getDouble("lon"), o.getDouble("lat"), o.optBoolean("gps"))
    }
}

class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString("token", null)?.let(::decrypt).orEmpty()
        set(value) {
            val trimmed = value.trim()
            prefs.edit().apply {
                if (trimmed.isEmpty()) remove("token") else putString("token", encrypt(trimmed))
            }.apply()
        }

    var units: Units
        get() = runCatching { Units.valueOf(prefs.getString("units", "METRIC")!!) }.getOrDefault(Units.METRIC)
        set(value) = prefs.edit().putString("units", value.name).apply()

    /** 0 follows the system, 1 light, 2 dark. */
    var theme: Int
        get() = prefs.getInt("theme", 0)
        set(value) = prefs.edit().putInt("theme", value).apply()

    /** Hours between background refreshes; 0 means refresh by hand only. */
    var intervalHours: Int
        get() = prefs.getInt("interval", 0)
        set(value) = prefs.edit().putInt("interval", value).apply()

    var modules: List<Entry<Module>>
        get() = Layout.decode(prefs.getString("modules", null), Module.values().toList())
        set(value) = prefs.edit().putString("modules", Layout.encode(value)).apply()

    var metrics: List<Entry<Metric>>
        get() = Layout.decode(prefs.getString("metrics", null), Metric.values().toList())
        set(value) = prefs.edit().putString("metrics", Layout.encode(value)).apply()

    /** Refreshes made by this app today; each one costs one API call. */
    val callsToday: Int
        get() = if (prefs.getString("callDay", null) == today()) prefs.getInt("calls", 0) else 0

    fun countCall() {
        val count = callsToday + 1
        prefs.edit().putString("callDay", today()).putInt("calls", count).apply()
    }

    private fun today() = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    var notify: Boolean
        get() = prefs.getBoolean("notify", false)
        set(value) = prefs.edit().putBoolean("notify", value).apply()

    var current: Location?
        get() = prefs.getString("current", null)?.let {
            runCatching { Location.fromJson(JSONObject(it)) }.getOrNull()
        }
        set(value) = prefs.edit().putString("current", value?.toJson()?.toString()).apply()

    var favorites: List<Location>
        get() = runCatching {
            val array = JSONArray(prefs.getString("favorites", "[]"))
            List(array.length()) { Location.fromJson(array.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        set(value) = prefs.edit()
            .putString("favorites", JSONArray(value.map { it.toJson() }).toString()).apply()

    var lastRainNotice: Long
        get() = prefs.getLong("lastRain", 0)
        set(value) = prefs.edit().putLong("lastRain", value).apply()

    var notifiedAlerts: Set<String>
        get() = prefs.getStringSet("alerts", emptySet())!!.toSet()
        set(value) = prefs.edit().putStringSet("alerts", value).apply()

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(plain.toByteArray())
        return Base64.encodeToString(data, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String? = runCatching {
        val data = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        String(cipher.doFinal(data, 12, data.size - 12))
    }.getOrNull()

    private companion object {
        const val KEY_ALIAS = "caiyun_token"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
