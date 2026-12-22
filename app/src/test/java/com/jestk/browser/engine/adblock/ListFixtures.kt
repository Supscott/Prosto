package com.jestk.browser.engine.adblock

import android.content.Context
import java.io.File
import java.security.MessageDigest

internal val ListFile.text: String get() = file.readText()

/** The texts of the Standard lists in the APK by id. */
internal fun bundledLists(context: Context, engine: String): Map<String, String> =
    FilterAssets(context.assets, "standard").ids(engine).associateWith { id ->
        context.assets.open("filters/standard/$engine/$id.txt").use { it.readBytes().decodeToString() }
    }

/** A downloaded list with [text], stored in the cache folder of the app. */
internal fun extraList(context: Context, id: String, text: String): ExtraList {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).toHex().take(16)
    val file = File(context.cacheDir, "lists/$digest-$id.txt")
    file.parentFile!!.mkdirs()
    file.writeText(text)
    return ExtraList(id, digest, file)
}
