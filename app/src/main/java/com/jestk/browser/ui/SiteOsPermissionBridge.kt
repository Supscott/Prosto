package com.jestk.browser.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.jestk.browser.domain.model.SiteResource
import com.jestk.browser.ui.viewmodel.SiteOsPermissions

/**
 * Asks Android for the camera, microphone or location on behalf of a page's request. Location is held
 * with either precision: the user may allow only the approximate one.
 * Create it while the Activity is being constructed (a property initializer): the launcher must
 * be registered before the Activity starts.
 */
internal class SiteOsPermissionBridge(private val activity: ComponentActivity) : SiteOsPermissions {
    private var onResult: ((Set<SiteResource>) -> Unit)? = null

    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val callback = onResult ?: return@registerForActivityResult
        onResult = null
        callback(SiteResource.entries.filter { resource -> permissionsOf(resource).any { results[it] == true } }.toSet())
    }

    override fun isHeld(resource: SiteResource): Boolean =
        permissionsOf(resource).any { ContextCompat.checkSelfPermission(activity, it) == PackageManager.PERMISSION_GRANTED }

    override fun request(missing: Set<SiteResource>, onResult: (granted: Set<SiteResource>) -> Unit) {
        this.onResult = onResult
        launcher.launch(missing.flatMap(::permissionsOf).toTypedArray())
    }

    private fun permissionsOf(resource: SiteResource): List<String> = when (resource) {
        SiteResource.CAMERA -> listOf(Manifest.permission.CAMERA)
        SiteResource.MICROPHONE -> listOf(Manifest.permission.RECORD_AUDIO)
        SiteResource.LOCATION -> listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}
