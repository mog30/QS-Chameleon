package com.mog30.qschameleon.hook.appearance

import android.content.Context
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.core.skin.BackdropFrameSpec
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.core.theme.ColorMath
import com.mog30.qschameleon.hook.compat.SymbolResolver
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.roundToInt

class BackdropBlurEngine(
    private val resolver: SymbolResolver,
    private val colorProvider: ThemeColorProvider
) {
    private var curveFieldsBound = false
    private var fContext: Field? = null
    private var fRadius: Field? = null
    private var fSaturation: Field? = null
    private var fCurve: Field? = null
    private var fMinX: Field? = null
    private var fMaxX: Field? = null
    private var fMinY: Field? = null
    private var fMaxY: Field? = null

    private var builderMethodsBound = false
    private var mSetBgColor: Method? = null
    private var mSetRadius: Method? = null

    @Volatile
    private var lastExpansion: Float = 1f

    @Volatile
    private var lastShadeContext: Context? = null

    // Tracks SemBlurInfo.Builder instances created for the notification shade so build() only tints shade blurs.
    private val shadeBuilders = Collections.synchronizedMap(WeakHashMap<Any, Int>())

    fun applyToQsColorCurve(
        curveObj: Any,
        fraction: Float,
        config: ModuleConfig,
        skin: QsSkin
    ): BackdropFrameSpec {
        bindCurveFieldsIfNeeded(curveObj.javaClass)
        val context = runCatching { fContext?.get(curveObj) as? Context }.getOrNull()
        if (context != null) lastShadeContext = context
        lastExpansion = fraction.coerceIn(0f, 1f)

        val palette = colorProvider.resolve(context ?: lastShadeContext, config)
        val spec = skin.computeBackdrop(lastExpansion, palette, config)

        when (spec.blurMode) {
            BlurMode.STOCK -> Unit
            BlurMode.TRANSPARENT -> fRadius?.setFloat(curveObj, 0f)
            BlurMode.PIXEL -> {
                fRadius?.setFloat(curveObj, spec.radiusPx)
                fSaturation?.setFloat(curveObj, spec.saturation)
                fCurve?.setFloat(curveObj, spec.curve)
                fMinX?.setFloat(curveObj, spec.minX)
                fMaxX?.setFloat(curveObj, spec.maxX)
                fMinY?.setFloat(curveObj, spec.minY)
                fMaxY?.setFloat(curveObj, spec.maxY)
            }
        }
        return spec
    }

    // Applies radius override and native SurfaceFlinger tint directly to Samsung's SemBlurInfo.Builder.
    fun applyToSemBlurBuilder(
        builderObj: Any,
        contextHint: Context?,
        config: ModuleConfig,
        skin: QsSkin
    ) {
        bindBuilderMethodsIfNeeded(builderObj.javaClass)
        val ctx = contextHint ?: lastShadeContext
        val palette = colorProvider.resolve(ctx, config)
        val spec = skin.computeBackdrop(lastExpansion, palette, config)

        when (spec.blurMode) {
            BlurMode.STOCK -> Unit
            BlurMode.TRANSPARENT -> runCatching { mSetRadius?.invoke(builderObj, 0) }
            BlurMode.PIXEL -> runCatching { mSetRadius?.invoke(builderObj, spec.radiusPx.roundToInt()) }
        }

        if (config.tint.mode != TintMode.NONE) {
            shadeBuilders[builderObj] = spec.tintedScrimArgb
            runCatching { mSetBgColor?.invoke(builderObj, spec.tintedScrimArgb) }
        } else {
            shadeBuilders.remove(builderObj)
        }
    }

    fun enforceTaggedBuilderTintBeforeBuild(builderObj: Any) {
        val targetColor = shadeBuilders.remove(builderObj) ?: return
        bindBuilderMethodsIfNeeded(builderObj.javaClass)
        runCatching { mSetBgColor?.invoke(builderObj, targetColor) }
    }

    //Captured-blur devices (e.g. Note 20 series ports) render shade blur into a BitmapDrawable via SemGfxImageFilter.
    fun applyCapturedBitmapTint(
        drawable: Drawable?,
        contextHint: Context?,
        config: ModuleConfig,
        skin: QsSkin
    ) {
        if (drawable !is BitmapDrawable) return
        if (config.tint.mode == TintMode.NONE) {
            drawable.colorFilter = null
            return
        }
        val palette = colorProvider.resolve(contextHint ?: lastShadeContext, config)
        // Bitmap is generated once per swipe/capture and faded via container alpha, so use full configured scrimAlpha.
        val spec = skin.computeBackdrop(1f, palette, config)
        drawable.colorFilter = PorterDuffColorFilter(spec.tintedScrimArgb, PorterDuff.Mode.SRC_OVER)
    }

    // Fallback tint path when device uses Reduced Transparency / SecPanelBackground View instead of Window Blur.
    fun applyFallbackPanelBackgroundTint(bgView: View?, config: ModuleConfig, skin: QsSkin) {
        if (bgView == null || config.tint.mode == TintMode.NONE) return
        val palette = colorProvider.resolve(bgView.context, config)
        val spec = skin.computeBackdrop(1f, palette, config)
        val opaqueRgb = spec.tintedScrimArgb or 0xFF000000.toInt()

        val drawable = bgView.background
        if (!tintDrawableInPlace(drawable, opaqueRgb)) {
            bgView.setBackgroundColor(opaqueRgb)
        }
    }

    fun tintDrawableInPlace(drawable: Drawable?, argb: Int): Boolean {
        return when (drawable) {
            is GradientDrawable -> {
                drawable.setColor(argb)
                true
            }
            is ColorDrawable -> {
                drawable.color = argb
                true
            }
            is LayerDrawable -> {
                var any = false
                for (i in 0 until drawable.numberOfLayers) {
                    if (tintDrawableInPlace(drawable.getDrawable(i), argb)) any = true
                }
                any
            }
            else -> false
        }
    }

    fun currentScrimAlphaLimit(config: ModuleConfig): Float =
        ColorMath.alpha(
            colorProvider.resolve(lastShadeContext, config).scrimColorArgb
        ) / 255f

    private fun bindCurveFieldsIfNeeded(clazz: Class<*>) {
        if (curveFieldsBound) return
        fContext = resolver.findField(clazz, "context")
        fRadius = resolver.findField(clazz, "radius")
        fSaturation = resolver.findField(clazz, "saturation")
        fCurve = resolver.findField(clazz, "curve")
        fMinX = resolver.findField(clazz, "minX")
        fMaxX = resolver.findField(clazz, "maxX")
        fMinY = resolver.findField(clazz, "minY")
        fMaxY = resolver.findField(clazz, "maxY")
        curveFieldsBound = true
    }

    private fun bindBuilderMethodsIfNeeded(builderClass: Class<*>) {
        if (builderMethodsBound) return
        mSetBgColor = runCatching {
            builderClass.getDeclaredMethod("setBackgroundColor", Int::class.javaPrimitiveType!!).apply {
                isAccessible = true
            }
        }.getOrNull()
        mSetRadius = runCatching {
            builderClass.getDeclaredMethod("setRadius", Int::class.javaPrimitiveType!!).apply {
                isAccessible = true
            }
        }.getOrNull()
        builderMethodsBound = true
    }
}
