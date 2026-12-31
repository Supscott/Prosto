package com.jestk.browser.engine.builder

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityException
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.play.core.integrity.model.StandardIntegrityErrorCode
import com.jestk.browser.BuildConfig
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Google advises a minute for the first preparation; later tokens take a moment. */
private const val TIMEOUT_MS = 60_000L
private const val TAG = "AppProof"

private val lock = Mutex()
private var prepared: StandardIntegrityTokenProvider? = null

/**
 * Google Play's token for the request with [requestHash], which the server has Google read. Null when
 * Play gives none: the server then decides.
 */
internal suspend fun appProof(context: Context, requestHash: String): String? {
    if (BuildConfig.CLOUD_PROJECT_NUMBER == 0L) return null
    return withTimeoutOrNull(TIMEOUT_MS) {
        try {
            try {
                provider(context).tokenFor(requestHash)
            } catch (e: StandardIntegrityException) {
                if (e.errorCode != StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID) throw e
                lock.withLock { prepared = null }
                provider(context).tokenFor(requestHash)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Google Play gave no token: ${e.message}")
            null
        }
    }
}

private suspend fun provider(context: Context): StandardIntegrityTokenProvider =
    lock.withLock {
        prepared
            ?: IntegrityManagerFactory.createStandard(context.applicationContext)
                .prepareIntegrityToken(PrepareIntegrityTokenRequest.builder().setCloudProjectNumber(BuildConfig.CLOUD_PROJECT_NUMBER).build())
                .result()
                .also { prepared = it }
    }

private suspend fun StandardIntegrityTokenProvider.tokenFor(requestHash: String): String =
    request(StandardIntegrityTokenRequest.builder().setRequestHash(requestHash).build()).result().token()

private suspend fun <T> Task<T>.result(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resumeWithException(it) }
    }
