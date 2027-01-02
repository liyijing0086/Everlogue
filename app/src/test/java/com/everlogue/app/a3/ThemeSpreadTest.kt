package com.everlogue.app.a3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSpreadTest {
    @Test
    fun widthsAlwaysSumToOneAtEveryContinuouslyInterpolatedPosition() {
        for (count in 1..3) {
            for (step in 0..480) {
                val position = (count - 1) * step / 480f
                val widths = ThemeSpread.widths(position, count)
                assertEquals(count, widths.size)
                assertEquals(1f, widths.sum(), 1e-4f)
                assertTrue(widths.all { it > 0f })
            }
        }
    }

    @Test
    fun threeThemesUseTheSpecifiedSelectedAndCollapsedFractions() {
        for (selected in 0..2) {
            val widths = ThemeSpread.widths(selected.toFloat(), 3)
            assertEquals(0.575f, widths[selected], 1e-5f)
            widths.forEachIndexed { index, width ->
                if (index != selected) assertEquals(0.2125f, width, 1e-5f)
            }
        }
    }

    @Test
    fun partialThemeListsKeepTheSelectedFractionAndTheTotal() {
        val two = ThemeSpread.widths(0f, 2)
        assertEquals(0.575f, two[0], 1e-5f)
        assertEquals(0.425f, two[1], 1e-5f)
        assertEquals(1f, ThemeSpread.widths(0f, 1)[0], 0f)
        assertTrue(ThemeSpread.widths(0f, 0).isEmpty())
    }

    @Test
    fun midTransitionInterpolatesFromTheCurrentWidths() {
        val midpoint = ThemeSpread.widths(0.5f, 3)
        assertEquals(0.39375f, midpoint[0], 1e-5f)
        assertEquals(0.39375f, midpoint[1], 1e-5f)
        assertEquals(0.2125f, midpoint[2], 1e-5f)
        assertEquals(1f, midpoint.sum(), 1e-5f)
    }

    @Test
    fun seedsBindByStableIdNotByListPosition() {
        assertEquals(listOf("romance", "friendship", "patriotism"), ThemeSeeds.map { it.id })
        assertEquals("湖上有情", themeSeed("romance")!!.name)
        assertEquals("山水知音", themeSeed("friendship")!!.name)
        assertEquals("山河有志", themeSeed("patriotism")!!.name)
        assertEquals(0.50f, themeSeed("romance")!!.crop, 0f)
        assertEquals(0.72f, themeSeed("friendship")!!.crop, 0f)
        assertEquals(0.82f, themeSeed("patriotism")!!.crop, 0f)
        assertEquals("断桥忽逢一场雨，\n你会把伞借给谁？", themeSeed("romance")!!.quote)
        assertEquals("若有人听懂你的弦外之音，\n你愿为他再奏一曲吗？", themeSeed("friendship")!!.quote)
        assertEquals("若有一封信能穿越百年，\n你想写给谁？", themeSeed("patriotism")!!.quote)
        assertNull(themeSeed("unknown"))
    }
}
