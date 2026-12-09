@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for the focus-stack workflow (270, subtype 2), derived
 * from the Benro Connect APK `PolarisOrderCommunication.SP_FOCUS_STACK_*`
 * and `parseSP_FOCUS_STACK` (issue #83). Pins exact wire payloads for
 * steps 1–10, ret-gated acceptance, and pre-send validation.
 */
class CameraFocusStackContractTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun lastWire(conn: FakeConnection) = String(conn.written.last(), Charsets.US_ASCII)

    @Test
    fun `mf set start and end send steps 1 and 2`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&270&2&step:1;ret:0;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&270&2&step:2;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.focusStackMfSetStart().accepted)
        assertEquals("1&270&2&step:1;#", lastWire(conn))
        assertTrue(c.focusStackMfSetEnd().accepted)
        assertEquals("1&270&2&step:2;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `start appends isp flag to opaque parameters`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&270&2&step:3;ret:0;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&270&2&step:3;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.focusStackStart("num:5;", isp = true).accepted)
        assertEquals("1&270&2&step:3;num:5;isp:1;#", lastWire(conn))
        assertTrue(c.focusStackStart("num:5;", isp = false).accepted)
        assertEquals("1&270&2&step:3;num:5;isp:0;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `blank parameters are rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        assertFalse(c.focusStackStart(" ", isp = true).sent)
        assertFalse(c.focusStackStartPreview("").sent)
        assertEquals(before, conn.written.size, "invalid input must not reach the wire")
        s.disconnect()
    }

    @Test
    fun `stop completion cancel and running info send steps 4 to 7`() = runTest {
        val conn = FakeConnection()
        repeat(4) { conn.responses += "1&270&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.focusStackStop().accepted)
        assertEquals("1&270&2&step:4;#", lastWire(conn))
        assertTrue(c.focusStackCompletion().accepted)
        assertEquals("1&270&2&step:5;#", lastWire(conn))
        assertTrue(c.focusStackCancel().accepted)
        assertEquals("1&270&2&step:6;#", lastWire(conn))
        assertTrue(c.focusStackRunningInfo().accepted)
        assertEquals("1&270&2&step:7;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `preview steps send 8 9 and 10`() = runTest {
        val conn = FakeConnection()
        repeat(3) { conn.responses += "1&270&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.focusStackStartPreview("num:3;").accepted)
        assertEquals("1&270&2&step:8;num:3;#", lastWire(conn))
        assertTrue(c.focusStackPreviewEnd().accepted)
        assertEquals("1&270&2&step:9;#", lastWire(conn))
        assertTrue(c.focusStackPreviewCancel().accepted)
        assertEquals("1&270&2&step:10;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `negative and missing ret are not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&270&2&step:4;ret:-1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&270&2&step:4;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val neg = c.focusStackStop()
        assertFalse(neg.accepted)
        assertEquals(-1, neg.ret)
        val missing = c.focusStackStop()
        assertFalse(missing.accepted, "a reply without ret must not display as success")
        s.disconnect()
    }

    @Test
    fun `state is parsed from reply`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&270&2&step:7;ret:0;state:2;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.focusStackRunningInfo()

        assertTrue(result.accepted)
        assertEquals("2", result.state)
        s.disconnect()
    }
}
