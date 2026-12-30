package io.github.caiyunweather.core

/** One user-arrangeable entry: a home page card or a row in the details card. */
data class Entry<T>(val item: T, val visible: Boolean)

enum class Module(val title: String) {
    MINUTELY("分钟级降水"), HOURLY("逐小时预报"), DAILY("逐日预报"), DETAILS("实况详情"),
    AIR("空气质量"), LIFE("生活指数"), SUN("日出日落"),
}

enum class Metric(val title: String, val icon: String) {
    APPARENT("体感温度", "🌡️"), WIND("风向风速", "🧭"), HUMIDITY("湿度", "💧"),
    PRESSURE("气压", "⏲️"), VISIBILITY("能见度", "👁️"), CLOUD("云量", "☁️"),
    PRECIP("本地降水强度", "🌧️"), NEAREST("最近降水带", "📍"), RADIATION("短波辐射", "☀️"),
}

object Layout {
    fun <T : Enum<T>> encode(list: List<Entry<T>>) =
        list.joinToString(",") { "${it.item.name}:${if (it.visible) 1 else 0}" }

    /** Keeps the saved order, drops unknown names and appends items added by a newer version. */
    fun <T : Enum<T>> decode(saved: String?, all: List<T>): List<Entry<T>> {
        val entries = saved.orEmpty().split(',').mapNotNull { part ->
            val item = all.firstOrNull { it.name == part.substringBefore(':') } ?: return@mapNotNull null
            Entry(item, part.substringAfter(':') != "0")
        }.distinctBy { it.item }
        return entries + all.filter { a -> entries.none { it.item == a } }.map { Entry(it, true) }
    }

    fun <T> move(list: List<T>, index: Int, delta: Int): List<T> {
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return list
        return list.toMutableList().apply { add(target, removeAt(index)) }
    }
}
