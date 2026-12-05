package com.mog30.qschameleon.hook.skin.pixel

import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.skin.BackdropFrameSpec
import com.mog30.qschameleon.core.skin.BarVisualSpec
import com.mog30.qschameleon.core.skin.NotificationVisualSpec
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.core.skin.TileVisualSpec
import com.mog30.qschameleon.core.theme.ColorMath
import com.mog30.qschameleon.core.theme.ResolvedPalette
import kotlin.math.pow
import kotlin.math.roundToInt

class PixelSkin : QsSkin {
    override val id: SkinId = SkinId.PIXEL

    override fun computeBackdrop(
        expansion: Float,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): BackdropFrameSpec {
        val t = expansion.coerceIn(0f, 1f)
        val curved = if (t <= 0f) 0f else t.toDouble().pow(config.blur.curveExponent.toDouble()).toFloat()

        val radius = when (config.blur.mode) {
            BlurMode.STOCK -> 0f
            BlurMode.TRANSPARENT -> 0f
            BlurMode.PIXEL -> config.blur.maxRadiusPx * curved
        }

        // Tuned against Pixel Android 16/17 shade: deep dark floor without Samsung's washed-out midtone haze.
        val minY = if (palette.isNightMode) 4f else 24f
        val maxY = if (palette.isNightMode) 202f else 246f
        val toneCurve = if (palette.isNightMode) -5f else 6f

        val scrimArgb = if (config.tint.mode == TintMode.NONE) {
            0x00000000
        } else {
            ColorMath.scaleAlpha(palette.scrimColorArgb, curved)
        }

        return BackdropFrameSpec(
            blurMode = config.blur.mode,
            radiusPx = radius,
            saturation = config.blur.saturation,
            curve = toneCurve,
            minX = 0f,
            maxX = 255f,
            minY = minY,
            maxY = maxY,
            tintedScrimArgb = scrimArgb
        )
    }

    override fun computeTileSpec(
        tileState: Int,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): TileVisualSpec {
        val isActive = tileState == QsSkin.TILE_STATE_ACTIVE
        val isUnavailable = tileState == QsSkin.TILE_STATE_UNAVAILABLE
        val bg = when {
            isActive -> palette.tileActiveArgb
            isUnavailable -> palette.tileDisabledArgb
            else -> palette.tileInactiveArgb
        }
        val fg = if (isActive) palette.labelOnActiveArgb else palette.labelOnInactiveArgb
        val subFg = if (isActive) palette.subLabelOnActiveArgb else palette.subLabelOnInactiveArgb

        return TileVisualSpec(
            cornerRadiusDp = config.styling.tileCornerRadiusDp,
            backgroundArgb = bg,
            iconTintArgb = if (isUnavailable) ColorMath.scaleAlpha(fg, 0.45f) else fg,
            labelColorArgb = if (isUnavailable) ColorMath.scaleAlpha(fg, 0.45f) else fg,
            subLabelColorArgb = if (isUnavailable) ColorMath.scaleAlpha(subFg, 0.45f) else subFg
        )
    }

    override fun computeBarSpec(
        palette: ResolvedPalette,
        config: ModuleConfig
    ): BarVisualSpec {
        return BarVisualSpec(
            cornerRadiusDp = config.styling.barCornerRadiusDp,
            containerArgb = palette.barContainerArgb,
            sliderTrackActiveArgb = palette.accentArgb
        )
    }

    override fun computeNotificationSpec(
        palette: ResolvedPalette,
        config: ModuleConfig
    ): NotificationVisualSpec {
        return NotificationVisualSpec(
            outerCornerRadiusDp = config.styling.notifCornerRadiusDp,
            innerGroupCornerRadiusDp = config.styling.notifGroupInnerRadiusDp,
            surfaceArgb = palette.notifSurfaceArgb or 0xFF000000.toInt(),
            alphaInt = (config.styling.notifSurfaceAlpha.coerceIn(0f, 1f) * 255f).roundToInt()
        )
    }
}
