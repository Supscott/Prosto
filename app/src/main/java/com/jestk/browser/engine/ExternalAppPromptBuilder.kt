package com.jestk.browser.engine

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import com.jestk.browser.domain.model.ExternalAppPrompt

/**
 * The prompt that offers the activity [match], with its label and icon. Without a match the prompt
 * is named [fallbackName] and has no icon.
 */
internal fun promptFor(
    match: ResolveInfo?,
    packageManager: PackageManager,
    tabId: String,
    intentUri: String,
    domain: String,
    appPackage: String? = match?.activityInfo?.packageName,
    fallbackName: String = "",
    isInstalled: Boolean = true
): ExternalAppPrompt = ExternalAppPrompt(
    tabId = tabId,
    appName = match?.loadLabel(packageManager)?.toString() ?: fallbackName,
    appPackage = appPackage,
    appIcon = match?.loadIcon(packageManager)?.toAppIcon(),
    intentUri = intentUri,
    isInstalled = isInstalled,
    domain = domain
)

/**
 * The prompt that offers the installed package [appPackage] itself, when no activity matched.
 * [fallbackName] stands in for a missing or blank application label.
 */
internal fun promptForInstalledPackage(
    appPackage: String,
    packageManager: PackageManager,
    tabId: String,
    intentUri: String,
    domain: String,
    fallbackName: String
): ExternalAppPrompt {
    val appInfo: ApplicationInfo? = ExternalAppResolver.getApplicationInfoSafe(packageManager, appPackage)
    return ExternalAppPrompt(
        tabId = tabId,
        appName = appInfo?.loadLabel(packageManager)?.toString()?.ifBlank { null } ?: fallbackName,
        appPackage = appPackage,
        appIcon = appInfo?.loadIcon(packageManager)?.toAppIcon(),
        intentUri = intentUri,
        domain = domain
    )
}
