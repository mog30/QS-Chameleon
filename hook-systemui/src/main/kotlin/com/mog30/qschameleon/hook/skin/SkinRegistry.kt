package com.mog30.qschameleon.hook.skin

import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.skin.QsSkin
import com.mog30.qschameleon.hook.skin.pixel.PixelSkin

class SkinRegistry {
    private val pixelSkin = PixelSkin()

    fun get(id: SkinId): QsSkin = when (id) {
        SkinId.PIXEL -> pixelSkin
        // Stage 4 replaces this with ColorOsGlassSkin.
        SkinId.COLOR_OS_GLASS -> pixelSkin
    }
}
