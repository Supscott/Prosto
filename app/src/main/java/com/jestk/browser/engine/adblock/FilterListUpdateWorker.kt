package com.jestk.browser.engine.adblock

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.jestk.browser.engine.AdBlockerEngine
import java.util.concurrent.TimeUnit

/**
 * Refreshes the filter lists and swaps the engines; see [FilterListController.refresh]. With
 * [KEY_STALE_ONLY] only the lists that are days old ([FilterListController.refreshStale]).
 */
class FilterListUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val controller = FilterListServices.controller(applicationContext)
        if (inputData.getBoolean(KEY_STALE_ONLY, false)) {
            // It may run on mobile data, so no retry: the next period is a day away, the unmetered job retries.
            controller.refreshStale()
            return Result.success()
        }
        return when (controller.refreshOutcome()) {
            RefreshOutcome.OK -> Result.success()
            // A list or engine that does not fit the heap does not fit it on the next try either (APP-591).
            RefreshOutcome.OUT_OF_MEMORY -> Result.failure()
            RefreshOutcome.FAILED -> if (runAttemptCount >= MAX_ATTEMPTS) Result.success() else Result.retry()
        }
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
        const val KEY_STALE_ONLY = "stale_only"
    }
}

/** Process-wide access to the single [FilterListController] (tests inject their own). */
internal object FilterListServices {
    @Volatile
    var override: FilterListController? = null

    @Volatile
    private var instance: FilterListController? = null

    fun controller(context: Context): FilterListController =
        override ?: instance ?: synchronized(this) {
            instance ?: FilterListController.create(context) { AdBlockerEngine.engineStore }
                .also { instance = it }
        }

    /** App start: lets the engine load the downloaded lists and schedules the periodic refresh. */
    fun install(context: Context) {
        controller(context).attach(AdBlockerEngine.engineStore)
        FilterListScheduler.schedulePeriodic(context)
    }
}

/** WorkManager entry points: the daily refreshes and the settings "Update now" button. */
internal object FilterListScheduler {
    const val PERIODIC = "adblock-filter-lists-periodic"
    const val PERIODIC_STALE = "adblock-filter-lists-periodic-stale"
    private const val NOW = "adblock-filter-lists-now"
    private const val MISSING = "adblock-filter-lists-missing"
    private const val PERIOD_HOURS = 24L

    /**
     * Two jobs, both about daily and with the battery not low: all lists on an unmetered network, and on
     * any network only the lists that are days old, for a phone that sees no Wi-Fi. The second starts a day
     * late, so that a new install gets its first lists over Wi-Fi if there is one. Keeps scheduled jobs.
     */
    fun schedulePeriodic(context: Context) {
        val daily = periodic(NetworkType.UNMETERED)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.HOURS)
            .build()
        val stale = periodic(NetworkType.CONNECTED)
            .setInputData(workDataOf(FilterListUpdateWorker.KEY_STALE_ONLY to true))
            .setInitialDelay(PERIOD_HOURS, TimeUnit.HOURS)
            .build()
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, daily)
        workManager.enqueueUniquePeriodicWork(PERIODIC_STALE, ExistingPeriodicWorkPolicy.KEEP, stale)
    }

    private fun periodic(network: NetworkType) =
        PeriodicWorkRequestBuilder<FilterListUpdateWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).setRequiresBatteryNotLow(true).build())

    /** Drops the queued or running "now" refresh (the Strict download's close button). */
    fun cancelNow(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NOW)
    }

    /** Downloads what is missing or days old now, on any network: the lists of the phone's language after an install. */
    fun downloadMissing(context: Context) {
        val request = OneTimeWorkRequestBuilder<FilterListUpdateWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(FilterListUpdateWorker.KEY_STALE_ONLY to true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(MISSING, ExistingWorkPolicy.KEEP, request)
    }

    /** One refresh now on any network (settings button, first Strict download, a language pack turned on). */
    fun updateNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<FilterListUpdateWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }
}
