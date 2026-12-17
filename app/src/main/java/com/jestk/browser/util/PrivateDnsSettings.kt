package com.jestk.browser.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log

/**
 * The system screen that holds Private DNS (PRO-559). Android opens its dialog to no app, only the
 * network settings around it.
 */
object PrivateDnsSettings {
    private const val TAG = "PrivateDnsSettings"

    // Not public API: AOSP Settings scrolls to the row with this key and highlights it, others ignore it.
    private const val EXTRA_ARGS = ":settings:show_fragment_args"
    private const val EXTRA_ROW = ":settings:fragment_args_key"
    private const val PRIVATE_DNS_ROW = "private_dns_settings"

    fun open(context: Context) {
        for (intent in intents()) {
            try {
                context.startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                Log.d(TAG, "No screen for ${intent.action}", e)
            } catch (e: SecurityException) {
                Log.d(TAG, "Screen for ${intent.action} is not open to apps", e)
            }
        }
    }

    /** Best first. */
    internal fun intents(): List<Intent> = listOf(
        Intent(Settings.ACTION_WIRELESS_SETTINGS)
            .putExtra(EXTRA_ROW, PRIVATE_DNS_ROW)
            .putExtra(EXTRA_ARGS, Bundle().apply { putString(EXTRA_ROW, PRIVATE_DNS_ROW) }),
        Intent(Settings.ACTION_SETTINGS),
    )
}
