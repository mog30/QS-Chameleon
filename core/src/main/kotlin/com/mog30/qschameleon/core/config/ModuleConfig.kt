package com.mog30.qschameleon.core.config

enum class SkinId(val key: String) {
    PIXEL("pixel"),
    COLOR_OS_GLASS("color_os_glass");

    companion object {
        fun fromKey(key: String?): SkinId =
            entries.firstOrNull { it.key == key } ?: PIXEL
    }
}

enum class BlurMode(val key: String) {
    STOCK("stock"),
    PIXEL("pixel"),
    TRANSPARENT("transparent");

    companion object {
        fun fromKey(key: String?): BlurMode =
            entries.firstOrNull { it.key == key } ?: PIXEL
    }
}

enum class TintMode(val key: String) {
    NONE("none"),
    MATERIAL_YOU("material_you"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): TintMode =
            entries.firstOrNull { it.key == key } ?: MATERIAL_YOU
    }
}

data class BlurConfig(
    val mode: BlurMode = BlurMode.PIXEL,
    val maxRadiusPx: Int = 115,
    val saturation: Float = 1.18f,
    val curveExponent: Float = 0.82f
)

data class TintConfig(
    val mode: TintMode = TintMode.MATERIAL_YOU,
    val customColorArgb: Int = 0xFF1E2638.toInt(),
    val scrimAlpha: Float = 0.36f,
    val tileSurfaceAlpha: Float = 0.90f
)

data class LayoutStylingConfig(
    val styleTiles: Boolean = true,
    val tileCornerRadiusDp: Float = 28f,
    val styleQsBars: Boolean = true,
    val barCornerRadiusDp: Float = 26f,
    val styleNotifications: Boolean = true,
    val notifCornerRadiusDp: Float = 24f,
    val notifGroupInnerRadiusDp: Float = 6f,
    val notifSurfaceAlpha: Float = 0.88f,
    val tintNotifications: Boolean = true
)

data class ModuleConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val moduleEnabled: Boolean = true,
    val skinId: SkinId = SkinId.PIXEL,
    val blur: BlurConfig = BlurConfig(),
    val tint: TintConfig = TintConfig(),
    val styling: LayoutStylingConfig = LayoutStylingConfig(),
    val debugLogging: Boolean = false,
    val safeModeResetToken: Long = 0L
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

object ConfigKeys {
    const val PREFS_GROUP = "qs_chameleon_config"

    const val SCHEMA_VERSION = "schema_version"
    const val MODULE_ENABLED = "module_enabled"
    const val SKIN_ID = "skin_id"
    const val DEBUG_LOGGING = "debug_logging"
    const val SAFE_MODE_RESET_TOKEN = "safe_mode_reset_token"

    const val BLUR_MODE = "blur_mode"
    const val BLUR_ENABLED_LEGACY = "blur_enabled"
    const val BLUR_MAX_RADIUS = "blur_max_radius"
    const val BLUR_SATURATION = "blur_saturation"
    const val BLUR_CURVE_EXPONENT = "blur_curve_exponent"

    const val TINT_MODE = "tint_mode"
    const val TINT_CUSTOM_COLOR = "tint_custom_color"
    const val TINT_SCRIM_ALPHA = "tint_scrim_alpha"
    const val TINT_TILE_ALPHA = "tint_tile_alpha"

    const val STYLE_TILES = "style_tiles"
    const val TILE_CORNER_RADIUS_DP = "tile_corner_radius_dp"
    const val STYLE_QS_BARS = "style_qs_bars"
    const val BAR_CORNER_RADIUS_DP = "bar_corner_radius_dp"
    const val STYLE_NOTIFICATIONS = "style_notifications"
    const val NOTIF_CORNER_RADIUS_DP = "notif_corner_radius_dp"
    const val NOTIF_GROUP_INNER_RADIUS_DP = "notif_group_inner_radius_dp"
    const val NOTIF_SURFACE_ALPHA = "notif_surface_alpha"
    const val TINT_NOTIFICATIONS = "tint_notifications"
}
