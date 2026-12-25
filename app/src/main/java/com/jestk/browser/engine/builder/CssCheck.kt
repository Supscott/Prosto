package com.jestk.browser.engine.builder

/**
 * The text checks of generated CSS: it must be well formed and must load nothing. Comments are
 * dropped and escapes resolved first, so `u\72l(` is read as `url(`.
 */
internal object CssCheck {
    const val MAX_BYTES = 20 * 1024

    private val LOADERS = listOf("image-set(", "cross-fade(", "image(", "src(", "element(")
    private val ESCAPE = Regex("\\\\([0-9a-fA-F]{1,6}\\s?|[^\\n])")

    /** What is wrong with [css], or null. [topLevelRules] is then the number of rules it holds. */
    fun problem(css: String): String? {
        if (css.isBlank()) return "css is empty"
        if (css.toByteArray().size > MAX_BYTES) return "css is longer than 20 KB"
        val structure = structureOf(css) ?: return "css has an unclosed comment, string or bracket"
        val plain = unescape(structure.code).lowercase()
        if ("@import" in plain) return "@import is not allowed"
        if ("</" in unescape(css)) return "markup is not allowed in css"
        LOADERS.firstOrNull { it in plain }?.let { return "$it) is not allowed" }
        var from = plain.indexOf("url(")
        while (from >= 0) {
            val target = plain.substring(from + 4).trimStart().trimStart('"', '\'')
            if (!target.startsWith("data:")) return "url() may only hold data: addresses"
            from = plain.indexOf("url(", from + 4)
        }
        return null
    }

    fun topLevelRules(css: String): Int = structureOf(css)?.rules ?: 0

    private class Structure(val code: String, val rules: Int)

    /** [css] without comments, with its count of top-level rules; null when something is left open. */
    private fun structureOf(css: String): Structure? {
        val code = StringBuilder()
        val open = ArrayDeque<Char>()
        var quote: Char? = null
        var rules = 0
        var index = 0
        while (index < css.length) {
            val char = css[index]
            if (char == '\\') {
                code.append(css, index, minOf(index + 2, css.length))
                index += 2
                continue
            }
            if (quote != null) {
                if (char == '\n') return null
                if (char == quote) quote = null
                code.append(char)
                index++
                continue
            }
            if (css.startsWith("/*", index)) {
                val end = css.indexOf("*/", index + 2)
                if (end < 0) return null
                index = end + 2
                continue
            }
            when (char) {
                '"', '\'' -> quote = char
                '{' -> open.addLast('}')
                '(' -> open.addLast(')')
                '[' -> open.addLast(']')
                '}', ')', ']' -> {
                    if (open.removeLastOrNull() != char) return null
                    if (char == '}' && open.isEmpty()) rules++
                }
            }
            code.append(char)
            index++
        }
        return if (quote == null && open.isEmpty()) Structure(code.toString(), rules) else null
    }

    private fun unescape(text: String): String =
        ESCAPE.replace(text) { match ->
            val value = match.groupValues[1]
            val hex = value.trim().toIntOrNull(16)
            if (hex != null && Character.isValidCodePoint(hex)) String(Character.toChars(hex)) else value
        }
}
