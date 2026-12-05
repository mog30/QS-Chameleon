package com.mog30.qschameleon.hook

import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.hook.appearance.BackdropBlurEngine
import com.mog30.qschameleon.hook.appearance.ThemeColorProvider
import com.mog30.qschameleon.hook.compat.OneUiEnvironment
import com.mog30.qschameleon.hook.compat.SymbolResolver
import com.mog30.qschameleon.hook.config.SystemUiConfigBridge
import com.mog30.qschameleon.hook.safety.HookLogger
import com.mog30.qschameleon.hook.safety.SafeHookRunner
import com.mog30.qschameleon.hook.skin.SkinRegistry
import com.mog30.qschameleon.hook.skin.pixel.PixelStyleApplicator

class HookContext(
    val env: OneUiEnvironment,
    val resolver: SymbolResolver,
    val runner: SafeHookRunner,
    val configBridge: SystemUiConfigBridge,
    val logger: HookLogger,
    val colorProvider: ThemeColorProvider,
    val blurEngine: BackdropBlurEngine,
    val skinRegistry: SkinRegistry
) {
    val styleApplicator: PixelStyleApplicator = PixelStyleApplicator(this)

    val config: ModuleConfig
        get() = configBridge.current

    fun activeSkin(): QsSkin = skinRegistry.get(config.skinId)
}
