@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for sun-shot (277) and PLC/precompile (283), derived from
 * the Benro Connect APK `SP_SUN_SHOT_*` / `SP_PRECOMPILE_SHOT_*` and their
 * parsers (issue #86). Pins exact wire payloads, ret-gated acceptance, and
 * pre-send validation.
 */
class CameraSunPlcContractTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun lastWire(conn: FakeConnection) = String(conn.written.last(), Charsets.US_ASCII)

    // ---- sun shot (277) ----------------------------------------------------

    @Test
    fun `sun start passes parameters through without step prefix`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&277&2&ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.sunShotStart("iso:0;")

        assertEquals("1&277&2&iso:0;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `sun blank parameters rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        assertFalse(c.sunShotStart(" ").sent)
        assertEquals(before, conn.written.size)
        s.disconnect()
    }

    @Test
    fun `sun cancel end complete appointment send steps 2 to 5`() = runTest {
        val conn = FakeConnection()
        repeat(4) { conn.responses += "1&277&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.sunShotCancel().accepted)
        assertEquals("1&277&2&step:2;#", lastWire(conn))
        assertTrue(c.sunShotEnd().accepted)
        assertEquals("1&277&2&step:3;#", lastWire(conn))
        assertTrue(c.sunShotComplete().accepted)
        assertEquals("1&277&2&step:4;#", lastWire(conn))
        assertTrue(c.sunShotAppointmentEnd().accepted)
        assertEquals("1&277&2&step:5;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `sun negative and missing ret are not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&277&2&step:2;ret:-1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&277&2&step:2;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val neg = c.sunShotCancel()
        assertFalse(neg.accepted)
        assertEquals(-1, neg.ret)
        assertFalse(c.sunShotCancel().accepted)
        s.disconnect()
    }

    // ---- PLC / precompile (283) --------------------------------------------

    @Test
    fun `plc start runtime and cancel send steps 1 5 6`() = runTest {
        val conn = FakeConnection()
        repeat(3) { conn.responses += "1&283&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.plcStart().accepted)
        assertEquals("1&283&2&step:1;#", lastWire(conn))
        assertTrue(c.plcRuntime().accepted)
        assertEquals("1&283&2&step:5;#", lastWire(conn))
        assertTrue(c.plcCancel().accepted)
        assertEquals("1&283&2&step:6;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `plc parameter and endpoint payloads`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&283&2&ret:0;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&283&2&ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.plcSendParameter("iso:0;").accepted)
        assertEquals("1&283&2&iso:0;#", lastWire(conn))
        assertTrue(c.plcEndPoint("num:3;").accepted)
        assertEquals("1&283&2&step:3;num:3;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `plc appointment time payload`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&283&2&ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.plcSetAppointmentTime("21:30").accepted)
        assertEquals("1&283&2&step:4;time:21:30;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `plc blank inputs rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        assertFalse(c.plcSendParameter("").sent)
        assertFalse(c.plcEndPoint(" ").sent)
        assertFalse(c.plcSetAppointmentTime("").sent)
        assertEquals(before, conn.written.size)
        s.disconnect()
    }

    @Test
    fun `plc negative ret is not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&283&2&step:6;ret:-1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.plcCancel()

        assertFalse(result.accepted)
        assertEquals(-1, result.ret)
        s.disconnect()
    }
}
