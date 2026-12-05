package com.mog30.qschameleon.hook.safety

import com.mog30.qschameleon.core.diagnostics.HookFeatureStatus
import com.mog30.qschameleon.core.diagnostics.HookState
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Executable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class SafeHookRunner(
    private val xposed: XposedInterface,
    private val logger: HookLogger
) {
    private val statuses = ConcurrentHashMap<String, HookFeatureStatus>()
    private val handles = ConcurrentHashMap<String, MutableList<XposedInterface.HookHandle>>()
    private val consecutiveErrors = ConcurrentHashMap<String, AtomicInteger>()

    fun recordStatus(featureId: String, state: HookState, detail: String = "") {
        statuses[featureId] = HookFeatureStatus(featureId, state, detail)
    }

    fun hook(
        featureId: String,
        target: Executable,
        priority: Int = XposedInterface.PRIORITY_DEFAULT,
        onBefore: ((XposedInterface.Chain) -> Unit)? = null,
        onAfter: ((XposedInterface.Chain, Any?) -> Any?)? = null
    ): Boolean {
        return try {
            val counter = consecutiveErrors.computeIfAbsent(featureId) { AtomicInteger(0) }
            lateinit var handle: XposedInterface.HookHandle
            handle = xposed.hook(target)
                .setPriority(priority)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    if (counter.get() >= MAX_CONSECUTIVE_ERRORS) {
                        return@intercept chain.proceed()
                    }
                    try {
                        onBefore?.invoke(chain)
                    } catch (t: Throwable) {
                        tripIfNeeded(featureId, counter, handle, "before", t)
                    }

                    val result = chain.proceed()

                    if (onAfter == null || counter.get() >= MAX_CONSECUTIVE_ERRORS) {
                        return@intercept result
                    }
                    try {
                        val modified = onAfter.invoke(chain, result)
                        counter.set(0)
                        modified
                    } catch (t: Throwable) {
                        tripIfNeeded(featureId, counter, handle, "after", t)
                        result
                    }
                }
            handles.computeIfAbsent(featureId) { mutableListOf() }.add(handle)
            recordStatus(featureId, HookState.ACTIVE, "${target.declaringClass.simpleName}.${target.name}")
            true
        } catch (t: Throwable) {
            logger.e("Failed to install hook [$featureId] on ${target.declaringClass.name}.${target.name}", t)
            recordStatus(featureId, HookState.DISABLED_BY_ERROR, t.message ?: "hook error")
            false
        }
    }

    private fun tripIfNeeded(
        featureId: String,
        counter: AtomicInteger,
        handle: XposedInterface.HookHandle,
        phase: String,
        t: Throwable
    ) {
        val count = counter.incrementAndGet()
        logger.e("Hook [$featureId] $phase error ($count/$MAX_CONSECUTIVE_ERRORS)", t)
        if (count >= MAX_CONSECUTIVE_ERRORS) {
            runCatching { handle.unhook() }
            recordStatus(featureId, HookState.DISABLED_BY_ERROR, "auto-disabled after $count errors: ${t.message}")
        }
    }

    fun snapshotStatuses(): List<HookFeatureStatus> =
        statuses.values.sortedBy { it.featureId }

    companion object {
        private const val MAX_CONSECUTIVE_ERRORS = 5
    }
}
