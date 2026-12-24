package com.jestk.browser.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import coil.imageLoader
import coil.request.ImageRequest
import com.jestk.browser.R
import com.jestk.browser.engine.FaviconManager

internal const val EXTRA_SITE_SHORTCUT = "com.jestk.browser.extra.SITE_SHORTCUT"
internal const val EXTRA_SHORTCUT_LABEL = "com.jestk.browser.extra.SHORTCUT_LABEL"

/** Side of an adaptive icon bitmap, and of the site icon inside its always visible middle. */
private const val ICON_CANVAS_PX = 216
private const val ICON_SITE_PX = 108

/** Asks the launcher to pin a shortcut that opens [url] in this browser. */
internal suspend fun Context.pinSiteShortcut(url: String, title: String, faviconUrl: String?) {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
        Toast.makeText(this, R.string.shortcut_unsupported, Toast.LENGTH_LONG).show()
        return
    }
    val label = title.ifBlank { Uri.parse(url).host.orEmpty() }.ifBlank { url }
    val siteIcon = FaviconManager.toImageModel(faviconUrl)?.let { model ->
        imageLoader.execute(ImageRequest.Builder(this).data(model).size(ICON_SITE_PX).allowHardware(false).build()).drawable
    }
    val shortcut = ShortcutInfoCompat.Builder(this, url)
        .setShortLabel(label)
        .setIcon(IconCompat.createWithAdaptiveBitmap(shortcutBitmap(siteIcon, label)))
        .setIntent(siteWindowIntent(url, label))
        .build()
    ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
}

/** Opens [url] in a task of its own, without the dock. The address names the task: one window per shortcut. */
internal fun Context.siteWindowIntent(url: String, label: String?): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(url), this, SiteWindowActivity::class.java)
        .putExtra(EXTRA_SITE_SHORTCUT, true)
        .putExtra(EXTRA_SHORTCUT_LABEL, label)

internal fun Context.hasPinnedSiteShortcut(): Boolean =
    runCatching {
        ShortcutManagerCompat.getShortcuts(this, ShortcutManagerCompat.FLAG_MATCH_PINNED).any { it.id.startsWith("http") }
    }.getOrDefault(false)

/** Shortcuts pinned by an earlier version open in the browser: points them at the window. Call off the main thread. */
internal fun Context.markPinnedShortcuts() {
    runCatching {
        val pinned =
            ShortcutManagerCompat.getShortcuts(this, ShortcutManagerCompat.FLAG_MATCH_PINNED)
                // A site shortcut's id is its address.
                .filter { it.id.startsWith("http") }
                .map {
                    ShortcutInfoCompat.Builder(this, it.id)
                        .setShortLabel(it.shortLabel)
                        .setIntent(siteWindowIntent(it.id, it.shortLabel.toString()))
                        .build()
                }
        if (pinned.isNotEmpty()) ShortcutManagerCompat.updateShortcuts(this, pinned)
    }
}

/** The site icon on white, or the first letter of [label] for a site without one. */
internal fun shortcutBitmap(siteIcon: Drawable?, label: String): Bitmap {
    val bitmap = Bitmap.createBitmap(ICON_CANVAS_PX, ICON_CANVAS_PX, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    if (siteIcon != null) {
        val start = (ICON_CANVAS_PX - ICON_SITE_PX) / 2
        siteIcon.setBounds(start, start, start + ICON_SITE_PX, start + ICON_SITE_PX)
        siteIcon.draw(canvas)
    } else {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = ICON_SITE_PX.toFloat()
            textAlign = Paint.Align.CENTER
        }
        val letter = label.take(label.offsetByCodePoints(0, 1)).uppercase()
        canvas.drawText(letter, ICON_CANVAS_PX / 2f, ICON_CANVAS_PX / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
    }
    return bitmap
}
