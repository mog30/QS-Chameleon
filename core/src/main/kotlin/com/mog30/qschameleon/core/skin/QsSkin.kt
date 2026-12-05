package com.mog30.qschameleon.core.skin

import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.theme.ResolvedPalette

data class BackdropFrameSpec(
    val blurEnabled: Boolean,
    val radiusPx: Float,
    val saturation: Float,
    val curve: Float,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val scrimColorArgb: Int,
    val scrimAlpha: Float
)

data class TileVisualSpec(
    val cornerRadiusDp: Float,
    val backgroundArgb: Int,
    val labelColorArgb: Int,
    val horizontalPaddingDp: Float,
    val verticalPaddingDp: Float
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
        isActive: Boolean,
        palette: ResolvedPalette,
        config: ModuleConfig
    ): TileVisualSpec

    fun createSurfaceOverlayRenderer(): SurfaceOverlayRenderer? = null
}
