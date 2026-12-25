package com.jestk.browser.engine.builder

import org.json.JSONArray
import org.json.JSONObject

/** The model's reply, checked against the schema and the rules for code. */
internal sealed interface BuilderAnswer {
    data class Script(
        val name: String,
        val summary: String,
        val paths: List<String>,
        val selectors: List<String>,
        val css: String,
        val warnings: List<String>,
        val js: String? = null,
    ) : BuilderAnswer

    /** `unsupported` or `need_clarification`; [explanation] is for the user. */
    data class Declined(val explanation: String) : BuilderAnswer

    /** It failed a check; [problem] goes back to the model once. */
    data class Invalid(val problem: String) : BuilderAnswer

    companion object {
        private const val MAX_NAME = 80
        private const val MAX_TEXT = 600
        private const val MAX_ITEMS = 40

        /**
         * The app's own dark theme: the whole page inverted, pictures inverted back, vector logos not.
         * `color-scheme` keeps WebView's darkening from inverting it a second time.
         */
        val DARK_CSS =
            """
            :root { color-scheme: only light !important; }
            html { filter: invert(0.9) hue-rotate(180deg) !important; background: #fff !important; }
            img:not([src*=".svg"]), video, canvas, iframe, [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }
            """.trimIndent()

        /** Warm paper colours for a light page. */
        val SEPIA_CSS =
            """
            :root { color-scheme: only light !important; }
            html { filter: brightness(0.78) sepia(0.8) !important; background: #fff !important; }
            """.trimIndent()

        /** [DARK_CSS] with a warm brown background and cream text. */
        val DARK_SEPIA_CSS =
            DARK_CSS.replace("invert(0.9) hue-rotate(180deg)", "invert(0.9) hue-rotate(180deg) contrast(0.85) brightness(0.8) sepia(1)")

        /** What a sepia style does on a page that is dark already: warms it without inverting. */
        const val SEPIA_ON_DARK_CSS = "html { filter: contrast(0.85) brightness(0.8) sepia(1) !important; background-color: #181818 !important; }"

        /** The stylesheets the app writes itself; a script's css holds at most one. */
        val APP_SHEETS = listOf(DARK_SEPIA_CSS, DARK_CSS, SEPIA_CSS)

        fun hasDarkSheet(css: String) = DARK_CSS in css || DARK_SEPIA_CSS in css

        fun hasSepiaSheet(css: String) = SEPIA_CSS in css || DARK_SEPIA_CSS in css

        /** A script's css without the stylesheet the app wrote itself. */
        fun ownCss(css: String): String = APP_SHEETS.fold(css) { left, sheet -> left.replace(sheet, "") }.trim()

        /** With [allowsJavaScript] false the model may answer with a style only. */
        fun schema(allowsJavaScript: Boolean = true): JSONObject {
            val text = JSONObject().put("type", "string")
            val list = JSONObject().put("type", "array").put("items", text)
            val properties =
                JSONObject()
                    .put("status", JSONObject().put("type", "string").put("enum", JSONArray(listOf("ok", "unsupported", "need_clarification"))))
                    .put("dark", JSONObject().put("type", "boolean"))
                    .put("tone", JSONObject().put("type", "string").put("enum", JSONArray(listOf("none", "sepia"))))
                    .put("name", text)
                    .put("summary", text)
                    .put("type", JSONObject().put("type", "string").put("enum", JSONArray(if (allowsJavaScript) listOf("css", "js") else listOf("css"))))
                    .put("paths", list)
                    .put("selectors", list)
                    .put("css", text)
                    .put("js", JSONObject().put("type", if (allowsJavaScript) JSONArray(listOf("string", "null")) else "null"))
                    .put("warnings", list)
            return JSONObject()
                .put("type", "object")
                .put("properties", properties)
                .put("required", JSONArray(properties.keys().asSequence().toList()))
                .put("additionalProperties", false)
        }

        fun parse(content: String, allowsJavaScript: Boolean = true): BuilderAnswer {
            val json = runCatching { JSONObject(content.trim()) }.getOrNull() ?: return Invalid("the reply is not a JSON object")
            val summary = json.optString("summary").take(MAX_TEXT)
            when (json.optString("status")) {
                "ok" -> Unit
                "unsupported", "need_clarification" -> return Declined(summary)
                else -> return Invalid("status must be ok, unsupported or need_clarification")
            }
            val name = json.optString("name").trim().take(MAX_NAME)
            if (name.isEmpty() || summary.isBlank()) return Invalid("name and summary are required")
            val type = json.optString("type")
            val isDark = json.optBoolean("dark")
            val isSepia = json.optString("tone") == "sepia"
            val own = ownCss(json.optString("css"))
            val sheet =
                when {
                    isDark && isSepia -> DARK_SEPIA_CSS
                    isDark -> DARK_CSS
                    isSepia -> SEPIA_CSS
                    else -> null
                }
            val css = listOfNotNull(own.takeIf { it.isNotEmpty() }, sheet).joinToString("\n")
            val js = if (json.isNull("js")) null else json.optString("js").takeIf { it.isNotBlank() }
            when {
                type == "css" && js == null -> Unit
                type == "js" && js != null && allowsJavaScript -> Unit
                type == "js" && !allowsJavaScript -> return Invalid("this phone runs styles only: type css, js null")
                else -> return Invalid("type css needs js null; type js needs code in js")
            }
            if (!isDark && paintsThePageDark(own)) return Invalid("do not paint the page dark yourself: set dark to true and drop the colour rules")
            // A script's style is optional; a style answer is all CSS.
            if (type == "css" || css.isNotBlank()) CssCheck.problem(css)?.let { return Invalid(it) }
            val selectors = json.optJSONArray("selectors").strings()
            if (selectors.isEmpty()) return Invalid("selectors is empty")
            val paths = json.optJSONArray("paths").strings()
            if (paths.isEmpty() || paths.any { !it.startsWith("/") }) return Invalid("paths must start with /")
            return Script(name, summary, paths, selectors, css, json.optJSONArray("warnings").strings(), js)
        }

        private val PAGE_RULE = Regex("(?:^|[},])\\s*(?:html|body|:root)\\b[^{}]*\\{([^{}]*)\\}")
        private val BACKGROUND = Regex("background(?:-color)?\\s*:\\s*(?:#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})\\b|(black)\\b)")

        /** Whether a rule for the whole page gives it a nearly black background. */
        private fun paintsThePageDark(css: String): Boolean =
            PAGE_RULE.findAll(css).any { rule ->
                BACKGROUND.findAll(rule.groupValues[1]).any { found ->
                    val hex = found.groupValues[1].let { if (it.length == 3) it.map { c -> "$c$c" }.joinToString("") else it }
                    found.groupValues[2].isNotEmpty() || hex.chunked(2).all { it.toInt(16) < 0x50 }
                }
            }

        private fun JSONArray?.strings(): List<String> =
            if (this == null) {
                emptyList()
            } else {
                (0 until minOf(length(), MAX_ITEMS)).map { optString(it).replace('\n', ' ').trim().take(MAX_TEXT) }.filter { it.isNotEmpty() }
            }
    }
}
