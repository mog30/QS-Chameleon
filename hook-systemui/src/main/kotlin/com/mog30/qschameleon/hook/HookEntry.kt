package com.mog30.qschameleon.hook

import com.mog30.qschameleon.hook.appearance.BackdropBlurEngine
import com.mog30.qschameleon.hook.appearance.ThemeColorProvider
import com.mog30.qschameleon.hook.compat.OneUi85Adapter
import com.mog30.qschameleon.hook.compat.OneUi90Adapter
import com.mog30.qschameleon.hook.compat.OneUiEnvironment
import com.mog30.qschameleon.hook.compat.SafeFallbackAdapter
import com.mog30.qschameleon.hook.compat.SymbolResolver
import com.mog30.qschameleon.hook.config.SystemUiConfigBridge
import com.mog30.qschameleon.hook.safety.CrashLoopWatchdog
import com.mog30.qschameleon.hook.safety.HookLogger
import com.mog30.qschameleon.hook.safety.SafeHookRunner
import com.mog30.qschameleon.hook.skin.SkinRegistry
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.io.File

class HookEntry : XposedModule() {

    private lateinit var logger: HookLogger

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        logger = HookLogger(this)
        logger.i("Module loaded in process=${param.processName}")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName != TARGET_SYSTEM_UI || !param.isFirstPackage) return

        val configBridge = SystemUiConfigBridge(this, logger).apply { init() }
        val watchdogFile = File(param.applicationInfo.deviceProtectedDataDir, "cache/qs_chameleon_boots.dat")
        val watchdog = CrashLoopWatchdog(watchdogFile, logger)
        if (watchdog.evaluateBoot(configBridge.current.safeModeResetToken)) {
            logger.e("Skipping all SystemUI hooks due to Safe Mode")
            return
        }

        val env = OneUiEnvironment.detect()
        val resolver = SymbolResolver(param.classLoader, param.applicationInfo.sourceDir, logger)
        val runner = SafeHookRunner(this, logger)
        val colorProvider = ThemeColorProvider()
        val blurEngine = BackdropBlurEngine(resolver, colorProvider)
        val skinRegistry = SkinRegistry()

        val ctx = HookContext(
            env = env,
            resolver = resolver,
            runner = runner,
            configBridge = configBridge,
            logger = logger,
            colorProvider = colorProvider,
            blurEngine = blurEngine,
            skinRegistry = skinRegistry
        )

        val adapters = listOf(OneUi85Adapter(), OneUi90Adapter(), SafeFallbackAdapter())
        val selected = adapters.first { it.supports(env) }
        logger.i("Binding adapter=${selected.id} for ${env.displayVersion}")
        selected.installHooks(ctx)
        logger.i("Hook summary: ${runner.snapshotStatuses().joinToString { "${it.featureId}=${it.state}" }}")
    }

    companion object {
        private const val TARGET_SYSTEM_UI = "com.android.systemui"
    }
}
