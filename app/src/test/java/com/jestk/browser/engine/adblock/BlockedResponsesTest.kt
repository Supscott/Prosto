package com.jestk.browser.engine.adblock

import android.graphics.BitmapFactory
import android.graphics.Color
import android.webkit.WebResourceResponse
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
class BlockedResponsesTest {
    private fun dataUrl(mime: String, body: ByteArray) =
        "data:$mime;base64," + Base64.getEncoder().encodeToString(body)

    private fun bodyOf(response: WebResourceResponse) = response.data.readBytes()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun blockedImage_paintsNothing() {
        val png = bodyOf(BlockedResponses.createSmartBlockedResponse("https://ads.example/x", type = RequestType.IMAGE))
        val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size)

        assertThat(listOf(bitmap.width, bitmap.height)).containsExactly(1, 1)
        assertThat(Color.alpha(bitmap.getPixel(0, 0))).isEqualTo(0)
    }

    @Test
    fun blockedFrame_getsAnEmptyDocument_thoughItsAcceptListsImages() {
        val accept = mapOf("Accept" to "text/html,application/xhtml+xml,image/avif,image/webp,*/*;q=0.8")
        val typed = BlockedResponses.createSmartBlockedResponse("https://ads.example/x.gif", null, accept, RequestType.SUBDOCUMENT)
        val untyped = BlockedResponses.createSmartBlockedResponse("https://ads.example/x", null, accept)

        assertThat(typed.mimeType).isEqualTo("text/html")
        assertThat(String(bodyOf(typed))).isEqualTo("<!DOCTYPE html><html><body></body></html>")
        assertThat(untyped.mimeType).isEqualTo("text/html")
    }

    @Test
    fun aKnownTypeWinsOverTheAddress() {
        fun mime(url: String, type: RequestType) = BlockedResponses.createSmartBlockedResponse(url, type = type).mimeType

        assertThat(mime("https://ads.example/pixel/run", RequestType.SCRIPT)).isEqualTo("application/javascript")
        assertThat(mime("https://ads.example/adsbygoogle", RequestType.IMAGE)).isEqualTo("image/png")
        assertThat(mime("https://ads.example/pixel", RequestType.OTHER)).isEqualTo("image/png")
    }

    @Test
    fun fromDataUrl_decodesJavascript() {
        val response = BlockedResponses.fromDataUrl(dataUrl("application/javascript", "(function(){})();".toByteArray()))

        assertThat(response.mimeType).isEqualTo("application/javascript")
        assertThat(response.encoding).isEqualTo("UTF-8")
        assertThat(response.statusCode).isEqualTo(200)
        assertThat(String(bodyOf(response))).isEqualTo("(function(){})();")
    }

    @Test
    fun fromDataUrl_decodesGifBytesWithoutEncoding() {
        val gif = byteArrayOf(0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00)
        val response = BlockedResponses.fromDataUrl(dataUrl("image/gif", gif))

        assertThat(response.mimeType).isEqualTo("image/gif")
        assertThat(response.encoding).isNull()
        assertThat(bodyOf(response)).isEqualTo(gif)
    }

    @Test
    fun fromDataUrl_decodesHtmlAndText() {
        assertThat(BlockedResponses.fromDataUrl(dataUrl("text/html", "<p></p>".toByteArray())).mimeType)
            .isEqualTo("text/html")
        val text = BlockedResponses.fromDataUrl(dataUrl("text/plain", "ok".toByteArray()))
        assertThat(String(bodyOf(text))).isEqualTo("ok")
    }

    @Test
    fun fromDataUrl_usesTheSameCorsHeadersAsTheSmartResponse() {
        val headers = mapOf("Origin" to "https://news.example")
        val response = BlockedResponses.fromDataUrl(dataUrl("text/plain", "x".toByteArray()), headers)

        assertThat(response.responseHeaders["Access-Control-Allow-Origin"]).isEqualTo("https://news.example")
        assertThat(response.responseHeaders["Access-Control-Allow-Credentials"]).isEqualTo("true")
        assertThat(response.responseHeaders["Access-Control-Allow-Headers"]).isEqualTo("*")
    }

    @Test
    fun fromDataUrl_badDataUrlYieldsTheEmptyResponse() {
        val bad = listOf("", "https://example.com/a.js", "data:text/plain", "data:text/plain,hello", "data:text/plain;base64,!!!")
        for (url in bad) {
            val response = BlockedResponses.fromDataUrl(url)
            assertThat(response.mimeType).isEqualTo("text/plain")
            assertThat(bodyOf(response)).isEmpty()
        }
    }
}
