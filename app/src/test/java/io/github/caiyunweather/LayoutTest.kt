package io.github.caiyunweather

import io.github.caiyunweather.core.*
import org.junit.Assert.*
import org.junit.Test

class LayoutTest {
    private val all = Metric.values().toList()

    @Test fun defaultsShowEverything() {
        val list = Layout.decode(null, all)
        assertEquals(all, list.map { it.item })
        assertTrue(list.all { it.visible })
    }

    @Test fun keepsOrderAndHidden() {
        val list = Layout.decode("PRESSURE:0,WIND:1,GONE:1,WIND:0", all)
        assertEquals(Entry(Metric.PRESSURE, false), list[0])
        assertEquals(Entry(Metric.WIND, true), list[1])
        assertEquals(all.size, list.size)
        assertEquals(list, Layout.decode(Layout.encode(list), all))
    }

    @Test fun moving() {
        assertEquals(listOf("b", "a", "c"), Layout.move(listOf("a", "b", "c"), 1, -1))
        assertEquals(listOf("a", "b"), Layout.move(listOf("a", "b"), 0, -1))
    }
}
