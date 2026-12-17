package com.jestk.browser.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * When an address looked up for a failed load is surely gone. The WebView keeps it for 60 s and does
 * not drop it on a network change (measured on WebView 159), so a replaced address fails there too.
 */
internal const val STALE_ADDRESS_MS = 61_000L

/**
 * What decides whether a load reaches the real site: the default network (a VPN is one of its own),
 * whether Android found the internet behind it (a sign-in page holds it back) and the Private DNS host.
 */
data class NetworkPath(
    val networkHandle: Long,
    val isValidated: Boolean,
    val privateDnsServer: String? = null,
)

/** Whether a load that failed on [failed] is worth another try here. Never when [failed] is unknown. */
internal fun NetworkPath.mayFixFailureOn(failed: NetworkPath?): Boolean =
    failed != null && isValidated && this != failed

/** The network in use now, null when there is none. */
internal fun Context.currentNetworkPath(): NetworkPath? {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return null
    // Some Android 11 builds throw a SecurityException from these calls.
    return runCatching {
        val network = manager.activeNetwork ?: return null
        networkPath(network, manager.getNetworkCapabilities(network), manager.getLinkProperties(network))
    }.getOrNull()
}

/** The network in use, now and after every change. */
internal fun Context.networkPaths(): Flow<NetworkPath> = callbackFlow {
    val manager = applicationContext.getSystemService(ConnectivityManager::class.java)
    val callback = object : ConnectivityManager.NetworkCallback() {
        private var capabilities: NetworkCapabilities? = null
        private var links: LinkProperties? = null

        // Android always sends both of the others right after this one.
        override fun onAvailable(network: Network) {
            capabilities = null
            links = null
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            capabilities = networkCapabilities
            send(network)
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            links = linkProperties
            send(network)
        }

        private fun send(network: Network) {
            networkPath(network, capabilities, links)?.let { trySend(it) }
        }
    }
    val isRegistered = runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
    awaitClose { if (isRegistered) manager.unregisterNetworkCallback(callback) }
}.conflate().distinctUntilChanged()

private fun networkPath(network: Network, capabilities: NetworkCapabilities?, links: LinkProperties?): NetworkPath? {
    if (capabilities == null || links == null) return null
    return NetworkPath(
        networkHandle = network.networkHandle,
        isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        privateDnsServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) links.privateDnsServerName else null,
    )
}
