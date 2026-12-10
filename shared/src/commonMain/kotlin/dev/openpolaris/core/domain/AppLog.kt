package dev.openpolaris.core.domain

/**
 * Structured application logging (issue #57).
 *
 * [ProtocolTrace] covers raw wire bytes; this facility covers lifecycle
 * and decision logging — bridge state transitions, wake/reconnect
 * attempts, firmware delivery, camera command outcomes — so an
 * app-vs-firmware-vs-camera failure can be attributed from the app side
 * alone.
 *
 * Design constraints:
 *  - stdlib-only, no new dependency (issue #57 acceptance);
 *  - commonMain so desktop/Android/CLI share one implementation;
 *  - every line is retained in a bounded in-memory ring buffer so a
 *    "save diagnostic log" action can export the last N KB without a
 *    platform file sink;
 *  - output goes to stdout (`println`), which lands in the desktop log
 *    file and Android logcat via the platform stdout bridge — the same
 *    route [ProtocolTrace] uses.
 *
 * Levels: DEBUG < INFO < WARN < ERROR. The minimum level defaults to
 * INFO and can be raised/lowered at runtime (tests, support sessions).
 */
object AppLog {

    enum class Level { DEBUG, INFO, WARN, ERROR }

    data class Entry(
        val level: Level,
        val tag: String,
        val message: String,
        val epochMs: Long,
    ) {
        fun render(): String = "[$epochMs][${level.name}][$tag] $message"
    }

    /** Maximum retained entries; oldest are dropped beyond this. */
    const val MAX_ENTRIES = 2_000

    @Volatile
    var minLevel: Level = Level.INFO

    private val lock = Any()
    private val entries = ArrayDeque<Entry>()

    fun log(level: Level, tag: String, message: String) {
        if (level.ordinal < minLevel.ordinal) return
        val entry = Entry(level, tag, message, SystemMillis.now())
        synchronized(lock) {
            entries.addLast(entry)
            while (entries.size > MAX_ENTRIES) entries.removeFirst()
        }
        println(entry.render())
    }

    fun debug(tag: String, message: String) = log(Level.DEBUG, tag, message)
    fun info(tag: String, message: String) = log(Level.INFO, tag, message)
    fun warn(tag: String, message: String) = log(Level.WARN, tag, message)
    fun error(tag: String, message: String) = log(Level.ERROR, tag, message)

    /** Snapshot of retained entries, oldest first. */
    fun snapshot(): List<Entry> = synchronized(lock) { entries.toList() }

    /**
     * Renders the retained log for export, keeping the most recent
     * entries that fit within [maxBytes] (UTF-8 byte budget). Always
     * keeps at least the newest entry.
     */
    fun exportText(maxBytes: Int = 64 * 1024): String {
        val all = snapshot()
        val lines = ArrayDeque<String>()
        var bytes = 0
        for (entry in all.asReversed()) {
            val line = entry.render()
            val cost = line.encodeToByteArray().size + 1
            if (lines.isNotEmpty() && bytes + cost > maxBytes) break
            lines.addFirst(line)
            bytes += cost
        }
        return lines.joinToString("\n")
    }

    /** Test/support seam: drop all retained entries. */
    fun clear() {
        synchronized(lock) { entries.clear() }
    }
}
