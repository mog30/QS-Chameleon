package com.mog30.qschameleon.hook.safety

import java.io.File

// Tracks rapid SystemUI restarts so a broken hook cannot trap the device in a SystemUI crash loop.
class CrashLoopWatchdog(
    private val stateFile: File,
    private val logger: HookLogger
) {
    @Volatile
    var isSafeMode: Boolean = false
        private set

    fun evaluateBoot(resetToken: Long): Boolean {
        val now = System.currentTimeMillis()
        try {
            val saved = readState()
            if (saved.resetToken != resetToken) {
                writeState(BootState(resetToken = resetToken, timestamps = listOf(now)))
                isSafeMode = false
                return false
            }

            val recent = saved.timestamps.filter { now - it in 0..WINDOW_MS } + now
            writeState(BootState(resetToken = resetToken, timestamps = recent.takeLast(MAX_BOOTS_IN_WINDOW + 1)))

            if (recent.size >= MAX_BOOTS_IN_WINDOW) {
                isSafeMode = true
                logger.e("CrashLoopWatchdog triggered SAFE MODE (${recent.size} boots in ${WINDOW_MS / 1000}s)")
                return true
            }
        } catch (t: Throwable) {
            logger.w("Watchdog state IO failed, proceeding cautiously", t)
        }
        isSafeMode = false
        return false
    }

    private fun readState(): BootState {
        if (!stateFile.exists()) return BootState(0L, emptyList())
        val lines = stateFile.readLines()
        val token = lines.firstOrNull()?.toLongOrNull() ?: 0L
        val stamps = lines.drop(1).mapNotNull { it.toLongOrNull() }
        return BootState(token, stamps)
    }

    private fun writeState(state: BootState) {
        stateFile.parentFile?.mkdirs()
        val body = buildString {
            appendLine(state.resetToken)
            state.timestamps.forEach { appendLine(it) }
        }
        stateFile.writeText(body)
    }

    private data class BootState(
        val resetToken: Long,
        val timestamps: List<Long>
    )

    companion object {
        private const val WINDOW_MS = 30_000L
        private const val MAX_BOOTS_IN_WINDOW = 3
    }
}
