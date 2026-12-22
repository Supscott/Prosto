package com.jestk.browser.engine.adblock

import java.net.URI

/**
 * Port of `preprocess()` in `tools/update_filterlists.py`: resolves uBlock Origin `!#include`
 * (relative to the including list, same origin only, depth-limited) and `!#if/!#else/!#endif`
 * blocks, because adblock-rust treats those directives as comments.
 *
 * Environment: `env_chromium`, `env_mobile` and `ext_ublock` are true, every other flag is false,
 * like any environment token we do not set. A condition may combine flags with `!`, `&&`, `||` and
 * parentheses; anything else fails the list. The Python tool is stricter on purpose: it rejects unknown
 * flags and compound conditions, so that a developer looks at them at refresh time, while the app must
 * keep updating when upstream adds one and takes lists nobody has checked (APP-637).
 * [fetch] returns the text of an include target.
 * Known difference: Python's `splitlines` also splits on a few exotic separators (VT, FF, NEL, U+2028);
 * filter lists do not contain them.
 */
internal class FilterListPreprocessor(
    private val requireHttps: Boolean = true,
    private val fetch: (String) -> String,
) {
    fun preprocess(text: String, baseUrl: String, depth: Int = 0): String {
        val out = StringBuilder()
        preprocess(splitLines(text).asSequence(), baseUrl, depth) { out.append(it).append('\n') }
        return if (out.isEmpty()) "\n" else out.toString()
    }

    /**
     * Streams [lines] to [emit] (each kept line, without its newline). Memory does not grow with the
     * list, which matters for the 19 MB AdGuard list on a phone with a 128-192 MB heap (APP-590).
     */
    fun preprocess(lines: Sequence<String>, baseUrl: String, depth: Int = 0, emit: (String) -> Unit) {
        require(depth <= MAX_DEPTH) { "include nesting too deep" }
        val stack = ArrayList<BooleanArray>() // each frame: [branch_active]
        for (raw in lines) {
            val line = raw.removePrefix(BYTE_ORDER_MARK)
            val stripped = line.trim()
            val active = stack.all { it[0] }
            when {
                stripped.startsWith(IF) -> stack += booleanArrayOf(evaluate(stripped.substring(IF.length)))
                stripped == ELSE -> {
                    require(stack.isNotEmpty()) { "unbalanced !#else" }
                    stack.last()[0] = !stack.last()[0]
                }
                stripped == ENDIF -> {
                    require(stack.isNotEmpty()) { "unbalanced !#endif" }
                    stack.removeAt(stack.lastIndex)
                }
                !active -> Unit
                stripped.startsWith(INCLUDE) -> {
                    val target = resolve(baseUrl, stripped.substring(INCLUDE.length).trim())
                    emit(preprocess(fetch(target), target, depth + 1).trimEnd('\n'))
                }
                else -> emit(line)
            }
        }
        require(stack.isEmpty()) { "unbalanced !#if" }
    }

    private fun resolve(baseUrl: String, relative: String): String {
        val base = URI(baseUrl)
        val target = base.resolve(relative)
        require(!requireHttps || target.scheme == "https") { "include is not HTTPS: $target" }
        require(target.scheme == base.scheme && target.host == base.host && port(target) == port(base)) {
            "include is not same-origin: $target"
        }
        return target.toString()
    }

    private fun port(uri: URI): Int = if (uri.port >= 0) uri.port else if (uri.scheme == "https") HTTPS_PORT else HTTP_PORT

    private fun evaluate(condition: String): Boolean {
        val tokens = ArrayDeque(TOKEN.findAll(condition).map { it.value }.toList())
        val isComplete = tokens.joinToString("") == condition.filterNot { it.isWhitespace() }
        val value = if (isComplete) anyOf(tokens, 0) else null
        return requireNotNull(value.takeIf { tokens.isEmpty() }) { "unsupported preprocessor condition: ${condition.trim()}" }
    }

    // Each of these takes its part off the front of the tokens; null when the condition is malformed.
    private fun anyOf(tokens: ArrayDeque<String>, depth: Int): Boolean? {
        var value = allOf(tokens, depth) ?: return null
        while (tokens.firstOrNull() == "||") {
            tokens.removeFirst()
            value = (allOf(tokens, depth) ?: return null) || value
        }
        return value
    }

    private fun allOf(tokens: ArrayDeque<String>, depth: Int): Boolean? {
        var value = single(tokens, depth) ?: return null
        while (tokens.firstOrNull() == "&&") {
            tokens.removeFirst()
            value = (single(tokens, depth) ?: return null) && value
        }
        return value
    }

    private fun single(tokens: ArrayDeque<String>, depth: Int): Boolean? {
        var negate = false
        while (tokens.firstOrNull() == "!") {
            tokens.removeFirst()
            negate = !negate
        }
        val token = tokens.removeFirstOrNull() ?: return null
        val value = when {
            token == "(" && depth < MAX_DEPTH -> anyOf(tokens, depth + 1).takeIf { tokens.removeFirstOrNull() == ")" } ?: return null
            // An unknown flag is not in TRUE_FLAGS, so it counts as false.
            token.first() == '_' || token.first().isLetterOrDigit() -> token in TRUE_FLAGS
            else -> return null
        }
        return value != negate
    }

    private fun splitLines(text: String): List<String> {
        val lines = text.lines()
        return if (lines.isNotEmpty() && lines.last().isEmpty()) lines.dropLast(1) else lines
    }

    companion object {
        private const val MAX_DEPTH = 5
        private const val HTTPS_PORT = 443
        private const val HTTP_PORT = 80
        private const val IF = "!#if "
        private const val ELSE = "!#else"
        private const val ENDIF = "!#endif"
        private const val INCLUDE = "!#include "
        private val TRUE_FLAGS = setOf("env_chromium", "env_mobile", "ext_ublock", "true")
        private val TOKEN = Regex("""[a-z0-9_]+|&&|\|\||[!()]""")
        private const val BYTE_ORDER_MARK = "\uFEFF"
    }
}
