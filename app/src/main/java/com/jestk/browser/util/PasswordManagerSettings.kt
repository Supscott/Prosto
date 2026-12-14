package com.jestk.browser.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

/**
 * The system screen where the phone's password manager is chosen (PRO-495). Prosto is not one: the
 * autofill service fills and saves passwords in its pages.
 */
object PasswordManagerSettings {
    private const val TAG = "PasswordManagerSettings"

    fun open(context: Context) {
        for (intent in intents(context)) {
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

    /** Best first. Both pickers insist on a package; one that is no manager makes them show the list. */
    internal fun intents(context: Context): List<Intent> {
        val self = Uri.parse("package:${context.packageName}")
        return buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                add(Intent(Settings.ACTION_CREDENTIAL_PROVIDER, self))
            }
            add(Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, self))
            add(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
