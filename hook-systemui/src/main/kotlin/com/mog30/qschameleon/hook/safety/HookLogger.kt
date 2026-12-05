package com.mog30.qschameleon.hook.safety

import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.util.ArrayDeque

class HookLogger(
    private val xposed: XposedInterface,
    @Volatile var debugEnabled: Boolean = false
) {
    private val ringBuffer = ArrayDeque<String>(MAX_ENTRIES)

    fun d(msg: String) {
        if (!debugEnabled) return
        record("D", msg)
        xposed.log(Log.DEBUG, TAG, msg)
    }

    fun i(msg: String) {
        record("I", msg)
        xposed.log(Log.INFO, TAG, msg)
    }

    fun w(msg: String, tr: Throwable? = null) {
        record("W", if (tr != null) "$msg: ${tr.message}" else msg)
        if (tr != null) xposed.log(Log.WARN, TAG, msg, tr) else xposed.log(Log.WARN, TAG, msg)
    }

    fun e(msg: String, tr: Throwable? = null) {
        record("E", if (tr != null) "$msg: ${tr.message}" else msg)
        if (tr != null) xposed.log(Log.ERROR, TAG, msg, tr) else xposed.log(Log.ERROR, TAG, msg)
    }

    @Synchronized
    fun snapshot(): List<String> = ringBuffer.toList()

    @Synchronized
    private fun record(level: String, msg: String) {
        if (ringBuffer.size >= MAX_ENTRIES) ringBuffer.removeFirst()
        ringBuffer.addLast("[$level] $msg")
    }

    companion object {
        const val TAG = "QS-Chameleon"
        private const val MAX_ENTRIES = 60
    }
}
