package com.jestk.browser.domain.model

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

/** What reading a file the user picked as a script gave (PRO-538). */
sealed interface UserScriptFile {
    data class Loaded(val code: String) : UserScriptFile

    data object TooLarge : UserScriptFile

    /** Not UTF-8, or binary data. */
    data object NotText : UserScriptFile

    data object Unreadable : UserScriptFile
}

/** UTF-8 takes at most three bytes for one `Char`; one more for the byte order mark. */
private const val MAX_FILE_BYTES = UserScript.MAX_CODE_LENGTH * 3 + 3

private const val BYTE_ORDER_MARK = "\uFEFF"

/** Reads at most one byte past the limit, so a huge file is refused without being loaded. */
fun readUserScriptFile(input: InputStream): UserScriptFile {
    val buffer = ByteArray(MAX_FILE_BYTES + 1)
    var size = 0
    while (size < buffer.size) {
        val read = input.read(buffer, size, buffer.size - size)
        if (read < 0) break
        size += read
    }
    if (size > MAX_FILE_BYTES) return UserScriptFile.TooLarge
    val text =
        try {
            // A new decoder reports bad input instead of replacing it.
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buffer, 0, size)).toString()
        } catch (_: CharacterCodingException) {
            return UserScriptFile.NotText
        }
    // A binary file can be valid UTF-8, but not without zero bytes.
    if ('\u0000' in text) return UserScriptFile.NotText
    val code = text.removePrefix(BYTE_ORDER_MARK).replace("\r\n", "\n")
    return if (code.length > UserScript.MAX_CODE_LENGTH) UserScriptFile.TooLarge else UserScriptFile.Loaded(code)
}
