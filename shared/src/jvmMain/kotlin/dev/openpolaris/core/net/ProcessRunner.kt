package dev.openpolaris.core.net

/**
 * Test seam for shelling out to host binaries (`ip`, `nmcli`, `bluetoothctl`).
 *
 * Both `WifiBridge` and `BluetoothProbe` must be unit-testable without root or
 * a Wi-Fi / Bluetooth adapter. Every command they execute is routed through a
 * `ProcessRunner`, so a test can supply a fake that returns canned stdout and
 * exit codes.
 */
fun interface ProcessRunner {
    /** `args[0]` is the executable; stdout is captured and returned; non-zero exit throws. */
    fun run(args: List<String>): String

    fun scanAndConnect(address: String): Boolean = false
}

class BridgeException(
    val command: String,
    val exitCode: Int,
    stderr: String,
    cause: Throwable? = null,
) : RuntimeException("$command exited $exitCode: $stderr", cause)

/** Default implementation: forks a real [ProcessBuilder] and waits for it. */
object SystemProcessRunner : ProcessRunner {
    // BlueZ can discard an unpaired device as soon as its scanner exits.
    // Keep discovery and connect in one client. Never pair or write GATT.
    override fun scanAndConnect(address: String): Boolean {
        require(Regex("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}").matches(address))
        val process = ProcessBuilder("bluetoothctl").redirectErrorStream(true).start()
        val seen = java.util.concurrent.atomic.AtomicBoolean()
        try {
            val reader = kotlin.concurrent.thread(isDaemon = true) {
                try {
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { if (wakeObserved(it, address)) seen.set(true) }
                    }
                } catch (_: java.io.IOException) {
                    // Process terminated while reading.
                }
            }
            val input = process.outputStream.bufferedWriter()
            fun command(text: String) {
                input.write(text + "\n")
                input.flush()
            }
            try {
                command("scan on")
                if (!process.waitFor(12, java.util.concurrent.TimeUnit.SECONDS)) {
                    command("connect $address")
                    if (!process.waitFor(14, java.util.concurrent.TimeUnit.SECONDS)) {
                        command("quit")
                        process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)
                    }
                }
            } catch (e: java.io.IOException) {
                if (process.isAlive) throw e
            }
            reader.join(1000)
            return seen.get()
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    internal fun wakeObserved(line: String, address: String): Boolean =
        line.contains("Device $address ", ignoreCase = true) &&
            (line.contains("Connected: yes") || line.contains("ServicesResolved: yes"))

    override fun run(args: List<String>): String {
        require(args.isNotEmpty()) { "ProcessRunner.run requires at least the executable name" }
        val cmd = args[0]
        val escalated = escalateIfNeeded(args)
        val pb = ProcessBuilder(escalated).redirectErrorStream(false)
        val proc = try {
            pb.start()
        } catch (t: Throwable) {
            throw BridgeException("Failed to start $cmd", -1, t.message ?: "", t)
        }
        val err = proc.errorStream.bufferedReader(Charsets.UTF_8).readText()
        val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val code = proc.waitFor()
        if (code != 0) {
            proc.destroyForcibly()
            throw BridgeException(cmd, code, err.ifBlank { out })
        }
        return out
    }

    /**
     * `ip rule add/del` and `ip route add/del` need `CAP_NET_ADMIN`, which the
     * desktop app does not run with. Escalate only those two mutating
     * subcommands via non-interactive `sudo -n`; a passwordless-sudo rule for
     * exactly these `ip` invocations is installed by
     * `scripts/install-network-sudoers-rule.sh`. Read-only `show` calls and
     * every other binary (`nmcli`, `bluetoothctl`) run unprivileged as before.
     */
    private fun escalateIfNeeded(args: List<String>): List<String> {
        val needsRoot = args.getOrNull(0) == "ip" &&
            args.getOrNull(1) in setOf("rule", "route") &&
            args.getOrNull(2) in setOf("add", "del")
        return if (needsRoot) listOf("sudo", "-n") + args else args
    }
}
