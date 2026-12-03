package sams.security.app.work

import sams.security.app.R
import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import sams.security.app.SecurityApplication
import sams.security.core.AppSettings
import sams.security.core.BackgroundChecks
import sams.security.privilege.ShizukuState
import sams.security.store.ChangeManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * The opt-in background check (ADR 0018): reads the settings this app changed, logs any changed back, and
 * posts the notifications the user turned on. Reads only; it never writes a setting.
 */
class BackgroundCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as SecurityApplication).container
        // Shizuku's binder arrives a moment after the process starts; without this wait it would look stopped.
        container.shizuku.refresh()
        val shizukuReady = withTimeoutOrNull(SHIZUKU_WAIT_MS) { container.shizuku.state.first { it == ShizukuState.READY } } != null
        runCatching { container.changes.checkDrift() }
        val unknown = applicationContext.getString(R.string.background_check_unknown_setting)
        val drift = container.log.events.entries()
            .filter { it.title == ChangeManager.DRIFT_TITLE }
            .map { e -> e.atEpochMs to (e.controlId?.let { id -> container.catalogue[id.substringBefore('@')]?.title ?: id } ?: unknown) }
        val s = container.settings
        val notify = buildSet {
            if (s.isOn(AppSettings.NOTIFY_DRIFT)) add(BackgroundChecks.Kind.DRIFT)
            if (s.isOn(AppSettings.NOTIFY_SHIZUKU)) add(BackgroundChecks.Kind.SHIZUKU_STOPPED)
            if (s.isOn(AppSettings.NOTIFY_OLD_PATCH)) add(BackgroundChecks.Kind.OLD_PATCH)
        }
        val outcome = BackgroundChecks.check(
            container.prefs.backgroundSeen(), notify, drift, shizukuReady, Build.VERSION.SECURITY_PATCH,
            TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis()),
        )
        container.prefs.saveBackgroundSeen(outcome.seen)
        outcome.alerts.forEach { Notifier.post(applicationContext, it, container.brand.appName) }
        return Result.success()
    }

    companion object {
        private const val NAME = "background-check"
        private const val SHIZUKU_WAIT_MS = 5_000L

        /** Schedules or cancels the check to match Settings. Battery not low; no network constraint (no INTERNET). */
        fun sync(context: Context, enabled: Boolean, everyHours: Long) {
            val work = WorkManager.getInstance(context)
            if (!enabled) {
                work.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<BackgroundCheckWorker>(everyHours, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
