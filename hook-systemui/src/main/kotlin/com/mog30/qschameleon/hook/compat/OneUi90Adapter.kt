package com.mog30.qschameleon.hook.compat

import android.view.View
import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext

class OneUi90Adapter : BaseSamsungOneUiAdapter() {
    override val id: String = "oneui_9_0"

    override fun supports(env: OneUiEnvironment): Boolean =
        env.track == OneUiTrack.ONE_UI_9_0

    override fun installVersionSpecificHooks(ctx: HookContext) {
        // In SystemUI_oneui90.apk R8 renamed SecQSTileView.updateLayout() -> updateLayout$4$1().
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
                featureId = FEAT_TILE_SKELETON,
                target = tileLayout,
                onAfter = { chain, result ->
                    (chain.thisObject as? View)?.let { applySkeletonTileRounding(it, ctx) }
                    result
                }
            )
        } else {
            ctx.runner.recordStatus(FEAT_TILE_SKELETON, HookState.SKIPPED, "SecQSTileView.updateLayout* not found")
        }

        // One UI 9 added ColoredBGHelper; register probe status now so Stage 3 can hook wallpaper tint cleanly.
        val hasColoredBg = ctx.resolver.findClass("com.android.systemui.blur.ColoredBGHelper") != null
        ctx.runner.recordStatus(
            "oneui9_colored_bg_probe",
            if (hasColoredBg) HookState.ACTIVE else HookState.SKIPPED,
            if (hasColoredBg) "ColoredBGHelper detected" else "ColoredBGHelper absent"
        )
    }
}
