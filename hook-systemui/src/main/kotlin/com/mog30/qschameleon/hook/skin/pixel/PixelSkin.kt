package com.mog30.qschameleon.hook.skin.pixel

import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.skin.BackdropFrameSpec
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.core.skin.TileVisualSpec
import com.mog30.qschameleon.core.theme.ResolvedPalette
import kotlin.math.pow

// Stage 2 skeleton for Pixel look; Stage 3 calibrates exact curves, Material You scrim balance, and tile layout.
class PixelSkin : QsSkin {
    override val id: SkinId = SkinId.PIXEL

    override fun computeBackdrop(
        expansion: Float,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): BackdropFrameSpec {
        val t = expansion.coerceIn(0f, 1f)
        val curved = if (t <= 0f) 0f else t.toDouble().pow(config.blur.curveExponent.toDouble()).toFloat()
        val radius = if (config.blur.enabled) config.blur.maxRadiusPx * curved else 0f

        // Pixel keeps shadows clean without Samsung's overly washed-out highlights.
        val minY = if (palette.isNightMode) 4f else 18f
        val maxY = if (palette.isNightMode) 215f else 248f

        return BackdropFrameSpec(
            blurEnabled = config.blur.enabled,
            radiusPx = radius,
            saturation = config.blur.saturation,
            curve = if (palette.isNightMode) 12f else 8f,
            minX = 0f,
            maxX = 255f,
            minY = minY,
            maxY = maxY,
            scrimColorArgb = palette.scrimColorArgb,
            scrimAlpha = config.tint.scrimAlpha * curved
        )
    }

    override fun computeTileSpec(
        isActive: Boolean,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): TileVisualSpec {
        return TileVisualSpec(
            cornerRadiusDp = 28f,
            backgroundArgb = if (isActive) palette.tileActiveArgb else palette.tileInactiveArgb,
            labelColorArgb = if (isActive) palette.labelOnActiveArgb else palette.labelOnInactiveArgb,
            horizontalPaddingDp = 16f,
            verticalPaddingDp = 12f
        )
    }
}
