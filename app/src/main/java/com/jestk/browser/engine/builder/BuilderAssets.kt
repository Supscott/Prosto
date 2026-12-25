package com.jestk.browser.engine.builder

import android.content.Context

/** The builder's JavaScript under `assets/builder`. */
internal object BuilderAssets {
    private val cache = HashMap<String, String>()

    fun read(context: Context, name: String): String =
        synchronized(cache) { cache.getOrPut(name) { context.assets.open("builder/$name").bufferedReader().use { it.readText() } } }
}
