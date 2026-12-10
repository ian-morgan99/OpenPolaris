package dev.openpolaris.core.domain

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Contract tests for [AppLog] (issue #57): level filtering, ring-buffer
 * retention, and bounded export for diagnostic bundles.
 */
class AppLogTest {

    @BeforeTest
    fun setUp() {
        AppLog.clear()
        AppLog.minLevel = AppLog.Level.DEBUG
    }

    @AfterTest
    fun tearDown() {
        AppLog.clear()
        AppLog.minLevel = AppLog.Level.INFO
    }

    @Test
    fun entriesBelowMinLevelAreDropped() {
        AppLog.minLevel = AppLog.Level.WARN
        AppLog.info("test", "hidden")
        AppLog.warn("test", "shown")

        val snap = AppLog.snapshot()
        assertEquals(1, snap.size)
        assertEquals("shown", snap[0].message)
        assertEquals(AppLog.Level.WARN, snap[0].level)
    }

    @Test
    fun ringBufferDropsOldestBeyondCapacity() {
        repeat(AppLog.MAX_ENTRIES + 5) { AppLog.info("test", "m$it") }

        val snap = AppLog.snapshot()
        assertEquals(AppLog.MAX_ENTRIES, snap.size)
        assertEquals("m5", snap.first().message)
        assertEquals("m${AppLog.MAX_ENTRIES + 4}", snap.last().message)
    }

    @Test
    fun exportRespectsByteBudgetAndKeepsNewest() {
        repeat(50) { AppLog.info("test", "entry-$it-" + "x".repeat(40)) }

        val text = AppLog.exportText(maxBytes = 512)

        assertTrue(text.encodeToByteArray().size <= 512 + 128, "export must stay near budget")
        assertTrue(text.contains("entry-49"), "newest entry must be kept")
        assertTrue(!text.contains("entry-0-"), "oldest entries must be dropped first")
    }

    @Test
    fun renderIncludesLevelTagAndMessage() {
        AppLog.error("bridge", "link down")

        val rendered = AppLog.snapshot().single().render()
        assertTrue(rendered.contains("[ERROR][bridge] link down"), "got: $rendered")
    }

    @Test
    fun clearEmptiesBuffer() {
        AppLog.info("test", "x")
        AppLog.clear()
        assertTrue(AppLog.snapshot().isEmpty())
        assertEquals("", AppLog.exportText())
    }
}
