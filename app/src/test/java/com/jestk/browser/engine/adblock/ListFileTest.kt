package com.jestk.browser.engine.adblock

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ListFileTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun count(bytes: ByteArray) = ListFile(tmp.newFile().apply { writeBytes(bytes) }, trusted = false).countRules()

    private fun count(text: String) = count(text.toByteArray())

    private fun scanned(text: String) = ArrayList<String>().also { lines -> scanLines(text.reader()) { chars, start, end -> lines += String(chars, start, end - start) } }

    @Test
    fun countRules_skipsCommentsHeadersAndBlankLines() {
        assertThat(count("[Adblock Plus 2.0]\n! comment\n\n||ads.example^\n##.banner\n")).isEqualTo(2)
        assertThat(count(" \t! indented comment\r\n\r\n  ||a^\r\n\u00a0! after a no-break space\n||last^")).isEqualTo(2)
        assertThat(count("")).isEqualTo(0)
    }

    @Test
    fun countRules_ofEveryBundledListIsThatOfItsLines() {
        for (list in File("src/main/assets/filters/standard").walk().filter { it.isFile }) {
            val rules = list.readText().split('\n').map { it.trim() }.count { it.isNotEmpty() && it[0] != '!' && it[0] != '[' }

            assertThat(rules).isGreaterThan(0)
            assertThat(ListFile(list, trusted = false).countRules()).isEqualTo(rules)
        }
    }

    @Test
    fun malformedUtf8_isReadAllTheSame() {
        val broken = byteArrayOf('|'.code.toByte(), 0xff.toByte(), 0xe2.toByte(), 0x82.toByte())

        assertThat(count("||a^\n".toByteArray() + broken + "\n||b^\n".toByteArray() + broken)).isEqualTo(4)
    }

    @Test
    fun scanLines_givesEveryLineAlsoAcrossTheBuffer() {
        val long = "я".repeat(LINE_BUFFER * 2 + 7)
        val lines = listOf("", "a", "x".repeat(LINE_BUFFER - 4), "bc", long, "", "end")

        assertThat(scanned(lines.joinToString("\n"))).isEqualTo(lines)
        assertThat(scanned(lines.joinToString("\n", postfix = "\n"))).isEqualTo(lines)
        assertThat(scanned("\n".repeat(LINE_BUFFER + 1))).hasSize(LINE_BUFFER + 1)
    }
}
