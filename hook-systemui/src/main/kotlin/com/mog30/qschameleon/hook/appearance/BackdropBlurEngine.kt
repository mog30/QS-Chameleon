package com.mog30.qschameleon.hook.appearance

import android.content.Context
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.skin.BackdropFrameSpec
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.hook.compat.SymbolResolver
import java.lang.reflect.Field

// Writes computed BackdropFrameSpec into Samsung's QSColorCurve instance in-place to avoid per-frame allocations.
class BackdropBlurEngine(
    private val resolver: SymbolResolver,
    private val colorProvider: ThemeColorProvider
) {
    private var fieldsBound = false
    private var fContext: Field? = null
    private var fRadius: Field? = null
    private var fSaturation: Field? = null
    private var fCurve: Field? = null
    private var fMinX: Field? = null
    private var fMaxX: Field? = null
    private var fMinY: Field? = null
    private var fMaxY: Field? = null

    fun applyToQsColorCurve(
        curveObj: Any,
        fraction: Float,
        config: ModuleConfig,
        skin: QsSkin
    ): BackdropFrameSpec {
        bindFieldsIfNeeded(curveObj.javaClass)
        val context = runCatching { fContext?.get(curveObj) as? Context }.getOrNull()
        val palette = colorProvider.resolve(context, config.tint)
        val spec = skin.computeBackdrop(fraction, palette, config)

        if (!spec.blurEnabled) {
            fRadius?.setFloat(curveObj, 0f)
            return spec
        }

        fRadius?.setFloat(curveObj, spec.radiusPx)
        fSaturation?.setFloat(curveObj, spec.saturation)
        fCurve?.setFloat(curveObj, spec.curve)
        fMinX?.setFloat(curveObj, spec.minX)
        fMaxX?.setFloat(curveObj, spec.maxX)
        fMinY?.setFloat(curveObj, spec.minY)
        fMaxY?.setFloat(curveObj, spec.maxY)
        return spec
    }

    fun resolveScrimColor(context: Context?, config: ModuleConfig, skin: QsSkin, expansion: Float): Int {
        val palette = colorProvider.resolve(context, config.tint)
        return skin.computeBackdrop(expansion, palette, config).scrimColorArgb
    }

    private fun bindFieldsIfNeeded(clazz: Class<*>) {
        if (fieldsBound) return
        fContext = resolver.findField(clazz, "context")
        fRadius = resolver.findField(clazz, "radius")
        fSaturation = resolver.findField(clazz, "saturation")
        fCurve = resolver.findField(clazz, "curve")
        fMinX = resolver.findField(clazz, "minX")
        fMaxX = resolver.findField(clazz, "maxX")
        fMinY = resolver.findField(clazz, "minY")
        fMaxY = resolver.findField(clazz, "maxY")
        fieldsBound = true
    }
}
