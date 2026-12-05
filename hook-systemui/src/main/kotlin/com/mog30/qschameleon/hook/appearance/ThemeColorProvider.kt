package com.mog30.qschameleon.hook.appearance

import android.content.Context
import android.content.res.Configuration
import com.mog30.qschameleon.core.config.LayoutStylingConfig
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.TintConfig
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.theme.ColorMath
import com.mog30.qschameleon.core.theme.ResolvedPalette

class ThemeColorProvider {

    private data class CacheKey(
        val uiMode: Int,
        val seedSample: Int,
        val tint: TintConfig,
        val styling: LayoutStylingConfig
    )

    @Volatile
    private var cachedKey: CacheKey? = null

    @Volatile
    private var cachedPalette: ResolvedPalette? = null

    fun resolve(context: Context?, config: ModuleConfig): ResolvedPalette {
        val uiMode = context?.resources?.configuration?.uiMode ?: Configuration.UI_MODE_NIGHT_YES
        val isNight = (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val seedSample = readSystemColor(
            context,
            android.R.color.system_accent1_500,
            0xFF4C8DF6.toInt()
        )

        val key = CacheKey(uiMode, seedSample, config.tint, config.styling)
        cachedPalette?.let { if (cachedKey == key) return it }

        val tint = config.tint
        val styling = config.styling

        val accentActive = readSystemColor(
            context,
            if (isNight) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
            if (isNight) 0xFFA8C7FA.toInt() else 0xFF1B6EF3.toInt()
        )
        val accentToneForScrim = readSystemColor(
            context,
            if (isNight) android.R.color.system_accent1_800 else android.R.color.system_accent1_100,
            if (isNight) 0xFF0842A0.toInt() else 0xFFD3E3FD.toInt()
        )
        val neutralBg = readSystemColor(
            context,
            if (isNight) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50,
            if (isNight) 0xFF131416.toInt() else 0xFFF4F6FA.toInt()
        )
        val neutralSurface = readSystemColor(
            context,
            if (isNight) android.R.color.system_neutral1_800 else android.R.color.system_neutral1_100,
            if (isNight) 0xFF222428.toInt() else 0xFFE6E9EF.toInt()
        )
        val neutralVariant = readSystemColor(
            context,
            if (isNight) android.R.color.system_neutral2_800 else android.R.color.system_neutral2_100,
            if (isNight) 0xFF2A2D33.toInt() else 0xFFDFE3EC.toInt()
        )

        val rawScrimRgb = when (tint.mode) {
            TintMode.NONE -> if (isNight) 0xFF0E1013.toInt() else 0xFFF2F4F8.toInt()
            // Pixel blends a subtle accent undertone into the neutral shade scrim so wallpaper colors feel alive.
            TintMode.MATERIAL_YOU -> ColorMath.blend(neutralBg, accentToneForScrim, if (isNight) 0.24f else 0.20f)
            TintMode.CUSTOM -> tint.customColorArgb
        }

        val activeTileRgb = when (tint.mode) {
            TintMode.CUSTOM -> tint.customColorArgb
            else -> accentActive
        }

        val inactiveTileRgb = when (tint.mode) {
            TintMode.CUSTOM -> ColorMath.blend(neutralVariant, tint.customColorArgb, 0.22f)
            else -> ColorMath.blend(neutralSurface, neutralVariant, 0.5f)
        }

        val barRgb = when (tint.mode) {
            TintMode.CUSTOM -> ColorMath.blend(neutralSurface, tint.customColorArgb, 0.18f)
            else -> neutralSurface
        }

        val notifRgb = when {
            !styling.tintNotifications -> neutralBg
            tint.mode == TintMode.CUSTOM -> ColorMath.blend(neutralBg, tint.customColorArgb, 0.16f)
            tint.mode == TintMode.MATERIAL_YOU -> ColorMath.blend(neutralBg, neutralVariant, 0.35f)
            else -> neutralBg
        }

        val activeBg = ColorMath.withAlpha(activeTileRgb, tint.tileSurfaceAlpha)
        val inactiveBg = ColorMath.withAlpha(inactiveTileRgb, tint.tileSurfaceAlpha)
        val disabledBg = ColorMath.withAlpha(inactiveTileRgb, (tint.tileSurfaceAlpha * 0.45f).coerceAtLeast(0.2f))

        val onActive = ColorMath.bestReadableOn(activeTileRgb)
        val onInactive = ColorMath.bestReadableOn(inactiveTileRgb)

        val resolved = ResolvedPalette(
            isNightMode = isNight,
            scrimColorArgb = ColorMath.withAlpha(rawScrimRgb, tint.scrimAlpha),
            tileActiveArgb = activeBg,
            tileInactiveArgb = inactiveBg,
            tileDisabledArgb = disabledBg,
            barContainerArgb = ColorMath.withAlpha(barRgb, (tint.tileSurfaceAlpha * 0.92f).coerceIn(0.25f, 1f)),
            notifSurfaceArgb = ColorMath.withAlpha(notifRgb, styling.notifSurfaceAlpha),
            labelOnActiveArgb = onActive,
            labelOnInactiveArgb = onInactive,
            subLabelOnActiveArgb = ColorMath.withAlpha(onActive, 0.76f),
            subLabelOnInactiveArgb = ColorMath.withAlpha(onInactive, 0.70f),
            accentArgb = if (tint.mode == TintMode.CUSTOM) (tint.customColorArgb or 0xFF000000.toInt()) else accentActive
        )

        cachedKey = key
        cachedPalette = resolved
        return resolved
    }

    private fun readSystemColor(context: Context?, resId: Int, fallback: Int): Int {
        if (context == null) return fallback
        return runCatching { context.getColor(resId) }.getOrDefault(fallback)
    }
}
