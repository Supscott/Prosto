package com.jestk.browser.engine.download

/** Notification ids of one download, shared by the code that posts and the code that cancels them. */
internal object DownloadNotificationIds {
    fun completed(downloadId: Long): Int = (downloadId + 10_000).toInt()

    fun failed(downloadId: Long): Int = (downloadId + 20_000).toInt()
}
