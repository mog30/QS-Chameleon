package com.mog30.qschameleon.hook.compat

import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext

class SafeFallbackAdapter : SystemUiAdapter {
    override val id: String = "safe_fallback"

    override fun supports(env: OneUiEnvironment): Boolean = true

    override fun installHooks(ctx: HookContext) {
        val method = ctx.resolver.findMethod(
            BaseSamsungOneUiAdapter.CLS_QS_COLOR_CURVE,
            "setFraction",
            Float::class.javaPrimitiveType!!
        )
        if (method == null) {
            ctx.runner.recordStatus(
                BaseSamsungOneUiAdapter.FEAT_BACKDROP_BLUR,
                HookState.FALLBACK,
                "Unsupported One UI (${ctx.env.displayVersion}); hooks bypassed safely"
            )
            return
        }

        ctx.runner.hook(
            featureId = BaseSamsungOneUiAdapter.FEAT_BACKDROP_BLUR,
            target = method,
            onAfter = { chain, result ->
                val cfg = ctx.config
                if (!cfg.moduleEnabled) return@hook result
                val targetObj = chain.thisObject ?: return@hook result
                val fraction = (chain.getArg(0) as? Float) ?: return@hook result
                ctx.blurEngine.applyToQsColorCurve(targetObj, fraction, cfg, ctx.activeSkin())
                result
            }
        )
        ctx.runner.recordStatus("adapter_mode", HookState.FALLBACK, ctx.env.displayVersion)
    }
}
