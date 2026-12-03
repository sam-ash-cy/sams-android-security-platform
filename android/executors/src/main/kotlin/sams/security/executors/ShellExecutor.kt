package sams.security.executors

import sams.security.core.ShellAllowlist
import sams.security.core.ShellOutput
import sams.security.core.ShellRunner
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Tier `shizuku` executor (ADR 0006, 0010). [spawn] starts a process from an argv array (Shizuku's
 * remote process in the app); it never receives a shell string. Every argv is re-checked against
 * the allowlist and the deny list here, right before it runs, whoever built it.
 */
class ShellExecutor(
    private val spawn: (List<String>) -> Process,
    private val timeoutMs: Long = 15_000,
    private val settleMs: Long = 300,
) : ShellRunner {
    override fun run(argv: List<String>): ShellOutput {
        val invocation = ShellAllowlist.parse(argv)
        val process = spawn(argv)
        val workers = Executors.newFixedThreadPool(3) { r -> Thread(r).apply { isDaemon = true } }
        try {
            process.outputStream.close()
            // Both streams drain on their own threads, so a process that never closes stdout still times out.
            val out = workers.submit(Callable { process.inputStream.readCapped() })
            val err = workers.submit(Callable { process.errorStream.readCapped() })
            // Not Process.waitFor(timeout): its default polls exitValue() expecting IllegalThreadStateException,
            // and Shizuku's remote process throws IllegalArgumentException instead. Block on a worker instead.
            val exit = workers.submit(Callable { process.waitFor() })
            try {
                exit.get(timeoutMs, TimeUnit.MILLISECONDS)
            } catch (_: TimeoutException) {
                return ShellOutput(-1, "", "Timed out")
            }
            val stdout = out.get(READ_GRACE_MS, TimeUnit.MILLISECONDS)
            val stderr = err.get(READ_GRACE_MS, TimeUnit.MILLISECONDS)
            // Let listeners that undo a change (One UI) act before the read-back, as for settings.
            if (ShellAllowlist.isWrite(invocation) && settleMs > 0) Thread.sleep(settleMs)
            return ShellOutput(exit.get(), stdout, stderr)
        } finally {
            process.destroy()
            workers.shutdownNow()
        }
    }

    private fun java.io.InputStream.readCapped(): String = use { s ->
        // `dumpsys package` can be large; the parsers only need the start of it.
        val buf = ByteArray(MAX_OUTPUT)
        var n = 0
        while (n < MAX_OUTPUT) {
            val r = s.read(buf, n, MAX_OUTPUT - n)
            if (r < 0) break
            n += r
        }
        val sink = ByteArray(8192)
        while (s.read(sink) >= 0) { /* drain so the process can exit */ }
        String(buf, 0, n, Charsets.UTF_8)
    }

    private companion object {
        const val MAX_OUTPUT = 512 * 1024
        const val READ_GRACE_MS = 2_000L
    }
}
