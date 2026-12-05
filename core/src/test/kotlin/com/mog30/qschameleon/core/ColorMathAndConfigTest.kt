package com.mog30.qschameleon.core

import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.theme.ColorMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathAndConfigTest {

    @Test
    fun skinAndTintFallbackToDefaultsOnUnknownKey() {
        assertEquals(SkinId.PIXEL, SkinId.fromKey("unknown"))
        assertEquals(TintMode.MATERIAL_YOU, TintMode.fromKey(null))
        assertEquals(SkinId.COLOR_OS_GLASS, SkinId.fromKey("color_os_glass"))
    }

    @Test
    fun contrastRatioAndReadableSelectionWork() {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        assertEquals(21.0, ColorMath.contrastRatio(white, black), 0.1)
        assertEquals(0xFFF5F7FA.toInt(), ColorMath.bestReadableOn(0xFF101318.toInt()))
        assertEquals(0xFF14171A.toInt(), ColorMath.bestReadableOn(0xFFECEFF4.toInt()))
    }

    @Test
    fun withAlphaClampsRange() {
        val c = ColorMath.withAlpha(0xFF112233.toInt(), 0.5f)
        assertTrue(ColorMath.alpha(c) in 126..128)
        assertEquals(0x11, ColorMath.red(c))
        assertEquals(0x22, ColorMath.green(c))
        assertEquals(0x33, ColorMath.blue(c))
    }
}
