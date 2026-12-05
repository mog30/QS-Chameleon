package com.mog30.qschameleon.data

import android.content.Context
import android.content.SharedPreferences
import com.mog30.qschameleon.core.config.BlurConfig
import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.ConfigKeys
import com.mog30.qschameleon.core.config.LayoutStylingConfig
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintConfig
import com.mog30.qschameleon.core.config.TintMode
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FrameworkStatus(
    val active: Boolean = false,
    val frameworkName: String = "Not connected",
    val apiVersion: Int = 0
)

class ConfigRepository(context: Context) {
    private val appContext = context.applicationContext
    private val localPrefs: SharedPreferences =
        appContext.getSharedPreferences(ConfigKeys.PREFS_GROUP, Context.MODE_PRIVATE)

    @Volatile
    private var xposedService: XposedService? = null

    private val _frameworkStatus = MutableStateFlow(FrameworkStatus())
    val frameworkStatus: StateFlow<FrameworkStatus> = _frameworkStatus.asStateFlow()

    private val _config = MutableStateFlow(readConfig(localPrefs))
    val config: StateFlow<ModuleConfig> = _config.asStateFlow()

    private val serviceListener = object : XposedServiceHelper.OnServiceListener {
        override fun onServiceBind(service: XposedService) {
            xposedService = service
            _frameworkStatus.value = FrameworkStatus(
                active = true,
                frameworkName = "${service.frameworkName} ${service.frameworkVersion}",
                apiVersion = service.apiVersion
            )
            val remote = service.getRemotePreferences(ConfigKeys.PREFS_GROUP)
            _config.value = readConfig(remote)
        }

        override fun onServiceDied(service: XposedService) {
            xposedService = null
            _frameworkStatus.value = FrameworkStatus(active = false, frameworkName = "Service disconnected")
        }
    }

    fun bindService() {
        runCatching {
            XposedServiceHelper.registerListener(serviceListener)
        }
    }

    fun update(transform: (ModuleConfig) -> ModuleConfig) {
        val next = transform(_config.value)
        _config.value = next
        writeConfig(localPrefs, next)
        xposedService?.let { service ->
            runCatching {
                writeConfig(service.getRemotePreferences(ConfigKeys.PREFS_GROUP), next)
            }
        }
    }

    fun resetToPixelDefaults() {
        val currentToken = _config.value.safeModeResetToken
        val currentDebug = _config.value.debugLogging
        update {
            ModuleConfig(
                debugLogging = currentDebug,
                safeModeResetToken = currentToken
            )
        }
    }

    fun resetSafeMode() {
        update { it.copy(safeModeResetToken = System.currentTimeMillis()) }
    }

    fun restartSystemUi(): Boolean {
        return runCatching {
            val proc = ProcessBuilder("su", "-c", "pkill -f com.android.systemui").start()
            proc.waitFor() == 0
        }.getOrDefault(false)
    }

    private fun readConfig(prefs: SharedPreferences): ModuleConfig {
        val blurMode = if (prefs.contains(ConfigKeys.BLUR_MODE)) {
            BlurMode.fromKey(prefs.getString(ConfigKeys.BLUR_MODE, BlurMode.PIXEL.key))
        } else if (prefs.contains(ConfigKeys.BLUR_ENABLED_LEGACY) && !prefs.getBoolean(ConfigKeys.BLUR_ENABLED_LEGACY, true)) {
            BlurMode.TRANSPARENT
        } else {
            BlurMode.PIXEL
        }

        return ModuleConfig(
            schemaVersion = prefs.getInt(ConfigKeys.SCHEMA_VERSION, ModuleConfig.CURRENT_SCHEMA_VERSION),
            moduleEnabled = prefs.getBoolean(ConfigKeys.MODULE_ENABLED, true),
            skinId = SkinId.fromKey(prefs.getString(ConfigKeys.SKIN_ID, SkinId.PIXEL.key)),
            blur = BlurConfig(
                mode = blurMode,
                maxRadiusPx = prefs.getInt(ConfigKeys.BLUR_MAX_RADIUS, 115),
                saturation = prefs.getFloat(ConfigKeys.BLUR_SATURATION, 1.18f),
                curveExponent = prefs.getFloat(ConfigKeys.BLUR_CURVE_EXPONENT, 0.82f)
            ),
            tint = TintConfig(
                mode = TintMode.fromKey(prefs.getString(ConfigKeys.TINT_MODE, TintMode.MATERIAL_YOU.key)),
                customColorArgb = prefs.getInt(ConfigKeys.TINT_CUSTOM_COLOR, 0xFF1E2638.toInt()),
                scrimAlpha = prefs.getFloat(ConfigKeys.TINT_SCRIM_ALPHA, 0.36f),
                tileSurfaceAlpha = prefs.getFloat(ConfigKeys.TINT_TILE_ALPHA, 0.90f)
            ),
            styling = LayoutStylingConfig(
                styleTiles = prefs.getBoolean(ConfigKeys.STYLE_TILES, true),
                tileCornerRadiusDp = prefs.getFloat(ConfigKeys.TILE_CORNER_RADIUS_DP, 28f),
                styleQsBars = prefs.getBoolean(ConfigKeys.STYLE_QS_BARS, true),
                barCornerRadiusDp = prefs.getFloat(ConfigKeys.BAR_CORNER_RADIUS_DP, 26f),
                styleNotifications = prefs.getBoolean(ConfigKeys.STYLE_NOTIFICATIONS, true),
                notifCornerRadiusDp = prefs.getFloat(ConfigKeys.NOTIF_CORNER_RADIUS_DP, 24f),
                notifGroupInnerRadiusDp = prefs.getFloat(ConfigKeys.NOTIF_GROUP_INNER_RADIUS_DP, 6f),
                notifSurfaceAlpha = prefs.getFloat(ConfigKeys.NOTIF_SURFACE_ALPHA, 0.88f),
                tintNotifications = prefs.getBoolean(ConfigKeys.TINT_NOTIFICATIONS, true)
            ),
            debugLogging = prefs.getBoolean(ConfigKeys.DEBUG_LOGGING, false),
            safeModeResetToken = prefs.getLong(ConfigKeys.SAFE_MODE_RESET_TOKEN, 0L)
        )
    }

    private fun writeConfig(prefs: SharedPreferences, cfg: ModuleConfig) {
        prefs.edit()
            .putInt(ConfigKeys.SCHEMA_VERSION, cfg.schemaVersion)
            .putBoolean(ConfigKeys.MODULE_ENABLED, cfg.moduleEnabled)
            .putString(ConfigKeys.SKIN_ID, cfg.skinId.key)
            .putString(ConfigKeys.BLUR_MODE, cfg.blur.mode.key)
            .putInt(ConfigKeys.BLUR_MAX_RADIUS, cfg.blur.maxRadiusPx)
            .putFloat(ConfigKeys.BLUR_SATURATION, cfg.blur.saturation)
            .putFloat(ConfigKeys.BLUR_CURVE_EXPONENT, cfg.blur.curveExponent)
            .putString(ConfigKeys.TINT_MODE, cfg.tint.mode.key)
            .putInt(ConfigKeys.TINT_CUSTOM_COLOR, cfg.tint.customColorArgb)
            .putFloat(ConfigKeys.TINT_SCRIM_ALPHA, cfg.tint.scrimAlpha)
            .putFloat(ConfigKeys.TINT_TILE_ALPHA, cfg.tint.tileSurfaceAlpha)
            .putBoolean(ConfigKeys.STYLE_TILES, cfg.styling.styleTiles)
            .putFloat(ConfigKeys.TILE_CORNER_RADIUS_DP, cfg.styling.tileCornerRadiusDp)
            .putBoolean(ConfigKeys.STYLE_QS_BARS, cfg.styling.styleQsBars)
            .putFloat(ConfigKeys.BAR_CORNER_RADIUS_DP, cfg.styling.barCornerRadiusDp)
            .putBoolean(ConfigKeys.STYLE_NOTIFICATIONS, cfg.styling.styleNotifications)
            .putFloat(ConfigKeys.NOTIF_CORNER_RADIUS_DP, cfg.styling.notifCornerRadiusDp)
            .putFloat(ConfigKeys.NOTIF_GROUP_INNER_RADIUS_DP, cfg.styling.notifGroupInnerRadiusDp)
            .putFloat(ConfigKeys.NOTIF_SURFACE_ALPHA, cfg.styling.notifSurfaceAlpha)
            .putBoolean(ConfigKeys.TINT_NOTIFICATIONS, cfg.styling.tintNotifications)
            .putBoolean(ConfigKeys.DEBUG_LOGGING, cfg.debugLogging)
            .putLong(ConfigKeys.SAFE_MODE_RESET_TOKEN, cfg.safeModeResetToken)
            .apply()
    }
}
