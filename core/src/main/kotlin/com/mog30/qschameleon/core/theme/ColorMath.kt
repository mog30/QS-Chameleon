package com.mog30.qschameleon.core.theme

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class ResolvedPalette(
    val isNightMode: Boolean,
    val scrimColorArgb: Int,
    val tileActiveArgb: Int,
    val tileInactiveArgb: Int,
    val tileDisabledArgb: Int,
    val barContainerArgb: Int,
    val notifSurfaceArgb: Int,
    val labelOnActiveArgb: Int,
    val labelOnInactiveArgb: Int,
    val subLabelOnActiveArgb: Int,
    val subLabelOnInactiveArgb: Int,
    val accentArgb: Int
)

object ColorMath {
    fun alpha(argb: Int): Int = (argb ushr 24) and 0xFF
    fun red(argb: Int): Int = (argb ushr 16) and 0xFF
    fun green(argb: Int): Int = (argb ushr 8) and 0xFF
    fun blue(argb: Int): Int = argb and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    fun withAlpha(argb: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).roundToInt()
        return (argb and 0x00FFFFFF) or (a shl 24)
    }

    fun scaleAlpha(argb: Int, factor: Float): Int {
        val scaled = (alpha(argb) * factor.coerceIn(0f, 1f)).roundToInt()
        return (argb and 0x00FFFFFF) or ((scaled and 0xFF) shl 24)
    }

    fun blend(baseArgb: Int, overlayArgb: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        val a = (alpha(baseArgb) * inv + alpha(overlayArgb) * t).roundToInt()
        val r = (red(baseArgb) * inv + red(overlayArgb) * t).roundToInt()
        val g = (green(baseArgb) * inv + green(overlayArgb) * t).roundToInt()
        val b = (blue(baseArgb) * inv + blue(overlayArgb) * t).roundToInt()
        return argb(a, r, g, b)
    }

    fun relativeLuminance(argb: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(red(argb)) +
            0.7152 * channel(green(argb)) +
            0.0722 * channel(blue(argb))
    }

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val bright = max(l1, l2)
        val dark = min(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    fun bestReadableOn(
        bgArgb: Int,
        lightArgb: Int = 0xFFF5F7FA.toInt(),
        darkArgb: Int = 0xFF111418.toInt()
    ): Int = if (contrastRatio(lightArgb, bgArgb) >= contrastRatio(darkArgb, bgArgb)) lightArgb else darkArgb

    fun toHexRgb(argb: Int): String =
        String.format("#%02X%02X%02X", red(argb), green(argb), blue(argb))

    fun parseHexOrNull(input: String): Int? {
        val cleaned = input.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            8 -> cleaned.toLongOrNull(16)?.toInt()
            else -> null
        }
    }
}
