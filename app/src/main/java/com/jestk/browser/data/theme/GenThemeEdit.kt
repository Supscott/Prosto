package com.jestk.browser.data.theme

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Changes the JSON of a generated theme: by an answer of the generator, or one colour or font by hand. */
object GenThemeEdit {
    /** Fields whose own keys are changed one by one; the others are replaced whole. */
    private val GROUPS = setOf("palette", "type", "layout", "outlines", "parts", "icons", "art")
    private val COMMENTS = setOf("summary", "wishes")
    private val HEX = Regex("^#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$")

    /** [theme] with [change] over it, where null deletes. Null when either is not an object. */
    fun merge(theme: String, change: String): String? =
        try {
            val result = JSONObject(theme)
            val changes = JSONObject(change)
            changes.keys().forEach { key ->
                val value = changes.get(key)
                val old = result.optJSONObject(key)
                when {
                    key in COMMENTS -> Unit
                    key in GROUPS && old != null && value is JSONObject -> value.keys().forEach { old.replace(it, value.get(it)) }
                    // A slip of the model may not take the palette or the parts away.
                    key in GROUPS && old != null -> Unit
                    else -> result.replace(key, value)
                }
            }
            result.toString()
        } catch (_: JSONException) {
            null
        }

    private fun JSONObject.replace(key: String, value: Any) {
        if (value == JSONObject.NULL) remove(key) else put(key, value)
    }

    /**
     * [theme] with the palette colour [name] set to [hex] ("#rrggbb"). The same colour written out in a part, the
     * layout or a drawing changes with it; in drawings greys stay, as the white of an eye is not the theme's white.
     */
    fun withColor(theme: String, name: String, hex: String): String {
        val result = JSONObject(theme)
        val palette = result.getJSONObject("palette")
        val old = palette.optString(name)
        palette.put(name, hex + if (old.length == 9) old.drop(7) else "")
        if (HEX.matches(old)) {
            val from = old.take(7)
            listOf("parts", "layout").forEach { key -> result.opt(key)?.let { recolor(it, from, hex) } }
            if (!isGrey(from)) listOf("art", "icons").forEach { key -> result.opt(key)?.let { recolor(it, from, hex) } }
        }
        return result.toString()
    }

    private fun recolor(node: Any, from: String, to: String) {
        fun changed(value: Any?): Any? = when {
            value is String && HEX.matches(value) && value.startsWith(from, ignoreCase = true) -> to + value.drop(7)
            value is JSONObject || value is JSONArray -> value.also { recolor(it, from, to) }
            else -> value
        }
        when (node) {
            is JSONObject -> node.keys().asSequence().toList().forEach { node.put(it, changed(node.get(it))) }
            is JSONArray -> (0 until node.length()).forEach { node.put(it, changed(node.get(it))) }
        }
    }

    private fun isGrey(hex: String): Boolean {
        val parts = hex.drop(1).chunked(2).map { it.toInt(16) }
        return parts.max() - parts.min() < 12
    }

    /** [theme] with the [font] for its headings ("title") or for the rest ("body"). */
    fun withFont(theme: String, role: String, font: String): String {
        val result = JSONObject(theme)
        val type = result.optJSONObject("type") ?: JSONObject().also { result.put("type", it) }
        val style = type.optJSONObject(role) ?: JSONObject().also { type.put(role, it) }
        style.put("font", font)
        return result.toString()
    }
}
