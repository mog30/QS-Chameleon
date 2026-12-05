package com.mog30.qschameleon.hook.compat

import android.view.View
import android.view.ViewGroup
import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext

class OneUi85Adapter : BaseSamsungOneUiAdapter() {
    override val id: String = "oneui_8_5"

    override fun supports(env: OneUiEnvironment): Boolean =
        env.track == OneUiTrack.ONE_UI_8_5

    override fun installVersionSpecificHooks(ctx: HookContext) {
        val tileLayout = ctx.resolver.findMethod(CLS_SEC_QS_TILE_VIEW, "updateLayout")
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
            ctx.runner.recordStatus(FEAT_TILE_LAYOUT, HookState.SKIPPED, "SecQSTileView.updateLayout not found")
        }

        // One UI 8.5 uses TileChunkLayoutBar for the expandable tile container card.
        val chunkInflate = ctx.resolver.findMethod(CLS_TILE_CHUNK_BAR, "inflateViews", ViewGroup::class.java)
        if (chunkInflate != null) {
            ctx.runner.hook(
                featureId = FEAT_TILE_CHUNK_BAR,
                target = chunkInflate,
                onAfter = { chain, result ->
                    chain.thisObject?.let { ctx.styleApplicator.styleQsBarItem(it) }
                    result
                }
            )
        }

        val chunkColoredBg = ctx.resolver.findMethod(CLS_TILE_CHUNK_BAR, "updateColoredBackground")
        if (chunkColoredBg != null) {
            ctx.runner.hook(
                featureId = "${FEAT_TILE_CHUNK_BAR}_color",
                target = chunkColoredBg,
                onAfter = { chain, result ->
                    chain.thisObject?.let { ctx.styleApplicator.styleQsBarItem(it) }
                    result
                }
            )
        }
    }
}
