package com.mog30.qschameleon.hook.compat

import android.graphics.drawable.GradientDrawable
import android.view.View
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext

interface SystemUiAdapter {
    val id: String
    fun supports(env: OneUiEnvironment): Boolean
    fun installHooks(ctx: HookContext)
}

abstract class BaseSamsungOneUiAdapter : SystemUiAdapter {

    override fun installHooks(ctx: HookContext) {
        installBackdropBlurHook(ctx)
        installBackgroundTintHook(ctx)
        installSplitModeTracker(ctx)
        installVersionSpecificHooks(ctx)
    }

    protected abstract fun installVersionSpecificHooks(ctx: HookContext)

    private fun installBackdropBlurHook(ctx: HookContext) {
        val method = ctx.resolver.findMethod(CLS_QS_COLOR_CURVE, "setFraction", Float::class.javaPrimitiveType!!)
        if (method == null) {
            ctx.runner.recordStatus(FEAT_BACKDROP_BLUR, HookState.SKIPPED, "QSColorCurve.setFraction not found")
            return
        }

        ctx.runner.hook(
            featureId = FEAT_BACKDROP_BLUR,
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
    }

    private fun installBackgroundTintHook(ctx: HookContext) {
        val method = ctx.resolver.findMethod(CLS_PANEL_BG_BINDER, "adjustColorHSV", Int::class.javaPrimitiveType!!)
        if (method == null) {
            ctx.runner.recordStatus(FEAT_BACKDROP_TINT, HookState.SKIPPED, "SecPanelBackgroundBinder.adjustColorHSV not found")
            return
        }

        ctx.runner.hook(
            featureId = FEAT_BACKDROP_TINT,
            target = method,
            onAfter = { chain, result ->
                val cfg = ctx.config
                if (!cfg.moduleEnabled || cfg.tint.mode == TintMode.NONE) return@hook result
                val binder = chain.thisObject ?: return@hook result
                val viewField = ctx.resolver.findField(binder.javaClass, "view")
                val bgView = runCatching { viewField?.get(binder) as? View }.getOrNull()
                ctx.blurEngine.resolveScrimColor(bgView?.context, cfg, ctx.activeSkin(), 1f)
            }
        )
    }

    private fun installSplitModeTracker(ctx: HookContext) {
        val method = ctx.resolver.findMethod(CLS_SPLIT_HELPER, "setEnabled\$1", Boolean::class.javaPrimitiveType!!)
            ?: ctx.resolver.findMethodByNamePrefix(CLS_SPLIT_HELPER, "setEnabled", paramCount = 1)
        if (method == null) {
            ctx.runner.recordStatus(FEAT_SPLIT_TRACKER, HookState.SKIPPED, "SecPanelSplitHelper.setEnabled not found")
            return
        }

        ctx.runner.hook(
            featureId = FEAT_SPLIT_TRACKER,
            target = method,
            onAfter = { chain, result ->
                val enabled = chain.getArg(0) as? Boolean
                if (enabled != null) {
                    ctx.env.splitShadeEnabled = enabled
                    ctx.logger.d("Split shade mode updated: $enabled")
                }
                result
            }
        )
    }

    protected fun applySkeletonTileRounding(view: View, ctx: HookContext) {
        val cfg = ctx.config
        if (!cfg.moduleEnabled) return
        val palette = ctx.colorProvider.resolve(view.context, cfg.tint)
        val spec = ctx.activeSkin().computeTileSpec(isActive = false, palette = palette, config = cfg)
        val radiusPx = spec.cornerRadiusDp * view.resources.displayMetrics.density
        val bg = view.background
        if (bg is GradientDrawable) {
            bg.cornerRadius = radiusPx
        }
    }

    companion object {
        const val CLS_QS_COLOR_CURVE = "com.android.systemui.blur.QSColorCurve"
        const val CLS_PANEL_BG_BINDER = "com.android.systemui.blur.ui.viewbinder.SecPanelBackgroundBinder"
        const val CLS_SPLIT_HELPER = "com.android.systemui.shade.SecPanelSplitHelper"
        const val CLS_SEC_QS_TILE_VIEW = "com.android.systemui.qs.tileimpl.SecQSTileView"

        const val FEAT_BACKDROP_BLUR = "backdrop_blur"
        const val FEAT_BACKDROP_TINT = "backdrop_tint"
        const val FEAT_SPLIT_TRACKER = "split_shade_tracker"
        const val FEAT_TILE_SKELETON = "tile_skeleton"
    }
}
