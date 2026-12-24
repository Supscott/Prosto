package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.suggestUrl
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchSuggestionParsingTest {

    @Test
    fun readsTheFirstFivePhrasesOfAnOpenSearchAnswer() {
        val body = """["ca",["cat"," car ","cat","",7,"can","cab","cap","cow"],[]]"""

        assertThat(parseSuggestions(body)).containsExactly("cat", "car", "can", "cab", "cap").inOrder()
    }

    @Test
    fun anythingElseGivesNothing() {
        assertThat(parseSuggestions("<html>blocked</html>")).isEmpty()
        assertThat(parseSuggestions("""{"error":1}""")).isEmpty()
        assertThat(parseSuggestions("""["ca"]""")).isEmpty()
    }

    @Test
    fun onlyBuiltInEnginesOnTheirOwnHostAreAsked() {
        assertThat(SearchEngine.DUCKDUCKGO.suggestUrl("a b&c")).isEqualTo("https://duckduckgo.com/ac/?type=list&q=a+b%26c")
        assertThat(SearchEngine.DEFAULT_ENGINES.map { it.suggestUrl("x") }).doesNotContain(null)
        assertThat(SearchEngine.DUCKDUCKGO.copy(searchUrlTemplate = "https://example.com/?q=%s").suggestUrl("x")).isNull()
        assertThat(SearchEngine.DUCKDUCKGO.copy(id = "mine", isBuiltIn = false).suggestUrl("x")).isNull()
    }
}
