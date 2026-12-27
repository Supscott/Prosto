package com.jestk.browser.data.theme

import com.jestk.browser.domain.model.ThemeParseResult
import com.jestk.browser.domain.model.ThemeTemplate
import org.json.JSONException
import org.json.JSONObject

/** A template is a few hundred characters; anything far longer is not one. */
private const val MAX_TEMPLATE_CHARS = 4_000

/** Decodes a theme's JSON; [ThemeTemplate.parse] holds the rules. Never throws on bad input. */
object ThemeTemplateCodec {
    fun decode(json: String): ThemeParseResult {
        if (json.length > MAX_TEMPLATE_CHARS) return ThemeParseResult.Invalid("json")
        return try {
            ThemeTemplate.parse(JSONObject(json).toFields())
        } catch (_: JSONException) {
            ThemeParseResult.Invalid("json")
        }
    }

    private fun JSONObject.toFields(): Map<String, Any?> =
        keys().asSequence().associateWith { key ->
            when (val value = get(key)) {
                is JSONObject -> value.toFields()
                else -> value
            }
        }
}
