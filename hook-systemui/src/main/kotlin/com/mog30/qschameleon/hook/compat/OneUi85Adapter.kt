package com.mog30.qschameleon.hook.compat

import android.view.View
import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext

class OneUi85Adapter : BaseSamsungOneUiAdapter() {
    override val id: String = "oneui_8_5"

    override fun supports(env: OneUiEnvironment): Boolean =
        env.track == OneUiTrack.ONE_UI_8_5

    override fun installVersionSpecificHooks(ctx: HookContext) {
        // Verified in SystemUI_oneui85.apk: SecQSTileView.updateLayout() is unobfuscated on 8.5.
        val tileLayout = ctx.resolver.findMethod(CLS_SEC_QS_TILE_VIEW, "updateLayout")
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
            ctx.runner.recordStatus(FEAT_TILE_SKELETON, HookState.SKIPPED, "SecQSTileView.updateLayout not found")
        }
    }
}
