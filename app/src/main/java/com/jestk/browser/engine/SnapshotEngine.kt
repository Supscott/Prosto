package com.jestk.browser.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebView
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.mutableStateMapOf
import com.jestk.browser.util.atomicMoveTo
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

object SnapshotEngine {

    private const val TAG = "SnapshotEngine"
    private const val THUMBNAIL_WIDTH = 360

    private val requestIdGenerator = AtomicLong(0)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var applicationContext: Context? = null

    /** The app's own files, null before [init]. */
    internal val filesDir: File? get() = applicationContext?.filesDir

    private val scopeLock = Any()

    /** Bumped when a snapshot file is rewritten: its path stays, so the image has to be told. Main thread. */
    private val versions = mutableStateMapOf<String, Int>()

    fun version(path: String?): Int = path?.let(versions::get) ?: 0

    @Volatile
    private var coroutineScope: CoroutineScope = createScope()

    private fun createScope(): CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Returns the scope that runs the snapshot work, recreating it when it was cancelled by
     * [shutdown].
     *
     * The engine is an app-scoped singleton: a shutdown must never leave it unable to capture
     * snapshots, so the scope is recreated lazily instead of staying dead.
     */
    private fun activeScope(): CoroutineScope =
        synchronized(scopeLock) {
            val current = coroutineScope
            if (current.coroutineContext[Job]?.isActive == true) {
                current
            } else {
                createScope().also { coroutineScope = it }
            }
        }

    /**
     * Reports whether the background scope of the engine is running.
     * Used by the tests to verify the teardown contract of [shutdown].
     */
    internal fun isScopeActive(): Boolean = coroutineScope.coroutineContext[Job]?.isActive == true

    /**
     * Makes sure the engine owns a running scope, recreating it after a [shutdown].
     * Used by the tests to verify the teardown contract of [shutdown].
     */
    internal fun ensureScope(): Boolean = activeScope().coroutineContext[Job]?.isActive == true

    /**
     * Cancels the pending snapshot work and releases the scope.
     *
     * The call is idempotent and safe for a live app: the scope is recreated lazily on the next
     * capture, so the engine keeps working after a shutdown.
     */
    fun shutdown() {
        synchronized(scopeLock) {
            coroutineScope.cancel()
        }
    }

    /**
     * Stores the application context used to resolve the snapshot directory.
     *
     * The method is called on every capture, so it must not cancel the running scope: the scope
     * is only replaced when it was already cancelled by [shutdown], which keeps the scope from
     * leaking when the engine is initialised more than once.
     */
    fun init(context: Context) {
        applicationContext = context.applicationContext
    }

    fun deleteTabSnapshot(tabId: String) {
        applicationContext?.let { ctx ->
            deleteTabSnapshot(ctx, tabId)
        }
    }

    fun deleteTabSnapshot(context: Context, tabId: String) {
        init(context)
        try {
            val snapshotsDir = File(context.applicationContext.filesDir, "snapshots")
            val targetFile = File(snapshotsDir, "tab_${tabId}.jpg")
            if (targetFile.exists()) {
                targetFile.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete snapshot for tab $tabId", e)
        }
    }

    /** Tests reset the singleton with it; closing tabs deletes per tab. */
    @VisibleForTesting
    fun deleteAllSnapshots(context: Context? = applicationContext) {
        context?.let { ctx ->
            try {
                val snapshotsDir = File(ctx.applicationContext.filesDir, "snapshots")
                if (snapshotsDir.exists()) {
                    snapshotsDir.listFiles()?.forEach { it.delete() }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete all snapshots", e)
            }
        }
    }

    fun captureSnapshot(
        webView: WebView,
        tabId: String,
        context: Context,
        /** Posted to the main thread once Blink has drawn the pending frames. */
        onDrawn: (() -> Unit)? = null,
        onComplete: (String?) -> Unit
    ) {
        init(context)
        // An incognito page is never written to disk.
        val persist = (webView as? NestedWebView)?.isIncognito != true
        val width = webView.width
        val height = webView.height

        if (width <= 0 || height <= 0) {
            onComplete(null)
            return
        }

        val requestId = requestIdGenerator.incrementAndGet()
        // Taken now: a document started from here on is neither sampled nor stored.
        val isSameDocument = WebViewCapture.sameDocumentCheck(webView)
        val capture = {
            processCanvasCapture(webView, tabId, context, isSameDocument, onDrawn, persist, onComplete)
        }

        // Use postVisualStateCallback so Blink has rendered pending frames before drawing
        try {
            webView.postVisualStateCallback(requestId, object : WebView.VisualStateCallback() {
                override fun onComplete(requestId: Long) {
                    capture()
                }
            })
        } catch (e: Exception) {
            // Fallback with small delay if visual state callback throws
            Log.w(TAG, "Visual state callback failed for tab $tabId, retrying with delay", e)
            mainHandler.postDelayed({ capture() }, 100)
        }
    }

    /** The tab whose stored snapshot is what the user sees of it now, under the raised dock, and whether its page is still the same. Main thread. */
    private var uncovered: Pair<String, () -> Boolean>? = null

    /**
     * Copies the shown page from the screen just before the dock's menu covers it. Leaving the tab from under
     * the menu then needs no software draw of the page, which costs the switch its first frames. Does nothing
     * when the page cannot be copied: [captureLeaving] then draws it as before.
     */
    fun captureUncovered(webView: WebView, tabId: String, onComplete: (String?) -> Unit) {
        uncovered = null
        val view = webView as? NestedWebView ?: return
        if (!isStorable(view) || !WebViewCapture.isCopyable(view, PageCover.None)) return
        val bitmap = createThumbnail(view, tabId) ?: return
        val isAsked = copyThumbnail(view, tabId, bitmap) { path ->
            if (path == null) uncovered = null
            onComplete(path)
        }
        if (isAsked) uncovered = tabId to WebViewCapture.sameDocumentCheck(view)
    }

    /** The menu is gone: the page may scroll and change again. */
    fun forgetUncovered() {
        uncovered = null
    }

    /**
     * Stores what the user last saw of a tab they are leaving. The page is read now, before it is
     * hidden: copied from the screen, or drawn when something of ours covers it, unless
     * [captureUncovered] has stored it already.
     */
    fun captureLeaving(webView: WebView, tabId: String, onComplete: (String?) -> Unit) {
        val view = webView as? NestedWebView
        val isStored = uncovered?.let { (id, isSameDocument) -> id == tabId && isSameDocument() } == true
        if (view == null || isStored || !isStorable(view)) {
            onComplete(null)
            return
        }
        val bitmap = createThumbnail(view, tabId)
        if (bitmap == null) {
            onComplete(null)
            return
        }
        if (copyThumbnail(view, tabId, bitmap, onComplete)) return
        try {
            WebViewCapture.drawArea(view, Rect(0, 0, view.width, view.height), bitmap)
            saveSnapshotBitmap(bitmap, tabId, view.context, onComplete)
        } catch (e: Exception) {
            Log.w(TAG, "Could not draw tab $tabId", e)
            onComplete(null)
        }
    }

    private fun isStorable(view: NestedWebView): Boolean =
        !view.isIncognito && view.showsCurrentDocument && view.width > 0 && view.height > 0

    private fun createThumbnail(view: WebView, tabId: String): Bitmap? = try {
        val targetHeight = (view.height * THUMBNAIL_WIDTH.toFloat() / view.width).toInt().coerceAtLeast(1)
        Bitmap.createBitmap(THUMBNAIL_WIDTH, targetHeight, Bitmap.Config.ARGB_8888)
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "Out of memory capturing tab $tabId", e)
        null
    }

    /** False when the page cannot be copied from the screen; [onComplete] is then never called. */
    private fun copyThumbnail(view: WebView, tabId: String, into: Bitmap, onComplete: (String?) -> Unit): Boolean {
        val context = view.context.applicationContext
        return WebViewCapture.copyFromScreen(view, Rect(0, 0, view.width, view.height), into, PageCover.None) { copied ->
            if (copied) saveSnapshotBitmap(into, tabId, context, onComplete) else onComplete(null)
        }
    }

    private fun processCanvasCapture(
        webView: WebView,
        tabId: String,
        context: Context,
        isSameDocument: () -> Boolean,
        onDrawn: (() -> Unit)?,
        persist: Boolean,
        onComplete: (String?) -> Unit
    ) {
        if (onDrawn != null) mainHandler.post { if (isSameDocument()) onDrawn() }
        if (!persist) {
            onComplete(null)
            return
        }
        val width = webView.width.coerceAtLeast(1)
        val height = webView.height.coerceAtLeast(1)

        val targetWidth = THUMBNAIL_WIDTH
        val scale = targetWidth.toFloat() / width
        val targetHeight = (height * scale).toInt().coerceAtLeast(targetWidth)

        val thumbnailBitmap = try {
            Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to capture canvas for tab $tabId", e)
            onComplete(null)
            return
        }

        WebViewCapture.readLoadedPage(webView, thumbnailBitmap, isSameDocument) { isRead ->
            if (isRead) saveSnapshotBitmap(thumbnailBitmap, tabId, context, onComplete) else onComplete(null)
        }
    }

    private fun saveSnapshotBitmap(
        thumbnailBitmap: Bitmap,
        tabId: String,
        context: Context,
        onComplete: (String?) -> Unit
    ) {
        val appContext = context.applicationContext
        activeScope().launch {
            try {
                val snapshotsDir = File(appContext.filesDir, "snapshots").apply {
                    if (!exists()) mkdirs()
                }
                val targetFile = File(snapshotsDir, "tab_${tabId}.jpg")
                val tempFile = File(snapshotsDir, "tab_${tabId}.jpg.tmp")

                FileOutputStream(tempFile).use { out ->
                    thumbnailBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                if (!tempFile.atomicMoveTo(targetFile)) {
                    tempFile.delete()
                    throw IOException("Could not move snapshot for tab $tabId")
                }
                thumbnailBitmap.recycle()

                Log.d(TAG, "Captured snapshot for tab $tabId")
                mainHandler.post {
                    versions[targetFile.absolutePath] = version(targetFile.absolutePath) + 1
                    onComplete(targetFile.absolutePath)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to write snapshot file for tab $tabId", e)
                try {
                    thumbnailBitmap.recycle()
                } catch (recycleError: Exception) {
                    Log.d(TAG, "Best-effort bitmap recycle failed for tab $tabId", recycleError)
                }
                mainHandler.post { onComplete(null) }
            }
        }
    }
}
