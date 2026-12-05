package com.mog30.qschameleon.hook.appearance

import android.content.Context
import android.content.res.Configuration
import com.mog30.qschameleon.core.config.TintConfig
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.theme.ColorMath
import com.mog30.qschameleon.core.theme.ResolvedPalette

class ThemeColorProvider {

    fun resolve(context: Context?, tint: TintConfig): ResolvedPalette {
        val isNight = if (context != null) {
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }

        val dynamicAccent = readSystemColor(
            context,
            if (isNight) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
            if (isNight) 0xFFA8C7FA.toInt() else 0xFF1B6EF3.toInt()
        )
        val dynamicNeutralSurface = readSystemColor(
            context,
            if (isNight) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50,
            if (isNight) 0xFF1A1C1E.toInt() else 0xFFF3F5F9.toInt()
        )
        val dynamicTileInactive = readSystemColor(
            context,
            if (isNight) android.R.color.system_neutral2_800 else android.R.color.system_neutral2_100,
            if (isNight) 0xFF282B30.toInt() else 0xFFE3E7EE.toInt()
        )

        val baseScrim = when (tint.mode) {
            TintMode.NONE -> if (isNight) 0xFF0E1013.toInt() else 0xFFEFF2F7.toInt()
            TintMode.MATERIAL_YOU -> dynamicNeutralSurface
            TintMode.CUSTOM -> tint.customColorArgb
        }

        val activeBg = when (tint.mode) {
            TintMode.CUSTOM -> ColorMath.withAlpha(tint.customColorArgb, tint.tileSurfaceAlpha)
            else -> ColorMath.withAlpha(dynamicAccent, tint.tileSurfaceAlpha)
        }

        val inactiveBg = when (tint.mode) {
            TintMode.CUSTOM -> ColorMath.withAlpha(
                ColorMath.blend(dynamicTileInactive, tint.customColorArgb, 0.25f),
                tint.tileSurfaceAlpha
            )
            else -> ColorMath.withAlpha(dynamicTileInactive, tint.tileSurfaceAlpha)
        }

        return ResolvedPalette(
            isNightMode = isNight,
            scrimColorArgb = ColorMath.withAlpha(baseScrim, tint.scrimAlpha),
            tileActiveArgb = activeBg,
            tileInactiveArgb = inactiveBg,
            labelOnActiveArgb = ColorMath.bestReadableOn(activeBg),
            labelOnInactiveArgb = ColorMath.bestReadableOn(inactiveBg),
            accentArgb = dynamicAccent
        )
    }

    private fun readSystemColor(context: Context?, resId: Int, fallback: Int): Int {
        if (context == null) return fallback
        return runCatching { context.getColor(resId) }.getOrDefault(fallback)
    }
}
