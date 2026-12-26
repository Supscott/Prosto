package com.jestk.browser.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.domain.model.SearchEngineHosts
import com.jestk.browser.util.UrlForLog

sealed interface ExternalAppResolution {
    data class Offer(
        val prompt: ExternalAppPrompt,
        val isCustomScheme: Boolean
    ) : ExternalAppResolution

    /**
     * The page declared `S.browser_fallback_url` for a URL we cannot hand off. The page itself
     * must be loaded instead of leaving the WebView on a failed `intent://` navigation.
     */
    data class BrowserFallback(val url: String) : ExternalAppResolution

    data object NoApp : ExternalAppResolution
    data object UnresolvableScheme : ExternalAppResolution
}

object ExternalAppResolver {

    fun areDomainAliases(d1: String?, d2: String?): Boolean = KnownDomainApps.areDomainAliases(d1, d2)

    internal val INTERNAL_SCHEMES = setOf(
        "about", "data", "javascript", "file", "blob", "content"
    )

    /** Not cached: browsers are installed and removed while the process lives. */
    fun getGenericBrowserPackages(packageManager: PackageManager, selfPackageName: String): Set<String> {
        val probeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://generic-browser-probe.example.internal")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val matches = try {
            packageManager.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        } catch (t: Throwable) {
            emptyList()
        }
        return matches.map { it.activityInfo.packageName }.toSet() + selfPackageName
    }

    fun extractDomain(url: String): String {
        return try {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme.isNotBlank() && scheme != "http" && scheme != "https" && scheme != "intent") {
                return scheme
            }
            val host = uri.host?.removePrefix("www.")?.lowercase()
            if (!host.isNullOrBlank()) {
                host
            } else {
                scheme
            }
        } catch (e: Exception) {
            ""
        }
    }

    fun resolve(
        context: Context,
        url: String,
        tabId: String,
        packageManager: PackageManager = context.packageManager
    ): ExternalAppResolution {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) return ExternalAppResolution.NoApp

        val uri = try {
            Uri.parse(trimmedUrl)
        } catch (e: Exception) {
            return ExternalAppResolution.NoApp
        }

        val scheme = uri.scheme?.lowercase() ?: return ExternalAppResolution.NoApp
        if (scheme in INTERNAL_SCHEMES) return ExternalAppResolution.NoApp

        val selfPackageName = context.packageName
        val genericBrowserPackages = getGenericBrowserPackages(packageManager, selfPackageName)

        // 1. Intent Scheme
        if (scheme == "intent") {
            return resolveIntentScheme(
                url = trimmedUrl,
                tabId = tabId,
                packageManager = packageManager,
                selfPackageName = selfPackageName,
                genericBrowserPackages = genericBrowserPackages
            )
        }

        // 2. Google Play Market Scheme
        if (scheme == "market") {
            return ExternalAppSchemes.resolveMarketScheme(
                url = trimmedUrl,
                uri = uri,
                tabId = tabId,
                packageManager = packageManager,
                selfPackageName = selfPackageName
            )
        }

        // 3. System actions: tel, mailto, sms
        if (scheme == "tel" || scheme == "mailto" || scheme == "sms") {
            return ExternalAppSchemes.resolveSystemActionScheme(
                url = trimmedUrl,
                scheme = scheme,
                tabId = tabId,
                packageManager = packageManager,
                selfPackageName = selfPackageName
            )
        }

        // 4. Standard HTTP / HTTPS
        if (scheme == "http" || scheme == "https") {
            return resolveHttpScheme(
                uri = uri,
                tabId = tabId,
                packageManager = packageManager,
                genericBrowserPackages = genericBrowserPackages
            )
        }

        // 5. Custom App Schemes (tg://, whatsapp://, viber://, etc.)
        return ExternalAppSchemes.resolveCustomAppScheme(
            url = trimmedUrl,
            scheme = scheme,
            tabId = tabId,
            packageManager = packageManager,
            selfPackageName = selfPackageName
        )
    }

    /**
     * Queries activities for [intent], optionally allowing filters without `CATEGORY_DEFAULT`.
     * Every `PackageManager` failure degrades to "no match" instead of crashing navigation.
     */
    internal fun queryMatches(
        packageManager: PackageManager,
        intent: Intent,
        excludedPackages: Set<String>,
        matchDefaultOnly: Boolean = true
    ): List<android.content.pm.ResolveInfo> = try {
        val flags = if (matchDefaultOnly) PackageManager.MATCH_DEFAULT_ONLY else 0
        packageManager.queryIntentActivities(intent, flags)
            .filter { it.activityInfo.packageName !in excludedPackages }
    } catch (t: Throwable) {
        emptyList()
    }

    private fun resolveIntentScheme(
        url: String,
        tabId: String,
        packageManager: PackageManager,
        selfPackageName: String,
        genericBrowserPackages: Set<String>
    ): ExternalAppResolution {
        val parsedIntent = try {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        } catch (e: Exception) {
            // The exception message repeats the whole URI, so only its type is logged.
            Log.w("ExternalAppResolver", "Failed to parse intent URI: ${UrlForLog.redact(url)} (${e.javaClass.simpleName})")
            return ExternalAppResolution.UnresolvableScheme
        }

        // Capture the package before component/selector are cleared: an intent:// URL may name
        // only a component, and that component is the only way to identify the target app.
        val componentPackage = parsedIntent.component?.packageName
        val targetPackages = listOfNotNull(parsedIntent.`package`, componentPackage)
            .filter { it.isNotBlank() && it != selfPackageName && it !in genericBrowserPackages }

        parsedIntent.addCategory(Intent.CATEGORY_BROWSABLE)
        parsedIntent.component = null
        parsedIntent.selector = null
        // A page chooses the flags too, and URI grant flags would open our own files to the app.
        parsedIntent.flags = 0

        val excludedPackages = genericBrowserPackages + selfPackageName
        val domain = extractDomain(url).ifBlank { targetPackages.firstOrNull().orEmpty() }

        // Enforce CATEGORY_BROWSABLE: web content must never match internal non-browsable activities.
        val matches = queryMatches(packageManager, parsedIntent, excludedPackages)

        if (matches.isNotEmpty()) {
            return ExternalAppResolution.Offer(
                prompt = promptFor(
                    match = matches.first(),
                    packageManager = packageManager,
                    tabId = tabId,
                    intentUri = parsedIntent.toUri(Intent.URI_INTENT_SCHEME),
                    domain = domain
                ),
                isCustomScheme = true
            )
        }

        // The target package is installed but did not match the filter: offer the app itself
        // instead of sending an installed user to the Play Store.
        for (targetPackage in targetPackages) {
            if (!isPackageInstalled(packageManager, targetPackage)) continue
            val directIntent = Intent(Intent.ACTION_VIEW, parsedIntent.data).apply {
                setPackage(targetPackage)
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            if (queryMatches(packageManager, directIntent, excludedPackages).isEmpty()) continue

            return ExternalAppResolution.Offer(
                prompt = promptForInstalledPackage(
                    appPackage = targetPackage,
                    packageManager = packageManager,
                    tabId = tabId,
                    intentUri = directIntent.toUri(Intent.URI_INTENT_SCHEME),
                    domain = domain.ifBlank { targetPackage },
                    fallbackName = targetPackage
                ),
                isCustomScheme = true
            )
        }

        // The site declared how to fall back (usually a store or download page): honour it before
        // inventing our own market:// offer.
        val fallbackUrl = parsedIntent.getStringExtra("browser_fallback_url")
        if (!fallbackUrl.isNullOrBlank() &&
            (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))
        ) {
            return ExternalAppResolution.BrowserFallback(fallbackUrl)
        }

        // App not installed and no site fallback: offer the market listing when the package is known.
        val missingPackage = targetPackages.firstOrNull { !isPackageInstalled(packageManager, it) }
        if (missingPackage != null) {
            return ExternalAppResolution.Offer(
                prompt = promptFor(
                    match = null,
                    packageManager = packageManager,
                    tabId = tabId,
                    intentUri = "market://details?id=$missingPackage",
                    domain = domain.ifBlank { missingPackage },
                    appPackage = missingPackage,
                    isInstalled = false
                ),
                isCustomScheme = true
            )
        }

        return ExternalAppResolution.UnresolvableScheme
    }

    private fun resolveHttpScheme(
        uri: Uri,
        tabId: String,
        packageManager: PackageManager,
        genericBrowserPackages: Set<String>
    ): ExternalAppResolution {
        val host = uri.host?.removePrefix("www.")?.lowercase().orEmpty()
        if (host.isBlank() || SearchEngineHosts.isSearchEngineHost(host)) {
            return ExternalAppResolution.NoApp
        }
        val canonicalDomain = KnownDomainApps.DOMAIN_ALIASES[host] ?: host

        val candidateHosts = buildList {
            uri.host?.lowercase()?.let { add(it) }
            if (!host.startsWith("www.")) add("www.$host")
            add(host)
            add("m.$host")
            if (canonicalDomain != host) {
                add(canonicalDomain)
                add("www.$canonicalDomain")
                add("m.$canonicalDomain")
            }
        }.filter { it.isNotBlank() }.distinct()

        fun queryActivities(targetUri: Uri): List<android.content.pm.ResolveInfo> {
            val browsableIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            val defaultIntent = Intent(Intent.ACTION_VIEW, targetUri)
            return queryMatches(packageManager, browsableIntent, genericBrowserPackages)
                .ifEmpty { queryMatches(packageManager, defaultIntent, genericBrowserPackages) }
                .ifEmpty {
                    queryMatches(packageManager, defaultIntent, genericBrowserPackages, matchDefaultOnly = false)
                }
        }

        var matches: List<android.content.pm.ResolveInfo> = emptyList()
        var effectiveUri = uri

        for (candHost in candidateHosts) {
            val candUri = uri.buildUpon().authority(candHost).build()
            val found = queryActivities(candUri)
            if (found.isNotEmpty()) {
                matches = found
                effectiveUri = candUri
                break
            }
        }

        if (matches.isNotEmpty()) {
            val chosen = matches.first()
            val targetIntent = Intent(Intent.ACTION_VIEW, effectiveUri).apply {
                setPackage(chosen.activityInfo.packageName)
            }

            return ExternalAppResolution.Offer(
                prompt = promptFor(
                    match = chosen,
                    packageManager = packageManager,
                    tabId = tabId,
                    intentUri = targetIntent.toUri(Intent.URI_INTENT_SCHEME),
                    domain = host
                ),
                isCustomScheme = false
            )
        }

        // Check curated KNOWN_DOMAIN_APPS registry for installed native apps that may only register deep link paths
        val known = KnownDomainApps.KNOWN_DOMAIN_APPS[canonicalDomain] ?: KnownDomainApps.KNOWN_DOMAIN_APPS[host]
        if (known != null) {
            for (pkg in known.packageNames) {
                if (pkg in genericBrowserPackages) continue
                if (!isPackageInstalled(packageManager, pkg)) continue

                val directIntent = Intent(Intent.ACTION_VIEW, effectiveUri).apply {
                    setPackage(pkg)
                }
                val canHandleDirectly = try {
                    packageManager.queryIntentActivities(directIntent, 0).isNotEmpty()
                } catch (t: Throwable) {
                    false
                }

                val targetIntentUri = if (canHandleDirectly) {
                    directIntent.toUri(Intent.URI_INTENT_SCHEME)
                } else {
                    val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                    launchIntent?.toUri(Intent.URI_INTENT_SCHEME) ?: directIntent.toUri(Intent.URI_INTENT_SCHEME)
                }

                return ExternalAppResolution.Offer(
                    prompt = promptForInstalledPackage(
                        appPackage = pkg,
                        packageManager = packageManager,
                        tabId = tabId,
                        intentUri = targetIntentUri,
                        domain = host,
                        fallbackName = known.displayName
                    ),
                    isCustomScheme = false
                )
            }
        }

        return ExternalAppResolution.NoApp
    }

    fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (e: Exception) {
            pm.getLaunchIntentForPackage(packageName) != null
        }
    }

    fun getApplicationInfoSafe(pm: PackageManager, packageName: String): android.content.pm.ApplicationInfo? {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        } catch (e: Exception) {
            null
        }
    }
}
