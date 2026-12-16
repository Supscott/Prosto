package com.jestk.browser.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.InputStream

class UserScriptFileTest {
    private fun read(bytes: ByteArray) = readUserScriptFile(bytes.inputStream())

    private fun read(text: String) = read(text.toByteArray())

    @Test
    fun textIsLoadedWithoutByteOrderMarkAndCarriageReturns() {
        val file = read("\uFEFF// ==UserScript==\r\n// @name Пример\r\n// ==/UserScript==\r\n")

        assertThat(file).isEqualTo(UserScriptFile.Loaded("// ==UserScript==\n// @name Пример\n// ==/UserScript==\n"))
    }

    @Test
    fun codeAtTheLimitIsLoadedEvenInThreeByteCharacters() {
        val code = "€".repeat(UserScript.MAX_CODE_LENGTH)

        assertThat(read(code)).isEqualTo(UserScriptFile.Loaded(code))
    }

    @Test
    fun codeOverTheLimitIsTooLarge() {
        assertThat(read("a".repeat(UserScript.MAX_CODE_LENGTH + 1))).isEqualTo(UserScriptFile.TooLarge)
    }

    @Test
    fun anEndlessFileIsRefusedWithoutReadingAllOfIt() {
        val endless =
            object : InputStream() {
                override fun read(): Int = 'a'.code
            }

        assertThat(readUserScriptFile(endless)).isEqualTo(UserScriptFile.TooLarge)
    }

    @Test
    fun bytesThatAreNotUtf8AreNotText() {
        assertThat(read(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))).isEqualTo(UserScriptFile.NotText)
    }

    @Test
    fun validUtf8WithZeroBytesIsNotText() {
        assertThat(read(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x00))).isEqualTo(UserScriptFile.NotText)
    }
}
