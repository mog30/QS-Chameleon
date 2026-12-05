package com.mog30.qschameleon.hook.compat

import android.os.Build

enum class OneUiTrack {
    ONE_UI_8_5,
    ONE_UI_9_0,
    UNSUPPORTED
}

data class OneUiEnvironment(
    val sdkInt: Int,
    val semPlatformInt: Int,
    val track: OneUiTrack,
    val displayVersion: String,
    @Volatile var splitShadeEnabled: Boolean = false
) {
    companion object {
        // Samsung encodes One UI version into SEM_PLATFORM_INT: 160500 = 8.5, 170000 = 9.0.
        fun detect(): OneUiEnvironment {
            val sdk = Build.VERSION.SDK_INT
            val semPlatform = readSemPlatformInt()
            val track = when {
                semPlatform >= 170000 || sdk >= 37 -> OneUiTrack.ONE_UI_9_0
                semPlatform >= 160500 -> OneUiTrack.ONE_UI_8_5
                // Custom ROM ports (e.g. ArtisanROM) sometimes report SDK 36 with slightly shifted SEM_PLATFORM_INT.
                sdk == 36 && semPlatform >= 160000 -> OneUiTrack.ONE_UI_8_5
                else -> OneUiTrack.UNSUPPORTED
            }
            val label = when {
                semPlatform > 0 -> {
                    val major = (semPlatform - 90000) / 10000
                    val minor = (semPlatform % 10000) / 100
                    "One UI $major.$minor (SDK $sdk, sem=$semPlatform)"
                }
                else -> "Unknown Samsung/AOSP (SDK $sdk)"
            }
            return OneUiEnvironment(
                sdkInt = sdk,
                semPlatformInt = semPlatform,
                track = track,
                displayVersion = label
            )
        }

        private fun readSemPlatformInt(): Int {
            return runCatching {
                Build.VERSION::class.java.getDeclaredField("SEM_PLATFORM_INT").getInt(null)
            }.getOrDefault(0)
        }
    }
}
