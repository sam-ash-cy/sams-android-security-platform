package sams.security.privilege

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

/** Where the user is in Shizuku setup (ADR 0006). */
enum class ShizukuState {
    NOT_INSTALLED,
    NOT_RUNNING,
    /** Shizuku older than v11, which has no per-app permission. */
    UNSUPPORTED,
    PERMISSION_NEEDED,
    /** The user chose "Deny" and Android won't ask again; they must allow it in the Shizuku app. */
    PERMISSION_DENIED,
    READY,
}

/**
 * The only place that talks to Shizuku. Everything outside `:android:privilege` sees [ShizukuState]
 * and [newProcess], so replacing Shizuku later touches this file only.
 */
class ShizukuAccess(private val context: Context) {
    private val _state = MutableStateFlow(ShizukuState.NOT_RUNNING)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val onBinder = Shizuku.OnBinderReceivedListener { refresh() }
    private val onBinderDead = Shizuku.OnBinderDeadListener { refresh() }
    private val onResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    /** Starts listening for Shizuku starting, stopping and permission answers. Call once. */
    fun start() {
        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onBinderDead)
        Shizuku.addRequestPermissionResultListener(onResult)
        refresh()
    }

    fun refresh(): ShizukuState = compute().also { _state.value = it }

    fun isReady(): Boolean = refresh() == ShizukuState.READY

    /** Shows Shizuku's own permission dialog. Does nothing unless the state is [ShizukuState.PERMISSION_NEEDED]. */
    fun requestPermission() {
        if (refresh() == ShizukuState.PERMISSION_NEEDED) Shizuku.requestPermission(REQUEST_CODE)
    }

    /** Opens the Shizuku app, or null when it isn't installed. The manifest's <queries> makes it visible. */
    fun openAppIntent(): Intent? = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)

    /**
     * Where to install or update Shizuku: the store app, then its GitHub releases in a browser. Another app
     * does the download, so this app still needs no internet permission (ADR 0010).
     */
    fun getAppIntents(): List<Intent> = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$SHIZUKU_PACKAGE")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases")),
    ).onEach { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    /**
     * Starts [argv] as the shell user. No shell parses it: each element is one argument. Callers must
     * pass only argv built by `ShellAllowlist.argv` (the executor re-checks it).
     *
     * Shizuku-API 13 made `newProcess` private in favour of UserService; we call it by reflection
     * because a UserService would add a second process and AIDL for the same argv-only call (ADR 0006).
     */
    fun newProcess(argv: List<String>): Process {
        check(isReady()) { "Shizuku isn't ready" }
        val method = newProcessMethod ?: error("This Shizuku version can't run commands for this app")
        return method.invoke(null, argv.toTypedArray(), null, null) as Process
    }

    private fun compute(): ShizukuState {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return if (installed()) ShizukuState.NOT_RUNNING else ShizukuState.NOT_INSTALLED
        return runCatching {
            when {
                Shizuku.isPreV11() -> ShizukuState.UNSUPPORTED
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
                Shizuku.shouldShowRequestPermissionRationale() -> ShizukuState.PERMISSION_DENIED
                else -> ShizukuState.PERMISSION_NEEDED
            }
        }.getOrDefault(ShizukuState.NOT_RUNNING)
    }

    private fun installed(): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val REQUEST_CODE = 0x5A1
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }

    /** Looked up on first use, not at class load, so a missing method can't crash app startup. */
    private val newProcessMethod by lazy {
        runCatching {
            Shizuku::class.java
                .getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
                .apply { isAccessible = true }
        }.getOrNull()
    }
}
