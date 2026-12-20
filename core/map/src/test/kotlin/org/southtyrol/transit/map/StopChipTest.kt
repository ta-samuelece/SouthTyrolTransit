package org.southtyrol.transit.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StopChipTest {
    @Test fun defaultMapContentHidesStopLabels() {
        assertEquals(StopLabels.OFF, MapContent().stopLabels)
        assertEquals(15f, STOP_LABEL_ZOOM)
    }

    @Test fun chipMetricsStayWithinBoundsAndPreservePadding() {
        for (density in listOf(1f, 2f, 2.75f, 3f)) {
            val m = stopChipMetrics(density)
            assertTrue(m.widthPx > 0 && m.heightPx > 0)
            for ((a, b) in m.stretchX) assertTrue("stretchX $a..$b", a > 0f && a < b && b < m.widthPx)
            for ((a, b) in m.stretchY) assertTrue("stretchY $a..$b", a > 0f && a < b && b < m.heightPx)
            val (left, top, right, bottom) = m.content
            assertTrue("horizontal padding", left >= 6f * density && (m.widthPx - right) >= 6f * density && left < right)
            assertTrue("vertical padding", top >= 3f * density && (m.heightPx - bottom) >= 3f * density && top < bottom)
        }
    }

    @Test fun stopLabelTextColorsAreOpaqueAndDistinct() {
        val light = stopLabelTextColor(dark = false, selected = false)
        val lightSelected = stopLabelTextColor(dark = false, selected = true)
        val dark = stopLabelTextColor(dark = true, selected = false)
        val darkSelected = stopLabelTextColor(dark = true, selected = true)
        for (c in listOf(light, lightSelected, dark, darkSelected)) {
            assertEquals(0xFF, (c ushr 24) and 0xFF)
        }
        assertNotEquals(light, dark)
        assertNotEquals(light, lightSelected)
        assertNotEquals(dark, darkSelected)
    }
}
