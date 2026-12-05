package com.mog30.qschameleon.core.skin

import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.theme.ResolvedPalette

data class BackdropFrameSpec(
    val blurMode: BlurMode,
    val radiusPx: Float,
    val saturation: Float,
    val curve: Float,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val tintedScrimArgb: Int
)

data class TileVisualSpec(
    val cornerRadiusDp: Float,
    val backgroundArgb: Int,
    val iconTintArgb: Int,
    val labelColorArgb: Int,
    val subLabelColorArgb: Int
)

data class BarVisualSpec(
    val cornerRadiusDp: Float,
    val containerArgb: Int,
    val sliderTrackActiveArgb: Int
)

data class NotificationVisualSpec(
    val outerCornerRadiusDp: Float,
    val innerGroupCornerRadiusDp: Float,
    val surfaceArgb: Int,
    val alphaInt: Int
)

// Extension point for Stage 4 local AGSL shaders (ColorOS Liquid Glass).
interface SurfaceOverlayRenderer {
    val id: String
    fun isHardwareSupported(): Boolean
}

interface QsSkin {
    val id: SkinId

    fun computeBackdrop(
        expansion: Float,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): BackdropFrameSpec

    fun computeTileSpec(
        tileState: Int,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): TileVisualSpec

    fun computeBarSpec(
        palette: ResolvedPalette,
        config: ModuleConfig
    ): BarVisualSpec

    fun computeNotificationSpec(
        palette: ResolvedPalette,
        config: ModuleConfig
    ): NotificationVisualSpec

    fun createSurfaceOverlayRenderer(): SurfaceOverlayRenderer? = null

    companion object {
        const val TILE_STATE_UNAVAILABLE = 0
        const val TILE_STATE_INACTIVE = 1
        const val TILE_STATE_ACTIVE = 2
    }
}
