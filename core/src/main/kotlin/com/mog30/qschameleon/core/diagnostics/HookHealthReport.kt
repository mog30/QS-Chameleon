package com.mog30.qschameleon.core.diagnostics

enum class HookState {
    ACTIVE,
    FALLBACK,
    DISABLED_BY_ERROR,
    SKIPPED
}

data class HookFeatureStatus(
    val featureId: String,
    val state: HookState,
    val detail: String = ""
)

data class HookHealthReport(
    val activeAdapter: String,
    val oneUiVersion: String,
    val splitShadeMode: Boolean,
    val safeModeActive: Boolean,
    val activeSkin: String,
    val features: List<HookFeatureStatus>,
    val updatedAtMillis: Long
)
