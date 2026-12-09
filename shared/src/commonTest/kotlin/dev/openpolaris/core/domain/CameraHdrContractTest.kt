@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for the HDR workflow (280, subtype 2), derived from the
 * Benro Connect APK `PolarisOrderCommunication.SP_HDR_*` and
 * `parseSP_HDR` (issue #84). Pins exact wire payloads — note `isp:` precedes
 * the opaque parameter string in step 1 — ret-gated acceptance, and
 * pre-send validation.
 */
class CameraHdrContractTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun lastWire(conn: FakeConnection) = String(conn.written.last(), Charsets.US_ASCII)

    @Test
    fun `start puts isp before opaque parameters`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&280&2&step:1;ret:0;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&280&2&step:1;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.hdrStart("num:3;", isp = true).accepted)
        assertEquals("1&280&2&step:1;isp:1;num:3;#", lastWire(conn))
        assertTrue(c.hdrStart("num:3;", isp = false).accepted)
        assertEquals("1&280&2&step:1;isp:0;num:3;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `blank parameters are rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        val result = c.hdrStart("  ", isp = true)

        assertFalse(result.sent)
        assertFalse(result.accepted)
        assertEquals(before, conn.written.size, "invalid input must not reach the wire")
        s.disconnect()
    }

    @Test
    fun `end complete and cancel send steps 2 to 4`() = runTest {
        val conn = FakeConnection()
        repeat(3) { conn.responses += "1&280&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.hdrEnd().accepted)
        assertEquals("1&280&2&step:2;#", lastWire(conn))
        assertTrue(c.hdrComplete().accepted)
        assertEquals("1&280&2&step:3;#", lastWire(conn))
        assertTrue(c.hdrCancel().accepted)
        assertEquals("1&280&2&step:4;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `negative and missing ret are not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&280&2&step:2;ret:-1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&280&2&step:2;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val neg = c.hdrEnd()
        assertFalse(neg.accepted)
        assertEquals(-1, neg.ret)
        val missing = c.hdrEnd()
        assertFalse(missing.accepted, "a reply without ret must not display as success")
        s.disconnect()
    }

    @Test
    fun `state is parsed from reply`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&280&2&step:1;ret:0;state:1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.hdrStart("num:3;", isp = false)

        assertTrue(result.accepted)
        assertEquals("1", result.state)
        s.disconnect()
    }
}
