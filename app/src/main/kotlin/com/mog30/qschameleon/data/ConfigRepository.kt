package com.mog30.qschameleon.data

import android.content.Context
import android.content.SharedPreferences
import com.mog30.qschameleon.core.config.BlurConfig
import com.mog30.qschameleon.core.config.ConfigKeys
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
        return ModuleConfig(
            schemaVersion = prefs.getInt(ConfigKeys.SCHEMA_VERSION, ModuleConfig.CURRENT_SCHEMA_VERSION),
            moduleEnabled = prefs.getBoolean(ConfigKeys.MODULE_ENABLED, true),
            skinId = SkinId.fromKey(prefs.getString(ConfigKeys.SKIN_ID, SkinId.PIXEL.key)),
            blur = BlurConfig(
                enabled = prefs.getBoolean(ConfigKeys.BLUR_ENABLED, true),
                maxRadiusPx = prefs.getInt(ConfigKeys.BLUR_MAX_RADIUS, 110),
                saturation = prefs.getFloat(ConfigKeys.BLUR_SATURATION, 1.15f),
                curveExponent = prefs.getFloat(ConfigKeys.BLUR_CURVE_EXPONENT, 0.85f)
            ),
            tint = TintConfig(
                mode = TintMode.fromKey(prefs.getString(ConfigKeys.TINT_MODE, TintMode.MATERIAL_YOU.key)),
                customColorArgb = prefs.getInt(ConfigKeys.TINT_CUSTOM_COLOR, 0xFF1F242D.toInt()),
                scrimAlpha = prefs.getFloat(ConfigKeys.TINT_SCRIM_ALPHA, 0.32f),
                tileSurfaceAlpha = prefs.getFloat(ConfigKeys.TINT_TILE_ALPHA, 0.86f)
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
            .putBoolean(ConfigKeys.BLUR_ENABLED, cfg.blur.enabled)
            .putInt(ConfigKeys.BLUR_MAX_RADIUS, cfg.blur.maxRadiusPx)
            .putFloat(ConfigKeys.BLUR_SATURATION, cfg.blur.saturation)
            .putFloat(ConfigKeys.BLUR_CURVE_EXPONENT, cfg.blur.curveExponent)
            .putString(ConfigKeys.TINT_MODE, cfg.tint.mode.key)
            .putInt(ConfigKeys.TINT_CUSTOM_COLOR, cfg.tint.customColorArgb)
            .putFloat(ConfigKeys.TINT_SCRIM_ALPHA, cfg.tint.scrimAlpha)
            .putFloat(ConfigKeys.TINT_TILE_ALPHA, cfg.tint.tileSurfaceAlpha)
            .putBoolean(ConfigKeys.DEBUG_LOGGING, cfg.debugLogging)
            .putLong(ConfigKeys.SAFE_MODE_RESET_TOKEN, cfg.safeModeResetToken)
            .apply()
    }
}
