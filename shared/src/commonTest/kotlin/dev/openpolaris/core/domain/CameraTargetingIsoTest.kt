@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for the high-ISO targeting helper (issue #91): preserve
 * imaging ISO, raise to a camera-advertised targeting ISO, capture, and
 * restore on every path. Uses the FakeConnection wire pattern; INFO
 * replies carry the full option list including values above 6400.
 */
class CameraTargetingIsoTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun isoInfo(index: Int) =
        "1&265&2&RD:1;V:$index;R:100,200,400,800,1600,3200,6400,12800,25600,51200,102400;#"
            .toByteArray(Charsets.US_ASCII)

    private fun isoSetOk() = "1&258&2&ret:0;#".toByteArray(Charsets.US_ASCII)

    @Test
    fun `raises captures and restores imaging ISO`() = runTest {
        val conn = FakeConnection()
        // Request sequence: read(265), qualify-read(265), SET(258),
        // readback(265), qualify-read(265), SET(258), readback(265).
        conn.responses += isoInfo(2)      // helper before-read
        conn.responses += isoInfo(2)      // qualify before-read
        conn.responses += isoSetOk()      // SET -> targeting index 9
        conn.responses += isoInfo(9)      // raise readback 51200
        conn.responses += isoInfo(9)      // restore qualify before-read
        conn.responses += isoSetOk()      // SET -> restore index 2
        conn.responses += isoInfo(2)      // restore readback 400
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        var captured = false
        val result = c.captureWithTargetingIso(targetingIsoIndex = 9) {
            captured = true
            true
        }

        assertTrue(captured)
        assertTrue(result.captureSent)
        assertTrue(result.restored)
        assertEquals(2, result.preservedIsoIndex)
        assertEquals(9, result.targetingIsoIndex)
        assertEquals(null, result.error)
        s.disconnect()
    }

    @Test
    fun `capture failure still restores imaging ISO`() = runTest {
        val conn = FakeConnection()
        conn.responses += isoInfo(2)
        conn.responses += isoInfo(2)
        conn.responses += isoSetOk()
        conn.responses += isoInfo(9)
        conn.responses += isoInfo(9)
        conn.responses += isoSetOk()
        conn.responses += isoInfo(2)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.captureWithTargetingIso(targetingIsoIndex = 9) {
            throw IllegalStateException("shutter failed")
        }

        assertFalse(result.captureSent)
        assertTrue(result.restored, "restore must run even when capture throws")
        assertEquals("shutter failed", result.error)
        s.disconnect()
    }

    @Test
    fun `unavailable current ISO refuses without writing`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&265&2&RD:0;V:;R:;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        var captured = false
        val result = c.captureWithTargetingIso(targetingIsoIndex = 9) { captured = true; true }

        assertFalse(captured)
        assertFalse(result.captureSent)
        // Only the INFO read may have been written; no SET 258.
        val extra = conn.written.drop(before).map { String(it, Charsets.US_ASCII) }
        assertTrue(extra.none { it.startsWith("1&258&") }, "no ISO write allowed, got $extra")
        s.disconnect()
    }

    @Test
    fun `targeting index outside camera range is refused`() = runTest {
        val conn = FakeConnection()
        conn.responses += isoInfo(2)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        var captured = false
        val result = c.captureWithTargetingIso(targetingIsoIndex = 99) { captured = true; true }

        assertFalse(captured)
        assertFalse(result.captureSent)
        assertTrue(result.restored, "nothing was raised, so nothing to restore")
        val extra = conn.written.drop(before).map { String(it, Charsets.US_ASCII) }
        assertTrue(extra.none { it.startsWith("1&258&") }, "no ISO write allowed, got $extra")
        s.disconnect()
    }

    @Test
    fun `unverified raise aborts before capture`() = runTest {
        val conn = FakeConnection()
        conn.responses += isoInfo(2) // helper before-read
        conn.responses += isoInfo(2) // qualify before-read
        conn.responses += "1&258&2&ret:-1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += isoInfo(2) // readback still at imaging ISO
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        var captured = false
        val result = c.captureWithTargetingIso(targetingIsoIndex = 9) { captured = true; true }

        assertFalse(captured)
        assertFalse(result.captureSent)
        assertTrue(result.restored, "ISO never left the imaging value")
        s.disconnect()
    }
}
