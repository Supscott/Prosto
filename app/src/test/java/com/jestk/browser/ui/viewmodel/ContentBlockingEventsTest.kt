package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.engine.adblock.ContentBlockingControls
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.ui.viewmodel.events.ContentBlockingEventHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** Level changes, "update now" and the status mirror of CB-15, driven through the event handler. */
@OptIn(ExperimentalCoroutinesApi::class)
class ContentBlockingEventsTest {
    private val dispatcher = StandardTestDispatcher()

    private class FakeControls : ContentBlockingControls {
        val flow = MutableStateFlow(ContentBlockingStatus())
        val calls = mutableListOf<String>()
        override val status: Flow<ContentBlockingStatus> = flow

        override suspend fun setLevel(level: ProtectionLevel) {
            calls += "setLevel:$level"
            flow.value = flow.value.copy(level = level)
        }

        override suspend fun setLanguage(id: String, isOn: Boolean) {
            calls += "setLanguage:$id:$isOn"
        }

        override suspend fun chooseLanguages(ids: Set<String>) {
            calls += "choose:$ids"
        }

        override suspend fun addOwnList(url: String, title: String?, isOn: Boolean) {
            calls += "add:$url"
        }

        override suspend fun setOwnList(id: String, isOn: Boolean) {
            calls += "setOwn:$id:$isOn"
        }

        override suspend fun removeOwnList(id: String) {
            calls += "remove:$id"
        }

        override fun updateNow() {
            calls += "updateNow"
        }
    }

    private var state = BrowserUiState()

    private fun TestScope.handler(
        controls: ContentBlockingControls?,
        scope: kotlinx.coroutines.CoroutineScope = this,
    ) = ContentBlockingEventHandler(
        controls = controls,
        updateUiState = { transform -> state = transform(state) },
        scope = scope,
        ioDispatcher = dispatcher,
    )

    @Test
    fun strictSavesTheLevelThenStartsTheDownload() = runTest(dispatcher) {
        val controls = FakeControls()
        handler(controls).handle(SetProtectionLevel(ProtectionLevel.STRICT))
        advanceUntilIdle()

        assertThat(controls.calls).containsExactly("setLevel:STRICT", "updateNow").inOrder()
    }

    @Test
    fun aLanguageTurnedOnIsDownloaded_oneTurnedOffIsNot() = runTest(dispatcher) {
        val controls = FakeControls()
        handler(controls).handle(SetFilterLanguage("de", true))
        advanceUntilIdle()
        handler(controls).handle(SetFilterLanguage("ru", false))
        advanceUntilIdle()

        assertThat(controls.calls).containsExactly("setLanguage:de:true", "updateNow", "setLanguage:ru:false").inOrder()
    }

    @Test
    fun anOwnListIsDownloadedWhenAddedOrTurnedOn_notWhenTurnedOffOrRemoved() = runTest(dispatcher) {
        val controls = FakeControls()
        val events = listOf(AddOwnFilterList("https://a.example/l"), SetOwnFilterList("x", true), SetOwnFilterList("x", false), RemoveOwnFilterList("x"))
        for (event in events) {
            handler(controls).handle(event)
            advanceUntilIdle()
        }

        assertThat(controls.calls)
            .containsExactly("add:https://a.example/l", "updateNow", "setOwn:x:true", "updateNow", "setOwn:x:false", "remove:x").inOrder()
    }

    @Test
    fun standardOnlyRecompilesWithoutDownloading() = runTest(dispatcher) {
        val controls = FakeControls()
        handler(controls).handle(SetProtectionLevel(ProtectionLevel.STANDARD))
        advanceUntilIdle()

        assertThat(controls.calls).containsExactly("setLevel:STANDARD")
    }

    @Test
    fun closingTheStrictDownloadCancelsItAndStaysOnStandard() = runTest(dispatcher) {
        val controls = FakeControls()
        handler(controls).handle(SetProtectionLevel(ProtectionLevel.STRICT))
        advanceUntilIdle()
        controls.calls.clear()

        handler(controls).handle(CancelStrictDownload)
        advanceUntilIdle()

        assertThat(controls.calls).containsExactly("setLevel:STANDARD")
        assertThat(controls.flow.value.level).isEqualTo(ProtectionLevel.STANDARD)
    }

    @Test
    fun updateNowSchedulesTheWorker() = runTest(dispatcher) {
        val controls = FakeControls()
        handler(controls).handle(UpdateFilterListsNow)

        assertThat(controls.calls).containsExactly("updateNow")
    }

    @Test
    fun statusIsMirroredIntoTheUiState() = runTest(dispatcher) {
        val controls = FakeControls()
        val observerScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + dispatcher)
        handler(controls, observerScope).observe()
        advanceUntilIdle()
        controls.flow.value = ContentBlockingStatus(
            level = ProtectionLevel.STRICT,
            ruleCount = 120_000,
            isUpdating = true,
            lastUpdatedAt = 5L,
        )
        advanceUntilIdle()
        observerScope.cancel()

        assertThat(state.contentBlocking.level).isEqualTo(ProtectionLevel.STRICT)
        assertThat(state.contentBlocking.ruleCount).isEqualTo(120_000)
        assertThat(state.contentBlocking.isStrictPending).isTrue()
    }

    @Test
    fun strictIsNotPendingOnceTheListsAreReady() {
        val status = ContentBlockingStatus(level = ProtectionLevel.STRICT, strictReady = true)

        assertThat(status.isStrictPending).isFalse()
    }

    @Test
    fun withoutControlsEventsAreIgnored() = runTest(dispatcher) {
        val handler = handler(null, backgroundScope)
        handler.observe()
        handler.handle(UpdateFilterListsNow)
        handler.handle(SetProtectionLevel(ProtectionLevel.STRICT))
        advanceUntilIdle()

        assertThat(state.contentBlocking).isEqualTo(ContentBlockingStatus())
    }
}
