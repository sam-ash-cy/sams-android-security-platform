package sams.security.app.data

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import sams.security.core.BackgroundChecks
import sams.security.store.LogEntry
import sams.security.store.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Small app-internal flags: first-run Setup, the last build seen, and what background checks saw. */
class AppPrefs(private val appContext: Context, private val scope: CoroutineScope, private val log: AppLogger) {
    private val prefs by lazy { appContext.getSharedPreferences("app", Context.MODE_PRIVATE) }

    /**
     * Stores this build's fingerprint and logs the first start after an OS update. The audit runs on every
     * start anyway; the log entry gives a reset setting context. Confirmations compare fingerprints themselves.
     */
    fun noteOsUpdate() {
        val last = prefs.getString(BUILD_FINGERPRINT, null)
        if (last == Build.FINGERPRINT) return
        prefs.edit().putString(BUILD_FINGERPRINT, Build.FINGERPRINT).apply()
        if (last != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { log.events.add(LogEntry(System.currentTimeMillis(), LogLevel.INFO, OS_UPDATED, "Settings were checked again. Confirm Settings-only items again.")) }
            }
        }
    }

    /** What earlier background checks saw (ADR 0018); app-internal prefs, like the rest of [prefs]. */
    fun backgroundSeen(): BackgroundChecks.Seen = BackgroundChecks.Seen(
        lastDriftAt = prefs.getLong(BG_LAST_DRIFT_AT, 0L),
        shizukuWasReady = prefs.getBoolean(BG_SHIZUKU_WAS_READY, false),
        patchReported = prefs.getString(BG_PATCH_REPORTED, null),
    )

    fun saveBackgroundSeen(seen: BackgroundChecks.Seen) {
        prefs.edit {
            putLong(BG_LAST_DRIFT_AT, seen.lastDriftAt)
            putBoolean(BG_SHIZUKU_WAS_READY, seen.shizukuWasReady)
            putString(BG_PATCH_REPORTED, seen.patchReported)
        }
    }

    /**
     * True once the user has made a choice on the first-run Setup page. Set on a choice, never when the
     * page opens, so backing out by accident offers Setup again on the next launch.
     */
    val setupOffered: Boolean get() = prefs.getBoolean(SETUP_OFFERED, false)

    fun markSetupOffered() {
        prefs.edit().putBoolean(SETUP_OFFERED, true).apply()
    }

    private companion object {
        // Key name is stable: it predates this class and existing installs already hold it.
        const val SETUP_OFFERED = "setup_offered"
        const val BUILD_FINGERPRINT = "build_fingerprint"
        const val OS_UPDATED = "Android was updated"
        const val BG_LAST_DRIFT_AT = "bg_last_drift_at"
        const val BG_SHIZUKU_WAS_READY = "bg_shizuku_was_ready"
        const val BG_PATCH_REPORTED = "bg_patch_reported"
    }
}
