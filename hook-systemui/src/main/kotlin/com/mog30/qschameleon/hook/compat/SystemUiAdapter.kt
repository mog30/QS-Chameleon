package com.mog30.qschameleon.hook.compat

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.diagnostics.HookState
import com.mog30.qschameleon.hook.HookContext
import kotlin.math.min

interface SystemUiAdapter {
    val id: String
    fun supports(env: OneUiEnvironment): Boolean
    fun installHooks(ctx: HookContext)
}

abstract class BaseSamsungOneUiAdapter : SystemUiAdapter {

    override fun installHooks(ctx: HookContext) {
        installBackdropBlurCurveHook(ctx)
        installWindowBlurBuilderTintHook(ctx)
        installCapturedBlurTintHooks(ctx)
        installFallbackPanelBackgroundHooks(ctx)
        installSplitModeTracker(ctx)
        installTileBaseHooks(ctx)
        installQsBarHooks(ctx)
        installNotificationHooks(ctx)
        installVersionSpecificHooks(ctx)
    }

    protected abstract fun installVersionSpecificHooks(ctx: HookContext)

    private fun installBackdropBlurCurveHook(ctx: HookContext) {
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

    // Primary tint & radius hook on Samsung's live SurfaceFlinger SemBlurInfo.Builder pipeline.
    private fun installWindowBlurBuilderTintHook(ctx: HookContext) {
        val getBuilder = ctx.resolver.findMethod(
            CLS_WINDOW_BLUR_INTERACTOR,
            "getSemBlurInfoBuilder",
            Int::class.javaPrimitiveType!!
        )
        if (getBuilder == null) {
            ctx.runner.recordStatus(FEAT_WINDOW_BLUR_TINT, HookState.SKIPPED, "getSemBlurInfoBuilder not found")
            return
        }

        ctx.runner.hook(
            featureId = FEAT_WINDOW_BLUR_TINT,
            target = getBuilder,
            onAfter = { chain, result ->
                val cfg = ctx.config
                val builder = result ?: return@hook null
                if (!cfg.moduleEnabled) return@hook result

                val interactor = chain.thisObject
                val contextHint = interactor?.let { obj ->
                    val repo = runCatching {
                        ctx.resolver.findField(obj.javaClass, "secPanelWindowBlurRepository")?.get(obj)
                    }.getOrNull()
                    runCatching {
                        repo?.let { ctx.resolver.findField(it.javaClass, "context")?.get(it) as? Context }
                    }.getOrNull()
                }

                ctx.blurEngine.applyToSemBlurBuilder(builder, contextHint, cfg, ctx.activeSkin())
                builder
            }
        )

        // Guard against Theme Park / custom color coroutine overwriting setBackgroundColor right before build().
        val builderBuild = ctx.resolver.findMethod(CLS_SEM_BLUR_BUILDER, "build")
        if (builderBuild != null) {
            ctx.runner.hook(
                featureId = FEAT_BLUR_BUILDER_FINALIZE,
                target = builderBuild,
                onBefore = { chain ->
                    if (!ctx.config.moduleEnabled) return@hook
                    val builder = chain.thisObject ?: return@hook
                    ctx.blurEngine.enforceTaggedBuilderTintBeforeBuild(builder)
                }
            )
        }
    }

    // Supports Captured Blur pipeline used on Exynos/Snapdragon ports (e.g. Note 20 Ultra ArtisanROM).
    private fun installCapturedBlurTintHooks(ctx: HookContext) {
        val capturedBuilder = ctx.resolver.findMethodByNamePrefix(
            CLS_CAPTURED_BLUR_INFO_INTERACTOR,
            "getSemBlurInfoBuilder",
            paramCount = 1
        )
        if (capturedBuilder != null) {
            ctx.runner.hook(
                featureId = FEAT_CAPTURED_BLUR_BUILDER,
                target = capturedBuilder,
                onAfter = { chain, result ->
                    val cfg = ctx.config
                    val builder = result ?: return@hook null
                    if (!cfg.moduleEnabled) return@hook result
                    val blurTypeName = (chain.getArg(0) as? Enum<*>)?.name.orEmpty()
                    if (blurTypeName.contains("BOUNCER", ignoreCase = true)) return@hook result
                    ctx.blurEngine.applyToSemBlurBuilder(builder, null, cfg, ctx.activeSkin())
                    builder
                }
            )
        }

        val capturedBitmap = ctx.resolver.findMethodByNamePrefix(
            CLS_CAPTURED_BLUR_BITMAP_GEN,
            "getBlurredBitmapWithEffect",
            paramCount = 1
        )
        if (capturedBitmap != null) {
            ctx.runner.hook(
                featureId = FEAT_CAPTURED_BLUR_BITMAP,
                target = capturedBitmap,
                onAfter = { chain, result ->
                    val cfg = ctx.config
                    val drawable = result as? android.graphics.drawable.Drawable ?: return@hook result
                    if (!cfg.moduleEnabled) return@hook result
                    val blurTypeName = (chain.getArg(0) as? Enum<*>)?.name.orEmpty()
                    if (blurTypeName.contains("BOUNCER", ignoreCase = true)) return@hook result

                    val genObj = chain.thisObject
                    val genCtx = runCatching {
                        genObj?.let { ctx.resolver.findField(it.javaClass, "context")?.get(it) as? Context }
                    }.getOrNull()
                    ctx.blurEngine.applyCapturedBitmapTint(drawable, genCtx, cfg, ctx.activeSkin())
                    drawable
                }
            )
        }
    }

    // Secondary tint path for Reduced Transparency / Captured Blur fallback views.
    private fun installFallbackPanelBackgroundHooks(ctx: HookContext) {
        val updateBg = ctx.resolver.findMethod(CLS_PANEL_BG_BINDER, "updateBackgroundColor")
        if (updateBg != null) {
            ctx.runner.hook(
                featureId = FEAT_FALLBACK_BG_TINT,
                target = updateBg,
                onAfter = { chain, result ->
                    val cfg = ctx.config
                    if (!cfg.moduleEnabled || cfg.tint.mode == TintMode.NONE) return@hook result
                    val binder = chain.thisObject ?: return@hook result
                    val bgView = runCatching {
                        ctx.resolver.findField(binder.javaClass, "view")?.get(binder) as? View
                    }.getOrNull()
                    ctx.blurEngine.applyFallbackPanelBackgroundTint(bgView, cfg, ctx.activeSkin())
                    result
                }
            )
        }

        val setAlpha = ctx.resolver.findMethod(CLS_SEC_PANEL_BG, "setAlpha", Float::class.javaPrimitiveType!!)
        if (setAlpha != null) {
            ctx.runner.hook(
                featureId = FEAT_FALLBACK_BG_ALPHA,
                target = setAlpha,
                onBefore = { chain ->
                    val cfg = ctx.config
                    if (!cfg.moduleEnabled || cfg.tint.mode == TintMode.NONE) return@hook
                    val rawAlpha = (chain.getArg(0) as? Float) ?: return@hook
                    val cap = ctx.blurEngine.currentScrimAlphaLimit(cfg)
                    if (rawAlpha > cap) {
                        val bgView = chain.thisObject as? View
                        ctx.blurEngine.applyFallbackPanelBackgroundTint(bgView, cfg, ctx.activeSkin())
                    }
                }
            )
        }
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

    private fun installTileBaseHooks(ctx: HookContext) {
        val getCircleColor = ctx.resolver.findMethod(
            CLS_SEC_QS_TILE_BASE_VIEW,
            "getCircleColor",
            Int::class.javaPrimitiveType!!
        )
        if (getCircleColor != null) {
            ctx.runner.hook(
                featureId = FEAT_TILE_COLOR,
                target = getCircleColor,
                onAfter = { chain, result ->
                    val view = chain.thisObject as? View ?: return@hook result
                    val state = (chain.getArg(0) as? Int) ?: return@hook result
                    ctx.styleApplicator.resolveTileColorForState(view, state) ?: result
                }
            )
        }

        val qsStateClass = ctx.resolver.findClass(CLS_QS_TILE_STATE)
        if (qsStateClass != null) {
            val baseHandleState = ctx.resolver.findMethod(
                CLS_SEC_QS_TILE_BASE_VIEW,
                "handleStateChanged",
                qsStateClass
            )
            if (baseHandleState != null) {
                ctx.runner.hook(
                    featureId = FEAT_TILE_BASE_STATE,
                    target = baseHandleState,
                    onAfter = { chain, result ->
                        val view = chain.thisObject as? View ?: return@hook result
                        val stateInt = ctx.styleApplicator.extractTileState(chain.getArg(0))
                        ctx.styleApplicator.styleTileView(view, stateInt)
                        result
                    }
                )
            }

            val tileHandleState = ctx.resolver.findMethod(
                CLS_SEC_QS_TILE_VIEW,
                "handleStateChanged",
                qsStateClass
            )
            if (tileHandleState != null) {
                ctx.runner.hook(
                    featureId = FEAT_TILE_LABEL_STATE,
                    target = tileHandleState,
                    onAfter = { chain, result ->
                        val view = chain.thisObject as? View ?: return@hook result
                        val stateInt = ctx.styleApplicator.extractTileState(chain.getArg(0))
                        ctx.styleApplicator.styleTileView(view, stateInt)
                        result
                    }
                )
            }
        }
    }

    private fun installQsBarHooks(ctx: HookContext) {
        val brightnessInflate = ctx.resolver.findMethod(CLS_BRIGHTNESS_BAR, "inflateViews", ViewGroup::class.java)
        if (brightnessInflate != null) {
            ctx.runner.hook(
                featureId = FEAT_BRIGHTNESS_BAR,
                target = brightnessInflate,
                onAfter = { chain, result ->
                    chain.thisObject?.let { ctx.styleApplicator.styleQsBarItem(it) }
                    result
                }
            )
        }

        val brightnessUiMode = ctx.resolver.findMethod(CLS_BRIGHTNESS_BAR, "onUiModeChanged")
        if (brightnessUiMode != null) {
            ctx.runner.hook(
                featureId = "${FEAT_BRIGHTNESS_BAR}_uimode",
                target = brightnessUiMode,
                onAfter = { chain, result ->
                    chain.thisObject?.let { ctx.styleApplicator.styleQsBarItem(it) }
                    result
                }
            )
        }
    }

    private fun installNotificationHooks(ctx: HookContext) {
        val setRadius = ctx.resolver.findMethod(
            CLS_NOTIF_BG_VIEW,
            "setRadius",
            Float::class.javaPrimitiveType!!,
            Float::class.javaPrimitiveType!!
        )
        if (setRadius == null) {
            ctx.runner.recordStatus(FEAT_NOTIF_CORNERS, HookState.SKIPPED, "NotificationBackgroundView.setRadius not found")
            return
        }

        // Intercepting via SafeHookRunner doesn't rewrite primitive args directly unless we mutate mCornerRadii after.
        // Updating mCornerRadii right after setRadius(top, bottom) is 100% allocation-free and works on both 8.5 & 9.0.
        ctx.runner.hook(
            featureId = FEAT_NOTIF_CORNERS,
            target = setRadius,
            onAfter = { chain, result ->
                val view = chain.thisObject as? View ?: return@hook result
                val topRaw = (chain.getArg(0) as? Float) ?: return@hook result
                val bottomRaw = (chain.getArg(1) as? Float) ?: return@hook result
                val mapped = ctx.styleApplicator.computeNotificationRadii(view, topRaw, bottomRaw) ?: return@hook result

                val radii = runCatching {
                    ctx.resolver.findField(view.javaClass, "mCornerRadii")?.get(view) as? FloatArray
                }.getOrNull()
                if (radii != null && radii.size >= 8) {
                    val (t, b) = mapped
                    radii[0] = t; radii[1] = t; radii[2] = t; radii[3] = t
                    radii[4] = b; radii[5] = b; radii[6] = b; radii[7] = b
                    ctx.resolver.findMethod(CLS_NOTIF_BG_VIEW, "updateBackgroundRadii")?.invoke(view)
                }
                ctx.styleApplicator.styleNotificationBackground(view)
                result
            }
        )

        val setCustomBg = ctx.resolver.findMethodByNamePrefix(CLS_NOTIF_BG_VIEW, "setCustomBackground", paramCount = 1)
        if (setCustomBg != null) {
            ctx.runner.hook(
                featureId = FEAT_NOTIF_SURFACE,
                target = setCustomBg,
                onAfter = { chain, result ->
                    (chain.thisObject as? View)?.let { ctx.styleApplicator.styleNotificationBackground(it) }
                    result
                }
            )
        }
    }

    companion object {
        const val CLS_QS_COLOR_CURVE = "com.android.systemui.blur.QSColorCurve"
        const val CLS_WINDOW_BLUR_INTERACTOR = "com.android.systemui.blur.domain.interactor.SecPanelWindowBlurInteractor"
        const val CLS_CAPTURED_BLUR_INFO_INTERACTOR = "com.android.systemui.blur.domain.interactor.SecCapturedBlurInfoInteractor"
        const val CLS_CAPTURED_BLUR_BITMAP_GEN = "com.android.systemui.blur.domain.interactor.SecCapturedBlurBitmapGenerator"
        const val CLS_SEM_BLUR_BUILDER = "android.view.SemBlurInfo\$Builder"
        const val CLS_PANEL_BG_BINDER = "com.android.systemui.blur.ui.viewbinder.SecPanelBackgroundBinder"
        const val CLS_SEC_PANEL_BG = "com.android.systemui.statusbar.phone.SecPanelBackground"
        const val CLS_SPLIT_HELPER = "com.android.systemui.shade.SecPanelSplitHelper"
        const val CLS_SEC_QS_TILE_BASE_VIEW = "com.android.systemui.qs.tileimpl.SecQSTileBaseView"
        const val CLS_SEC_QS_TILE_VIEW = "com.android.systemui.qs.tileimpl.SecQSTileView"
        const val CLS_QS_TILE_STATE = "com.android.systemui.plugins.qs.QSTile\$State"
        const val CLS_BRIGHTNESS_BAR = "com.android.systemui.qs.bar.BrightnessBar"
        const val CLS_TILE_CHUNK_BAR = "com.android.systemui.qs.bar.TileChunkLayoutBar"
        const val CLS_NOTIF_BG_VIEW = "com.android.systemui.statusbar.notification.row.NotificationBackgroundView"

        const val FEAT_BACKDROP_BLUR = "backdrop_blur"
        const val FEAT_WINDOW_BLUR_TINT = "window_blur_tint"
        const val FEAT_BLUR_BUILDER_FINALIZE = "blur_builder_finalize"
        const val FEAT_CAPTURED_BLUR_BUILDER = "captured_blur_builder"
        const val FEAT_CAPTURED_BLUR_BITMAP = "captured_blur_bitmap"
        const val FEAT_FALLBACK_BG_TINT = "fallback_bg_tint"
        const val FEAT_FALLBACK_BG_ALPHA = "fallback_bg_alpha"
        const val FEAT_SPLIT_TRACKER = "split_shade_tracker"
        const val FEAT_TILE_COLOR = "tile_circle_color"
        const val FEAT_TILE_BASE_STATE = "tile_base_state"
        const val FEAT_TILE_LABEL_STATE = "tile_label_state"
        const val FEAT_TILE_LAYOUT = "tile_layout"
        const val FEAT_BRIGHTNESS_BAR = "qs_brightness_bar"
        const val FEAT_TILE_CHUNK_BAR = "qs_tile_chunk_bar"
        const val FEAT_NOTIF_CORNERS = "notif_corners"
        const val FEAT_NOTIF_SURFACE = "notif_surface"
    }
}
