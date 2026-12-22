package com.jestk.browser.util

import android.content.Context
import com.jestk.browser.domain.model.InstalledVersion

/** Null when the package manager cannot tell. */
internal fun Context.installedVersion(): InstalledVersion? =
    runCatching {
        @Suppress("DEPRECATION")
        val info = packageManager.getPackageInfo(packageName, 0)
        info.versionName?.let { InstalledVersion(it, isUpdate = info.lastUpdateTime > info.firstInstallTime) }
    }.getOrNull()
