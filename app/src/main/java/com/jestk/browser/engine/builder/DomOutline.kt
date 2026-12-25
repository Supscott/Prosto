package com.jestk.browser.engine.builder

import org.json.JSONArray
import org.json.JSONObject

/**
 * The page structure as the model sees it, from the tree [PageScripts.COLLECT] returns: tags, ids,
 * classes, roles, `aria-label`, and the text of buttons and headings only. Emails, phones and long
 * numbers are masked in everything that came from the page.
 */
internal object DomOutline {
    /** About 8 000 tokens; markup runs near three characters a token. */
    const val MAX_CHARS = 24_000

    private val EMAIL = Regex("[\\p{L}\\p{N}._%+-]+(@|%40)[\\p{L}\\p{N}.-]+\\.\\p{L}{2,}")
    private val PHONE = Regex("\\+?\\d[\\d\\s().-]{6,}\\d")
    private val LONG_NUMBER = Regex("\\d{5,}")
    private const val MAX_LABEL = 60
    private const val MAX_CLASSES = 6

    fun mask(text: String): String =
        text.replace(EMAIL, "[email]").replace(PHONE, "[number]").replace(LONG_NUMBER, "[number]")

    /** A path with its ids masked, so the address of one person's page does not leave the phone. */
    fun maskPath(path: String): String =
        path.split('/').joinToString("/") { segment ->
            val isToken = segment.length >= 16 && segment.any { it.isDigit() } && '.' !in segment
            if (isToken) "[id]" else mask(segment)
        }

    fun render(tree: JSONObject, maxChars: Int = MAX_CHARS): String {
        val out = StringBuilder()
        append(out, tree, 0, maxChars)
        return out.toString()
    }

    private fun append(out: StringBuilder, node: JSONObject, depth: Int, maxChars: Int) {
        val line = StringBuilder("  ".repeat(depth.coerceAtMost(20))).append(node.optString("t"))
        node.optString("i").takeIf { it.isNotEmpty() }?.let { line.append('#').append(mask(it.take(MAX_LABEL))) }
        node.optJSONArray("c")?.strings()?.take(MAX_CLASSES)?.forEach { line.append('.').append(mask(it.take(MAX_LABEL))) }
        node.optString("r").takeIf { it.isNotEmpty() }?.let { line.append("[role=").append(mask(it.take(MAX_LABEL))).append(']') }
        node.optString("a").takeIf { it.isNotEmpty() }?.let { line.append("[aria-label=\"").append(label(it)).append("\"]") }
        node.optString("x").takeIf { it.isNotEmpty() }?.let { line.append(" \"").append(label(it)).append('"') }
        node.optInt("n").takeIf { it > 1 }?.let { line.append(" ×").append(it) }
        if (out.length + line.length + 1 > maxChars) return
        out.append(line).append('\n')
        val children = node.optJSONArray("k") ?: return
        for (index in 0 until children.length()) append(out, children.getJSONObject(index), depth + 1, maxChars)
    }

    private fun label(text: String) = mask(text.replace(Regex("\\s+"), " ").trim()).take(MAX_LABEL).replace('"', '\'')

    private fun JSONArray.strings() = (0 until length()).map { getString(it) }
}
