package sams.security.executors

import sams.security.core.DeniedException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ShellExecutorTest {
    /** A stream that never reaches EOF, like a wedged command that keeps stdout open. */
    private class OpenStream : InputStream() {
        override fun read(): Int { Thread.sleep(60_000); return -1 }
    }

    private class FakeProcess(out: String, err: String = "", private val exit: Int = 0, private val hangs: Boolean = false) : Process() {
        private val stdout: InputStream = if (hangs) OpenStream() else ByteArrayInputStream(out.toByteArray())
        private val stderr = ByteArrayInputStream(err.toByteArray())
        var destroyed = false
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = stdout
        override fun getErrorStream(): InputStream = stderr
        override fun waitFor(): Int { if (hangs) Thread.sleep(60_000); return exit }
        // Like ShizukuRemoteProcess: these throw IllegalArgumentException, so the executor must not use them.
        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean = throw IllegalArgumentException("process hasn't exited")
        override fun exitValue(): Int = throw IllegalArgumentException("process hasn't exited")
        override fun destroy() { destroyed = true }
    }

    private val spawned = mutableListOf<List<String>>()
    private fun executor(p: FakeProcess) = ShellExecutor({ spawned += it; p }, timeoutMs = 50, settleMs = 0)

    @Test fun runsAllowlistedArgvAsIs() {
        val p = FakeProcess("package:com.example.app uid:10123\n")
        val out = executor(p).run(listOf("pm", "list", "packages", "-U", "--user", "0", "com.example.app"))
        assertEquals(0, out.exitCode)
        assertEquals("package:com.example.app uid:10123\n", out.stdout)
        assertEquals(listOf(listOf("pm", "list", "packages", "-U", "--user", "0", "com.example.app")), spawned)
        assertTrue(p.destroyed)
    }

    @Test fun reportsStderrAndExitCode() {
        val out = executor(FakeProcess("", "Error: unknown package", exit = 1)).run(listOf("pm", "enable", "--user", "0", "com.example.app"))
        assertEquals(1, out.exitCode)
        assertEquals("Error: unknown package", out.stderr)
    }

    @Test fun neverSpawnsAnythingOffTheAllowlist() {
        listOf(
            listOf("sh", "-c", "pm disable-user com.android.systemui"),
            listOf("pm", "disable-user", "--user", "0", "com.android.systemui"),
            listOf("pm", "disable-user", "--user", "0", "com.google.android.gms"),
            listOf("cmd", "appops", "set", "com.google.android.gms", "CAMERA", "ignore"),
            listOf("pm", "revoke", "com.example.app", "android.permission.CAMERA; reboot"),
            listOf("pm", "grant", "com.example.app", "android.permission.BIND_ACCESSIBILITY_SERVICE"),
            listOf("settings", "put", "global", "adb_enabled", "0"),
        ).forEach { argv ->
            try {
                executor(FakeProcess("")).run(argv)
                fail("ran $argv")
            } catch (_: DeniedException) {
            }
        }
        assertTrue(spawned.isEmpty())
    }

    @Test fun timesOut() {
        val p = FakeProcess("", hangs = true)
        val out = executor(p).run(listOf("cmd", "netpolicy", "list", "restrict-background-blacklist"))
        assertEquals(-1, out.exitCode)
        assertTrue(p.destroyed)
    }
}
