package com.jestk.browser.engine

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** The resolvers of [ExternalAppResolver] for the schemes that are neither web nor `intent://`. */
internal object ExternalAppSchemes {

    fun resolveMarketScheme(
        url: String,
        uri: Uri,
        tabId: String,
        packageManager: PackageManager,
        selfPackageName: String
    ): ExternalAppResolution {
        val marketIntent = Intent(Intent.ACTION_VIEW, uri)
        val matches = ExternalAppResolver.queryMatches(packageManager, marketIntent, setOf(selfPackageName))

        return ExternalAppResolution.Offer(
            prompt = promptFor(
                match = matches.firstOrNull(),
                packageManager = packageManager,
                tabId = tabId,
                intentUri = url,
                domain = "play.google.com",
                appPackage = uri.getQueryParameter("id"),
                fallbackName = "Google Play",
                isInstalled = matches.isNotEmpty()
            ),
            isCustomScheme = true
        )
    }

    fun resolveSystemActionScheme(
        url: String,
        scheme: String,
        tabId: String,
        packageManager: PackageManager,
        selfPackageName: String
    ): ExternalAppResolution {
        val actionIntent = when (scheme) {
            "tel" -> Intent(Intent.ACTION_DIAL, Uri.parse(url))
            "mailto" -> Intent(Intent.ACTION_SENDTO, Uri.parse(url))
            "sms" -> Intent(Intent.ACTION_SENDTO, Uri.parse(url))
            else -> Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }

        val matches = ExternalAppResolver.queryMatches(packageManager, actionIntent, setOf(selfPackageName))
        return offerFirstMatch(matches.firstOrNull(), url, scheme, tabId, packageManager)
    }

    fun resolveCustomAppScheme(
        url: String,
        scheme: String,
        tabId: String,
        packageManager: PackageManager,
        selfPackageName: String
    ): ExternalAppResolution {
        val customIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        val excludedPackages = setOf(selfPackageName)
        var matches = ExternalAppResolver.queryMatches(packageManager, customIntent, excludedPackages)
        if (matches.isEmpty()) {
            // Some apps register their scheme without CATEGORY_DEFAULT; the OS can still start them.
            matches = ExternalAppResolver.queryMatches(
                packageManager,
                customIntent,
                excludedPackages,
                matchDefaultOnly = false
            )
        }
        return offerFirstMatch(matches.firstOrNull(), url, scheme, tabId, packageManager)
    }

    private fun offerFirstMatch(
        match: android.content.pm.ResolveInfo?,
        url: String,
        scheme: String,
        tabId: String,
        packageManager: PackageManager
    ): ExternalAppResolution {
        if (match == null) return ExternalAppResolution.UnresolvableScheme
        return ExternalAppResolution.Offer(
            prompt = promptFor(match, packageManager, tabId, intentUri = url, domain = scheme),
            isCustomScheme = true
        )
    }
}
