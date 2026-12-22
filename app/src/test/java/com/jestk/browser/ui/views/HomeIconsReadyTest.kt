package com.jestk.browser.ui.views

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.imageLoader
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.engine.SiteIconBytes
import com.jestk.browser.engine.SiteIconDiskCache
import com.jestk.browser.engine.SiteIconModel
import com.jestk.browser.engine.addSiteIcons
import com.jestk.browser.engine.siteIconRequest
import com.jestk.browser.testing.drawScreen
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** Home's site icons are in its first frame when the app already has them (APP-617). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalCoroutinesApi::class)
class HomeIconsReadyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val activity get() = composeRule.activity

    @Before
    fun setUp() = Coil.setImageLoader(ImageLoader.Builder(activity).components { addSiteIcons() }.build())

    @After
    fun tearDown() = Coil.reset()

    private fun saveIcon(origin: String) {
        val png = ByteArrayOutputStream()
        Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }.compress(Bitmap.CompressFormat.PNG, 100, png)
        SiteIconDiskCache.forContext(activity).writeHit(origin, SiteIconBytes(png.toByteArray(), "image/png"), System.currentTimeMillis())
    }

    /** Coil answers on the main thread, which the test runs on: pump it until the load is done. */
    private fun loadAhead(origin: String): ImageResult {
        val load = activity.imageLoader.enqueue(siteIconRequest(activity, SiteIconModel(origin), 60, isCachedOnly = true)).job
        val deadline = System.nanoTime() + 10_000_000_000
        while (!load.isCompleted && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        check(load.isCompleted) { "the icon did not load in 10 s" }
        return load.getCompleted()
    }

    @Test
    fun `an icon loaded ahead is in the first frame, without its letter`() {
        saveIcon("https://example.com")
        assertThat(loadAhead("https://example.com")).isInstanceOf(SuccessResult::class.java)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SiteFavicon("siteicon:https://example.com", imageSize = 20.dp) { Box(Modifier.size(20.dp).testTag("letter")) }
        }

        composeRule.onNodeWithTag("letter").assertDoesNotExist()
        val frame = composeRule.runOnUiThread { activity.drawScreen() }
        assertThat(frame.getPixel(10, 10)).isEqualTo(Color.RED)
    }

    @Test
    fun `an icon the app does not have keeps the letter`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SiteFavicon("siteicon:https://example.org", imageSize = 20.dp) { Box(Modifier.size(20.dp).testTag("letter")) }
        }

        composeRule.onNodeWithTag("letter").assertExists()
    }

    @Test
    fun `loading ahead asks no site`() {
        assertThat(loadAhead("https://not-saved.invalid")).isInstanceOf(ErrorResult::class.java)

        // A site that was asked in vain leaves a marker.
        assertThat(File(activity.cacheDir, "site_icons").listFiles().orEmpty().toList()).isEmpty()
    }

    @Test
    fun `the frequent sites come first, then favourites without a saved icon`() {
        val state =
            BrowserUiState(
                frequentSites = listOf("news.example", "mail.example"),
                favorites =
                    listOf(
                        FavoriteItem(1, "Mail", "https://mail.example/inbox"),
                        FavoriteItem(2, "Saved", "https://saved.example", iconUrl = "/data/favicons/saved.png"),
                    ),
            )

        assertThat(state.homeSiteIcons().map { it.origin }).containsExactly("https://news.example", "https://mail.example").inOrder()
    }
}
