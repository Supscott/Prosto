package com.jestk.browser.domain.model

enum class UserScriptRunAt { DOCUMENT_START, DOCUMENT_END, DOCUMENT_IDLE }

/**
 * The `// ==UserScript==` block of a script, as Tampermonkey and Greasemonkey write it. Only the
 * keys that decide where and when a script runs are read; there are no `GM_` functions.
 */
data class UserScriptHeader(
    val name: String = "",
    val matches: List<String> = emptyList(),
    val includes: List<String> = emptyList(),
    val excludes: List<String> = emptyList(),
    val excludeMatches: List<String> = emptyList(),
    val runAt: UserScriptRunAt = UserScriptRunAt.DOCUMENT_IDLE,
    val noFrames: Boolean = false,
    /** It asks for `@grant` or `@require`, which Prosto does not provide. */
    val needsUnsupported: Boolean = false,
) {
    /** Without `@match` and `@include` a script runs on every page, as in Greasemonkey. */
    val runsEverywhere: Boolean get() = matches.isEmpty() && includes.isEmpty()

    companion object {
        private val OPENING = Regex("^\\s*//\\s*==UserScript==\\s*$")
        private val CLOSING = Regex("^\\s*//\\s*==/UserScript==\\s*$")
        private val KEY = Regex("^\\s*//\\s*@([\\w:-]+)(?:\\s+(.*?))?\\s*$")

        fun parse(code: String): UserScriptHeader {
            val lines = code.lineSequence().dropWhile { !OPENING.matches(it) }.drop(1).toList()
            val end = lines.indexOfFirst { CLOSING.matches(it) }
            if (end < 0) return UserScriptHeader()
            val entries =
                lines.take(end).mapNotNull { line ->
                    KEY.find(line)?.let { it.groupValues[1] to it.groupValues[2] }
                }

            fun all(key: String) = entries.filter { it.first == key && it.second.isNotEmpty() }.map { it.second }

            return UserScriptHeader(
                name = all("name").firstOrNull().orEmpty(),
                matches = all("match"),
                includes = all("include"),
                excludes = all("exclude"),
                excludeMatches = all("exclude-match"),
                runAt =
                    when (all("run-at").firstOrNull()) {
                        "document-start" -> UserScriptRunAt.DOCUMENT_START
                        "document-body", "document-end" -> UserScriptRunAt.DOCUMENT_END
                        else -> UserScriptRunAt.DOCUMENT_IDLE
                    },
                noFrames = entries.any { it.first == "noframes" },
                needsUnsupported = all("require").isNotEmpty() || all("grant").any { it != "none" },
            )
        }
    }
}
