package com.jestk.browser.engine.adblock

/** The handle-based native calls, extracted so the lock logic can be tested without the `.so`. */
internal interface NativeApi {
    /**
     * Reads the lists in native memory: a 19 MB list does not pass through the Java heap (APP-593).
     * [trusted] says for each one whether its `trusted-*` scriptlets may run; an array of another
     * length trusts none. 0 when a file cannot be read.
     */
    fun createFromListFiles(paths: Array<String>, trusted: BooleanArray): Long
    /** Reads a blob in native memory: a 32 MB Strict engine does not pass through the Java heap (APP-592). */
    fun createFromSerializedFile(path: String): Long
    fun serializeToFile(handle: Long, path: String): Boolean
    fun useResources(handle: Long, resourcesJson: String): Boolean
    fun checkRequest(handle: Long, url: String, sourceUrl: String, type: Int): Int
    fun checkRequestRedirect(handle: Long, url: String, sourceUrl: String, type: Int): String?
    fun urlCosmeticResources(handle: Long, url: String): String
    fun hiddenClassIdSelectors(
        handle: Long,
        classes: Array<String>,
        ids: Array<String>,
        exceptions: Array<String>,
    ): Array<String>
    fun destroy(handle: Long)
}

/** JNI bindings to libadblock_jni. Symbols: `Java_com_jestk_browser_engine_adblock_AdblockNative_*`. */
internal object AdblockNative : NativeApi {
    external fun nativeVersion(): String
    external override fun createFromListFiles(paths: Array<String>, trusted: BooleanArray): Long
    external override fun createFromSerializedFile(path: String): Long
    external override fun serializeToFile(handle: Long, path: String): Boolean
    external override fun useResources(handle: Long, resourcesJson: String): Boolean
    external override fun checkRequest(handle: Long, url: String, sourceUrl: String, type: Int): Int
    external override fun checkRequestRedirect(handle: Long, url: String, sourceUrl: String, type: Int): String?
    external override fun urlCosmeticResources(handle: Long, url: String): String
    external override fun hiddenClassIdSelectors(
        handle: Long,
        classes: Array<String>,
        ids: Array<String>,
        exceptions: Array<String>,
    ): Array<String>
    external override fun destroy(handle: Long)

    private val loaded: Boolean by lazy {
        try {
            System.loadLibrary("adblock_jni")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /** Loads the native library once; returns false when it is unavailable. */
    fun load(): Boolean = loaded
}
