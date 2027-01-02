package com.jestk.browser.ui

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.jestk.browser.engine.download.StorageAccess
import kotlinx.coroutines.CompletableDeferred

// Outlives the Activity: a rotation under the dialog delivers the answer to the new one.
private var pending: CompletableDeferred<Boolean>? = null

/**
 * Asks Android for storage access on behalf of a download.
 * Create it while the Activity is being constructed (a property initializer): the launcher must
 * be registered before the Activity starts.
 */
internal class StorageAccessBridge(activity: ComponentActivity) {
    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        pending?.complete(granted)
        pending = null
    }

    private val ask: suspend () -> Boolean = {
        // Downloads that arrive while the dialog is up share its answer.
        val answer = pending ?: CompletableDeferred<Boolean>().also {
            pending = it
            launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        answer.await()
    }

    fun attach() {
        StorageAccess.requester = ask
    }

    fun detach() {
        if (StorageAccess.requester === ask) StorageAccess.requester = null
    }
}
