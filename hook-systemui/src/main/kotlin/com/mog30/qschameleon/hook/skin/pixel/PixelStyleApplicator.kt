package com.mog30.qschameleon.hook.skin.pixel

import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.hook.HookContext

class PixelStyleApplicator(
    private val ctx: HookContext
) {
    fun resolveTileColorForState(tileView: View, state: Int): Int? {
        val cfg = ctx.config
        if (!cfg.moduleEnabled || !cfg.styling.styleTiles) return null
        val palette = ctx.colorProvider.resolve(tileView.context, cfg)
        return ctx.activeSkin().computeTileSpec(state, palette, cfg).backgroundArgb
    }

    fun styleTileView(tileView: View, explicitState: Int? = null) {
        val cfg = ctx.config
        if (!cfg.moduleEnabled || !cfg.styling.styleTiles) return

        val clazz = tileView.javaClass
        val isNonBg = runCatching {
            ctx.resolver.findField(clazz, "mIsNonBGTile")?.getBoolean(tileView) ?: false
        }.getOrDefault(false)
        if (isNonBg) return

        val state = explicitState
            ?: runCatching { ctx.resolver.findField(clazz, "mState")?.getInt(tileView) }.getOrNull()
            ?: runCatching { ctx.resolver.findField(clazz, "mLastState")?.getInt(tileView) }.getOrNull()
            ?: QsSkin.TILE_STATE_INACTIVE

        val palette = ctx.colorProvider.resolve(tileView.context, cfg)
        val spec = ctx.activeSkin().computeTileSpec(state, palette, cfg)
        val radiusPx = spec.cornerRadiusDp * tileView.resources.displayMetrics.density

        // Style outer pill background (large/expanded tiles).
        tileView.background?.let { bg ->
            val mutated = mutateOnce(tileView, TAG_MUTATED_BG, bg)
            styleShapeDrawable(mutated, radiusPx, spec.backgroundArgb)
        }

        // Style circular/icon-frame background (compact 4-col tiles).
        val bgImage = runCatching { ctx.resolver.findField(clazz, "mBg")?.get(tileView) as? ImageView }.getOrNull()
        if (bgImage != null) {
            bgImage.imageTintList = ColorStateList.valueOf(spec.backgroundArgb)
            bgImage.drawable?.let { d ->
                val mutated = mutateOnce(bgImage, TAG_MUTATED_ICON_BG, d)
                styleShapeDrawable(mutated, radiusPx, spec.backgroundArgb)
            }
            bgImage.background?.let { d ->
                val mutated = mutateOnce(bgImage, TAG_MUTATED_BG, d)
                styleShapeDrawable(mutated, radiusPx, spec.backgroundArgb)
            }
        }

        val iconFrame = runCatching { ctx.resolver.findField(clazz, "mIconFrame")?.get(tileView) as? View }.getOrNull()
        iconFrame?.background?.let { d ->
            val mutated = mutateOnce(iconFrame, TAG_MUTATED_BG, d)
            styleShapeDrawable(mutated, radiusPx, spec.backgroundArgb)
        }

        // Keep labels and icon legible on active pastel/custom pills.
        val label = runCatching { ctx.resolver.findField(clazz, "mLabel")?.get(tileView) as? TextView }.getOrNull()
        label?.setTextColor(spec.labelColorArgb)

        val secondLine = runCatching { ctx.resolver.findField(clazz, "mSecondLine")?.get(tileView) as? TextView }.getOrNull()
        secondLine?.setTextColor(spec.subLabelColorArgb)

        val iconContainer = runCatching { ctx.resolver.findField(clazz, "mIcon")?.get(tileView) as? View }.getOrNull()
        tintFirstImageView(iconContainer, spec.iconTintArgb)
    }

    fun extractTileState(stateObj: Any?): Int? {
        if (stateObj == null) return null
        return runCatching {
            ctx.resolver.findField(stateObj.javaClass, "state")?.getInt(stateObj)
        }.getOrNull()
    }

    fun styleQsBarItem(barItemObj: Any) {
        val cfg = ctx.config
        if (!cfg.moduleEnabled || !cfg.styling.styleQsBars) return

        val clazz = barItemObj.javaClass
        val rootView = runCatching { ctx.resolver.findField(clazz, "mBarRootView")?.get(barItemObj) as? View }.getOrNull()
        val sliderContainer = runCatching { ctx.resolver.findField(clazz, "mSliderContainer")?.get(barItemObj) as? View }.getOrNull()
        val brightnessContainer = runCatching { ctx.resolver.findField(clazz, "mBrightnessBarContainer")?.get(barItemObj) as? View }.getOrNull()
        val chunkBg = runCatching { ctx.resolver.findField(clazz, "mTileLayoutBackground")?.get(barItemObj) as? View }.getOrNull()

        val sampleView = chunkBg ?: sliderContainer ?: brightnessContainer ?: rootView ?: return
        val palette = ctx.colorProvider.resolve(sampleView.context, cfg)
        val barSpec = ctx.activeSkin().computeBarSpec(palette, cfg)
        val radiusPx = barSpec.cornerRadiusDp * sampleView.resources.displayMetrics.density

        listOfNotNull(chunkBg, sliderContainer, brightnessContainer, rootView).forEach { target ->
            target.background?.let { bg ->
                val mutated = mutateOnce(target, TAG_MUTATED_BG, bg)
                styleShapeDrawable(mutated, radiusPx, barSpec.containerArgb)
            }
        }

        val seekBar = runCatching { ctx.resolver.findField(clazz, "mToggleSeekBar")?.get(barItemObj) as? SeekBar }.getOrNull()
        if (seekBar != null) {
            val progressLayer = (seekBar.progressDrawable as? LayerDrawable)?.findDrawableByLayerId(android.R.id.progress)
            progressLayer?.setTint(barSpec.sliderTrackActiveArgb)
        }
    }

    fun computeNotificationRadii(view: View, topPx: Float, bottomPx: Float): Pair<Float, Float>? {
        val cfg = ctx.config
        if (!cfg.moduleEnabled || !cfg.styling.styleNotifications) return null

        val density = view.resources.displayMetrics.density
        val palette = ctx.colorProvider.resolve(view.context, cfg)
        val spec = ctx.activeSkin().computeNotificationSpec(palette, cfg)

        val outerPx = spec.outerCornerRadiusDp * density
        val innerPx = spec.innerGroupCornerRadiusDp * density
        val groupThresholdPx = 12f * density

        fun mapRadius(raw: Float): Float = when {
            raw <= 1f -> raw
            raw < groupThresholdPx -> innerPx
            else -> outerPx
        }
        return mapRadius(topPx) to mapRadius(bottomPx)
    }

    fun styleNotificationBackground(view: View) {
        val cfg = ctx.config
        if (!cfg.moduleEnabled || !cfg.styling.styleNotifications || !cfg.styling.tintNotifications) return

        val clazz = view.javaClass
        // Preserve custom tint on colorized media/call notifications.
        val existingTint = runCatching { ctx.resolver.findField(clazz, "mTintColor")?.getInt(view) ?: 0 }.getOrDefault(0)
        if (existingTint != 0) return

        val bgDrawable = runCatching { ctx.resolver.findField(clazz, "mBackground")?.get(view) as? Drawable }.getOrNull() ?: return
        val palette = ctx.colorProvider.resolve(view.context, cfg)
        val spec = ctx.activeSkin().computeNotificationSpec(palette, cfg)

        val mutated = mutateOnce(view, TAG_MUTATED_BG, bgDrawable)
        tintNotificationDrawable(mutated, spec.surfaceArgb)
        mutated.alpha = spec.alphaInt
    }

    private fun tintFirstImageView(root: View?, argb: Int) {
        when (root) {
            is ImageView -> root.imageTintList = ColorStateList.valueOf(argb)
            is ViewGroup -> {
                for (i in 0 until root.childCount) {
                    val child = root.getChildAt(i)
                    if (child is ImageView) {
                        child.imageTintList = ColorStateList.valueOf(argb)
                        return
                    }
                }
            }
        }
    }

    private fun styleShapeDrawable(drawable: Drawable?, radiusPx: Float, argb: Int) {
        when (drawable) {
            is GradientDrawable -> {
                drawable.cornerRadius = radiusPx
                drawable.setColor(argb)
            }
            is RippleDrawable -> {
                for (i in 0 until drawable.numberOfLayers) {
                    val id = drawable.getId(i)
                    val layer = drawable.getDrawable(i)
                    if (id == android.R.id.mask) {
                        (layer as? GradientDrawable)?.cornerRadius = radiusPx
                    } else {
                        styleShapeDrawable(layer, radiusPx, argb)
                    }
                }
            }
            is LayerDrawable -> {
                for (i in 0 until drawable.numberOfLayers) {
                    styleShapeDrawable(drawable.getDrawable(i), radiusPx, argb)
                }
            }
            is ColorDrawable -> drawable.color = argb
        }
    }

    private fun tintNotificationDrawable(drawable: Drawable?, argb: Int) {
        when (drawable) {
            is GradientDrawable -> drawable.setColor(argb)
            is LayerDrawable -> {
                // Only tint the base surface layer (index 0) so Samsung's SeslRecoilDrawable ripple mask stays intact.
                if (drawable.numberOfLayers > 0) {
                    val base = drawable.getDrawable(0)
                    if (base is GradientDrawable) {
                        base.setColor(argb)
                    } else {
                        base?.setTint(argb)
                    }
                }
            }
            is ColorDrawable -> drawable.color = argb
        }
    }

    private fun mutateOnce(owner: View, tagKey: Int, drawable: Drawable): Drawable {
        if (owner.getTag(tagKey) == true) return drawable
        val m = drawable.mutate()
        owner.setTag(tagKey, true)
        return m
    }

    companion object {
        // Arbitrary valid Android resource-style IDs (0x7E......) for View.setTag keys inside SystemUI.
        private const val TAG_MUTATED_BG = 0x7E430101
        private const val TAG_MUTATED_ICON_BG = 0x7E430102
    }
}
