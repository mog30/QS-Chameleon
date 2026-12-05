package com.mog30.qschameleon.hook.config

import android.content.SharedPreferences
import com.mog30.qschameleon.core.config.BlurConfig
import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.ConfigKeys
import com.mog30.qschameleon.core.config.LayoutStylingConfig
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintConfig
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.hook.safety.HookLogger
import io.github.libxposed.api.XposedInterface
import java.util.concurrent.CopyOnWriteArrayList

class SystemUiConfigBridge(
    private val xposed: XposedInterface,
    private val logger: HookLogger
) {
    @Volatile
    var current: ModuleConfig = ModuleConfig()
        private set

    private var remotePrefs: SharedPreferences? = null
    private val listeners = CopyOnWriteArrayList<(ModuleConfig) -> Unit>()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, _ ->
        reloadFrom(prefs)
    }

    fun init() {
        try {
            val prefs = xposed.getRemotePreferences(ConfigKeys.PREFS_GROUP)
            remotePrefs = prefs
            reloadFrom(prefs)
            prefs.registerOnSharedPreferenceChangeListener(prefListener)
        } catch (t: Throwable) {
            logger.w("RemotePreferences unavailable, using default config", t)
            current = ModuleConfig()
        }
    }

    fun addListener(listener: (ModuleConfig) -> Unit) {
        listeners.add(listener)
    }

    private fun reloadFrom(prefs: SharedPreferences) {
        val resolvedBlurMode = if (prefs.contains(ConfigKeys.BLUR_MODE)) {
            BlurMode.fromKey(prefs.getString(ConfigKeys.BLUR_MODE, BlurMode.PIXEL.key))
        } else if (prefs.contains(ConfigKeys.BLUR_ENABLED_LEGACY) && !prefs.getBoolean(ConfigKeys.BLUR_ENABLED_LEGACY, true)) {
            BlurMode.TRANSPARENT
        } else {
            BlurMode.PIXEL
        }

        val next = ModuleConfig(
            schemaVersion = prefs.getInt(ConfigKeys.SCHEMA_VERSION, ModuleConfig.CURRENT_SCHEMA_VERSION),
            moduleEnabled = prefs.getBoolean(ConfigKeys.MODULE_ENABLED, true),
            skinId = SkinId.fromKey(prefs.getString(ConfigKeys.SKIN_ID, SkinId.PIXEL.key)),
            blur = BlurConfig(
                mode = resolvedBlurMode,
                maxRadiusPx = prefs.getInt(ConfigKeys.BLUR_MAX_RADIUS, 115).coerceIn(0, 300),
                saturation = prefs.getFloat(ConfigKeys.BLUR_SATURATION, 1.18f).coerceIn(0.5f, 2.2f),
                curveExponent = prefs.getFloat(ConfigKeys.BLUR_CURVE_EXPONENT, 0.82f).coerceIn(0.3f, 2.5f)
            ),
            tint = TintConfig(
                mode = TintMode.fromKey(prefs.getString(ConfigKeys.TINT_MODE, TintMode.MATERIAL_YOU.key)),
                customColorArgb = prefs.getInt(ConfigKeys.TINT_CUSTOM_COLOR, 0xFF1E2638.toInt()),
                scrimAlpha = prefs.getFloat(ConfigKeys.TINT_SCRIM_ALPHA, 0.36f).coerceIn(0f, 0.90f),
                tileSurfaceAlpha = prefs.getFloat(ConfigKeys.TINT_TILE_ALPHA, 0.90f).coerceIn(0.25f, 1.0f)
            ),
            styling = LayoutStylingConfig(
                styleTiles = prefs.getBoolean(ConfigKeys.STYLE_TILES, true),
                tileCornerRadiusDp = prefs.getFloat(ConfigKeys.TILE_CORNER_RADIUS_DP, 28f).coerceIn(8f, 44f),
                styleQsBars = prefs.getBoolean(ConfigKeys.STYLE_QS_BARS, true),
                barCornerRadiusDp = prefs.getFloat(ConfigKeys.BAR_CORNER_RADIUS_DP, 26f).coerceIn(8f, 40f),
                styleNotifications = prefs.getBoolean(ConfigKeys.STYLE_NOTIFICATIONS, true),
                notifCornerRadiusDp = prefs.getFloat(ConfigKeys.NOTIF_CORNER_RADIUS_DP, 24f).coerceIn(8f, 36f),
                notifGroupInnerRadiusDp = prefs.getFloat(ConfigKeys.NOTIF_GROUP_INNER_RADIUS_DP, 6f).coerceIn(2f, 20f),
                notifSurfaceAlpha = prefs.getFloat(ConfigKeys.NOTIF_SURFACE_ALPHA, 0.88f).coerceIn(0.35f, 1.0f),
                tintNotifications = prefs.getBoolean(ConfigKeys.TINT_NOTIFICATIONS, true)
            ),
            debugLogging = prefs.getBoolean(ConfigKeys.DEBUG_LOGGING, false),
            safeModeResetToken = prefs.getLong(ConfigKeys.SAFE_MODE_RESET_TOKEN, 0L)
        )
        current = next
        logger.debugEnabled = next.debugLogging
        logger.d("Config reloaded: enabled=${next.moduleEnabled}, blur=${next.blur.mode}, tint=${next.tint.mode}")
        listeners.forEach { runCatching { it(next) } }
    }
}
