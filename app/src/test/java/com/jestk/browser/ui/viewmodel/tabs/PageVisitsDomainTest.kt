package com.jestk.browser.ui.viewmodel.tabs

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.domain.model.SearchEngine
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PageVisitsDomainTest {
    private lateinit var db: AppDatabase
    private lateinit var visits: PageVisits

    @Before
    fun setUp() {
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
        visits = PageVisits(HistoryRepositoryImpl(db.historyDao()), searchEngines = { SearchEngine.DEFAULT_ENGINES })
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun anArrivalOnADomainCountsAndAMoveInsideItDoesNot() {
        assertThat(visits.claimDomain("t", "https://a.com/")).isEqualTo("a.com")
        assertThat(visits.claimDomain("t", "https://www.a.com/page")).isNull()
        assertThat(visits.claimDomain("t", "https://b.com/")).isEqualTo("b.com")
        assertThat(visits.claimDomain("t", "https://a.com/")).isEqualTo("a.com")
    }

    @Test
    fun tabsAreIndependent() {
        assertThat(visits.claimDomain("one", "https://a.com/")).isEqualTo("a.com")
        assertThat(visits.claimDomain("two", "https://a.com/")).isEqualTo("a.com")
    }

    @Test
    fun anAddressTypedOnTheSameSiteCountsOnce() {
        visits.claimDomain("t", "https://a.com/")
        visits.markTyped("t")

        assertThat(visits.claimDomain("t", "https://a.com/other")).isEqualTo("a.com")
        assertThat(visits.claimDomain("t", "https://a.com/third")).isNull()
    }

    @Test
    fun searchResultsAndNonWebPagesDoNotCountAndDoNotMoveTheTab() {
        visits.claimDomain("t", "https://a.com/")
        assertThat(visits.claimDomain("t", "https://duckduckgo.com/?q=kotlin")).isNull()
        assertThat(visits.claimDomain("t", "about:blank")).isNull()
        assertThat(visits.claimDomain("t", "https://a.com/next")).isNull()
    }

    @Test
    fun homeAgainMakesTheNextPageAnArrival() {
        visits.claimDomain("t", "https://a.com/")
        visits.reset("t")

        assertThat(visits.claimDomain("t", "https://a.com/")).isEqualTo("a.com")
    }
}
