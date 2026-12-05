package com.mog30.qschameleon.hook.compat

import com.mog30.qschameleon.hook.safety.HookLogger
import org.luckypray.dexkit.DexKitBridge
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

class SymbolResolver(
    private val classLoader: ClassLoader,
    private val apkPath: String?,
    private val logger: HookLogger
) {
    private val classCache = ConcurrentHashMap<String, Class<*>>()
    private val fieldCache = ConcurrentHashMap<String, Field>()
    private val methodCache = ConcurrentHashMap<String, Method>()

    fun findClass(name: String): Class<*>? {
        classCache[name]?.let { return it }
        return runCatching {
            classLoader.loadClass(name).also { classCache[name] = it }
        }.getOrNull()
    }

    fun findMethod(
        className: String,
        methodName: String,
        vararg paramTypes: Class<*>
    ): Method? {
        val key = "$className#$methodName(${paramTypes.joinToString(",") { it.name }})"
        methodCache[key]?.let { return it }
        val clazz = findClass(className) ?: return null
        return runCatching {
            clazz.getDeclaredMethod(methodName, *paramTypes).apply { isAccessible = true }
        }.getOrNull()?.also { methodCache[key] = it }
    }

    fun findMethodByNamePrefix(
        className: String,
        prefix: String,
        paramCount: Int? = null
    ): Method? {
        val key = "$className#prefix:$prefix#$paramCount"
        methodCache[key]?.let { return it }
        val clazz = findClass(className) ?: return null
        val match = clazz.declaredMethods.firstOrNull { m ->
            m.name.startsWith(prefix) && (paramCount == null || m.parameterCount == paramCount)
        }?.apply { isAccessible = true }
        if (match != null) methodCache[key] = match
        return match
    }

    fun findField(clazz: Class<*>, fieldName: String): Field? {
        val key = "${clazz.name}.$fieldName"
        fieldCache[key]?.let { return it }
        var cur: Class<*>? = clazz
        while (cur != null && cur != Any::class.java) {
            val found = runCatching {
                cur.getDeclaredField(fieldName).apply { isAccessible = true }
            }.getOrNull()
            if (found != null) {
                fieldCache[key] = found
                return found
            }
            cur = cur.superclass
        }
        return null
    }

    // Fallback for R8-obfuscated methods across monthly Samsung security patches.
    fun findMethodWithDexKit(
        cacheKey: String,
        search: (DexKitBridge) -> Method?
    ): Method? {
        methodCache[cacheKey]?.let { return it }
        val path = apkPath ?: return null
        return runCatching {
            System.loadLibrary("dexkit")
            DexKitBridge.create(path).use { bridge ->
                search(bridge)?.apply { isAccessible = true }?.also { methodCache[cacheKey] = it }
            }
        }.onFailure {
            logger.w("DexKit lookup failed for $cacheKey", it)
        }.getOrNull()
    }
}
