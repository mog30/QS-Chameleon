package com.mog30.qschameleon.hook.config

import android.content.SharedPreferences
import com.mog30.qschameleon.core.config.BlurConfig
import com.mog30.qschameleon.core.config.ConfigKeys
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
        val next = ModuleConfig(
            schemaVersion = prefs.getInt(ConfigKeys.SCHEMA_VERSION, ModuleConfig.CURRENT_SCHEMA_VERSION),
            moduleEnabled = prefs.getBoolean(ConfigKeys.MODULE_ENABLED, true),
            skinId = SkinId.fromKey(prefs.getString(ConfigKeys.SKIN_ID, SkinId.PIXEL.key)),
            blur = BlurConfig(
                enabled = prefs.getBoolean(ConfigKeys.BLUR_ENABLED, true),
                maxRadiusPx = prefs.getInt(ConfigKeys.BLUR_MAX_RADIUS, 110).coerceIn(0, 300),
                saturation = prefs.getFloat(ConfigKeys.BLUR_SATURATION, 1.15f).coerceIn(0.5f, 2.0f),
                curveExponent = prefs.getFloat(ConfigKeys.BLUR_CURVE_EXPONENT, 0.85f).coerceIn(0.3f, 2.5f)
            ),
            tint = TintConfig(
                mode = TintMode.fromKey(prefs.getString(ConfigKeys.TINT_MODE, TintMode.MATERIAL_YOU.key)),
                customColorArgb = prefs.getInt(ConfigKeys.TINT_CUSTOM_COLOR, 0xFF1F242D.toInt()),
                scrimAlpha = prefs.getFloat(ConfigKeys.TINT_SCRIM_ALPHA, 0.32f).coerceIn(0f, 0.85f),
                tileSurfaceAlpha = prefs.getFloat(ConfigKeys.TINT_TILE_ALPHA, 0.86f).coerceIn(0.2f, 1.0f)
            ),
            debugLogging = prefs.getBoolean(ConfigKeys.DEBUG_LOGGING, false),
            safeModeResetToken = prefs.getLong(ConfigKeys.SAFE_MODE_RESET_TOKEN, 0L)
        )
        current = next
        logger.debugEnabled = next.debugLogging
        logger.d("Config reloaded: enabled=${next.moduleEnabled}, skin=${next.skinId}, blur=${next.blur.maxRadiusPx}")
        listeners.forEach { runCatching { it(next) } }
    }
}
