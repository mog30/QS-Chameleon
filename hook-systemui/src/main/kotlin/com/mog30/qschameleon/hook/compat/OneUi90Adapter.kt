package com.mog30.qschameleon.hook.compat

import android.graphics.drawable.Drawable
import android.view.View
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext

class OneUi90Adapter : BaseSamsungOneUiAdapter() {
    override val id: String = "oneui_9_0"

    override fun supports(env: OneUiEnvironment): Boolean =
        env.track == OneUiTrack.ONE_UI_9_0

    override fun installVersionSpecificHooks(ctx: HookContext) {
        val tileLayout = ctx.resolver.findMethod(CLS_SEC_QS_TILE_VIEW, "updateLayout\$4\$1")
            ?: ctx.resolver.findMethodByNamePrefix(CLS_SEC_QS_TILE_VIEW, "updateLayout", paramCount = 0)
            ?: ctx.resolver.findMethodWithDexKit("oneui9_tile_updateLayout") { bridge ->
                bridge.findMethod {
                    matcher {
                        declaredClass = CLS_SEC_QS_TILE_VIEW
                        paramCount = 0
                        returnType = "void"
                    }
                }.firstOrNull { it.methodName.startsWith("updateLayout") }
                    ?.getMethodInstance(ctx.resolver.findClass(CLS_SEC_QS_TILE_VIEW)!!.classLoader!!)
            }

        if (tileLayout != null) {
            ctx.runner.hook(
                featureId = FEAT_TILE_LAYOUT,
                target = tileLayout,
                onAfter = { chain, result ->
                    (chain.thisObject as? View)?.let { ctx.styleApplicator.styleTileView(it) }
                    result
                }
            )
        } else {
            ctx.runner.recordStatus(FEAT_TILE_LAYOUT, HookState.SKIPPED, "SecQSTileView.updateLayout* not found")
        }

        // One UI 9SecQSNewBlurView builds its own SemBlurInfo.Builder for floating/split QS surfaces.
        val qsNewBlurBuilder = ctx.resolver.findMethod(CLS_SEC_QS_NEW_BLUR_VIEW, "getSemBlurInfoBuilder")
        if (qsNewBlurBuilder != null) {
            ctx.runner.hook(
                featureId = "oneui9_qs_new_blur_view",
                target = qsNewBlurBuilder,
                onAfter = { chain, result ->
                    val cfg = ctx.config
                    val builder = result ?: return@hook null
                    if (!cfg.moduleEnabled) return@hook result
                    val view = chain.thisObject as? View
                    ctx.blurEngine.applyToSemBlurBuilder(builder, view?.context, cfg, ctx.activeSkin())
                    builder
                }
            )
        }

        // One UI 9 ColoredBGHelper supplies LayerDrawable tinting to QS containers from wallpaper colors.
        val getColoredDrawable = ctx.resolver.findMethod(CLS_COLORED_BG_HELPER, "getBackgroundDrawable")
        if (getColoredDrawable != null) {
            ctx.runner.hook(
                featureId = "oneui9_colored_bg_drawable",
                target = getColoredDrawable,
                onAfter = { chain, result ->
                    val cfg = ctx.config
                    val drawable = result as? Drawable ?: return@hook result
                    if (!cfg.moduleEnabled || !cfg.styling.styleQsBars || cfg.tint.mode == TintMode.NONE) {
                        return@hook result
                    }
                    val helperObj = chain.thisObject
                    val helperCtx = runCatching {
                        helperObj?.let { ctx.resolver.findField(it.javaClass, "context")?.get(it) as? android.content.Context }
                    }.getOrNull()
                    val palette = ctx.colorProvider.resolve(helperCtx, cfg)
                    val barSpec = ctx.activeSkin().computeBarSpec(palette, cfg)
                    ctx.blurEngine.tintDrawableInPlace(drawable, barSpec.containerArgb)
                    drawable
                }
            )
        }
    }

    companion object {
        private const val CLS_SEC_QS_NEW_BLUR_VIEW = "com.android.systemui.blur.SecQSNewBlurView"
        private const val CLS_COLORED_BG_HELPER = "com.android.systemui.blur.ColoredBGHelper"
    }
}
