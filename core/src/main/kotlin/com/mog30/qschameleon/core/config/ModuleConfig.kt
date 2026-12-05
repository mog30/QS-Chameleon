package com.mog30.qschameleon.core.config

enum class SkinId(val key: String) {
    PIXEL("pixel"),
    COLOR_OS_GLASS("color_os_glass");

    companion object {
        fun fromKey(key: String?): SkinId =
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
    val enabled: Boolean = true,
    val maxRadiusPx: Int = 110,
    val saturation: Float = 1.15f,
    val curveExponent: Float = 0.85f
)

data class TintConfig(
    val mode: TintMode = TintMode.MATERIAL_YOU,
    val customColorArgb: Int = 0xFF1F242D.toInt(),
    val scrimAlpha: Float = 0.32f,
    val tileSurfaceAlpha: Float = 0.86f
)

data class ModuleConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val moduleEnabled: Boolean = true,
    val skinId: SkinId = SkinId.PIXEL,
    val blur: BlurConfig = BlurConfig(),
    val tint: TintConfig = TintConfig(),
    val debugLogging: Boolean = false,
    val safeModeResetToken: Long = 0L
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object ConfigKeys {
    const val PREFS_GROUP = "qs_chameleon_config"

    const val SCHEMA_VERSION = "schema_version"
    const val MODULE_ENABLED = "module_enabled"
    const val SKIN_ID = "skin_id"
    const val DEBUG_LOGGING = "debug_logging"
    const val SAFE_MODE_RESET_TOKEN = "safe_mode_reset_token"

    const val BLUR_ENABLED = "blur_enabled"
    const val BLUR_MAX_RADIUS = "blur_max_radius"
    const val BLUR_SATURATION = "blur_saturation"
    const val BLUR_CURVE_EXPONENT = "blur_curve_exponent"

    const val TINT_MODE = "tint_mode"
    const val TINT_CUSTOM_COLOR = "tint_custom_color"
    const val TINT_SCRIM_ALPHA = "tint_scrim_alpha"
    const val TINT_TILE_ALPHA = "tint_tile_alpha"
}
