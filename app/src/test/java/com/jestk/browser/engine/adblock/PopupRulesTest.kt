package com.jestk.browser.engine.adblock

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class PopupRulesTest {
    @Test
    fun hostRuleBecomesADocumentRule() {
        assertThat(PopupRules.rewrite("||ads.example^\$popup")).isEqualTo("||ads.example^\$document")
    }

    @Test
    fun otherOptionsAreKeptAndTypeOptionsDropped() {
        assertThat(PopupRules.rewrite("||ads.example^\$popup,third-party,domain=a.com|b.com"))
            .isEqualTo("||ads.example^\$document,third-party,domain=a.com|b.com")
        assertThat(PopupRules.rewrite("||ads.example^\$script,popup,1p")).isEqualTo("||ads.example^\$document,1p")
    }

    @Test
    fun pathRulesAndExceptionsAreRewrittenToo() {
        assertThat(PopupRules.rewrite("||site.test^*/go.php\$popup")).isEqualTo("||site.test^*/go.php\$document")
        assertThat(PopupRules.rewrite("@@||ok.example^\$popup")).isEqualTo("@@||ok.example^\$document")
    }

    @Test
    fun nonPopupLinesAndUnsupportedModifiersAreLeftOut() {
        for (line in listOf(
            "||ads.example^",
            "||ads.example^\$script",
            "||ads.example^\$~popup,third-party",
            "example.com##.ad",
            "! comment \$popup",
            "[Adblock Plus 2.0]",
            "||ads.example^\$popup,redirect=noopjs",
            "",
        )) {
            assertThat(PopupRules.rewrite(line)).isNull()
        }
    }

    private fun extract(vararg lists: String) = StringBuilder().also { out -> lists.forEach { PopupRules.extract(it.reader(), out) } }.toString()

    @Test
    fun extractJoinsThePopupRulesOfAllListsIntoOneList() {
        assertThat(extract("||a.example^\$popup\n||b.example^\n", "! x\n@@||c.example^\$popup,domain=d.com\r\n"))
            .isEqualTo("||a.example^\$document\n@@||c.example^\$document,domain=d.com\n")
        assertThat(extract("||b.example^", "popup", "", "\n")).isEmpty()
        assertThat(extract("||last.example^\$popup")).isEqualTo("||last.example^\$document\n")
    }

    @Test
    fun extractTakesEveryPopupRuleOfTheBundledLists() {
        val lists = File("src/main/assets/filters/standard/ads").listFiles()!!.sorted().map { it.readText() }
        val expected = lists.flatMap { it.split('\n') }.filter { "popup" in it }.mapNotNull { PopupRules.rewrite(it.trim()) }

        assertThat(expected.size).isGreaterThan(100)
        assertThat(extract(*lists.toTypedArray()).lines().dropLast(1)).isEqualTo(expected)
    }
}
