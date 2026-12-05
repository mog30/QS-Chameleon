package com.mog30.qschameleon.core

import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.theme.ColorMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathAndConfigTest {

    @Test
    fun enumsFallbackToDefaultsOnUnknownKey() {
        assertEquals(SkinId.PIXEL, SkinId.fromKey("unknown"))
        assertEquals(BlurMode.PIXEL, BlurMode.fromKey("invalid"))
        assertEquals(BlurMode.TRANSPARENT, BlurMode.fromKey("transparent"))
        assertEquals(TintMode.MATERIAL_YOU, TintMode.fromKey(null))
    }

    @Test
    fun contrastRatioAndReadableSelectionWork() {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        assertEquals(21.0, ColorMath.contrastRatio(white, black), 0.1)
        assertEquals(0xFFF5F7FA.toInt(), ColorMath.bestReadableOn(0xFF101318.toInt()))
        assertEquals(0xFF111418.toInt(), ColorMath.bestReadableOn(0xFFECEFF4.toInt()))
    }

    @Test
    fun hexParseAndFormatRoundTrip() {
        val parsed = ColorMath.parseHexOrNull("#2A5BD7")
        assertEquals(0xFF2A5BD7.toInt(), parsed)
        assertEquals("#2A5BD7", ColorMath.toHexRgb(parsed!!))
        assertNull(ColorMath.parseHexOrNull("not-a-hex"))
    }

    @Test
    fun scaleAlphaScalesExistingAlphaChannel() {
        val base = ColorMath.withAlpha(0xFF336699.toInt(), 0.5f)
        val half = ColorMath.scaleAlpha(base, 0.5f)
        assertTrue(ColorMath.alpha(half) in 62..65)
        assertEquals(0x33, ColorMath.red(half))
    }
}
