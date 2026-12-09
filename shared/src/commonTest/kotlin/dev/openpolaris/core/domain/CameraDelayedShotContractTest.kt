@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for the delayed-shot workflow (272, subtype 2), derived
 * from the Benro Connect APK `PolarisOrderCommunication.SP_DELAY_SHOT_*`
 * and `parseSP_DELAY_SHOT` (issue #82). Pins exact wire payloads, the
 * doubled separator in step 3, ret-gated acceptance, and timeout handling.
 */
class CameraDelayedShotContractTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun lastWire(conn: FakeConnection) = String(conn.written.last(), Charsets.US_ASCII)

    @Test
    fun `start sends step 1 with subtype 2`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:1;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotStart()

        assertEquals("1&272&2&step:1;#", lastWire(conn))
        assertTrue(result.accepted)
        assertEquals(0, result.ret)
        s.disconnect()
    }

    @Test
    fun `send end preserves doubled separator and preview flag`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:3;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotSendEnd(point = 2, time = 30, photoCnt = 10, preview = true)

        assertEquals("1&272&2&step:3;point:2;time:30;photoCnt:10;;preview:1;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `send point passes opaque payload through`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:2;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotSendPoint("step:2;point:1;")

        assertEquals("1&272&2&step:2;point:1;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `blank point payload is rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        val result = c.delayedShotSendPoint("  ")

        assertFalse(result.sent)
        assertFalse(result.accepted)
        assertEquals(before, conn.written.size, "invalid input must not reach the wire")
        s.disconnect()
    }

    @Test
    fun `negative end values are rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        val result = c.delayedShotSendEnd(point = -1, time = 30, photoCnt = 10, preview = false)

        assertFalse(result.sent)
        assertEquals(before, conn.written.size)
        s.disconnect()
    }

    @Test
    fun `cancel sends step 7`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:7;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotCancel()

        assertEquals("1&272&2&step:7;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `shooting num parses photoNum`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:4;ret:0;photoNum:7;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotQueryShootingNum()

        assertEquals("1&272&2&step:4;#", lastWire(conn))
        assertTrue(result.accepted)
        assertEquals(7, result.photoNum)
        s.disconnect()
    }

    @Test
    fun `negative ret is not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:1;ret:-1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotStart()

        assertFalse(result.accepted, "ret:-1 must not display as success")
        assertEquals(-1, result.ret)
        s.disconnect()
    }

    @Test
    fun `missing ret is not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.delayedShotStart()

        assertFalse(result.accepted, "a reply without ret must not display as success")
        s.disconnect()
    }

    @Test
    fun `end back setting validates state range`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&272&2&step:8;ret:0;state:1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val ok = c.delayedShotSetEndBackSetting(1)
        assertEquals("1&272&2&step:8;state:1;#", lastWire(conn))
        assertTrue(ok.accepted)
        assertEquals("1", ok.state)

        val before = conn.written.size
        val bad = c.delayedShotSetEndBackSetting(2)
        assertFalse(bad.sent)
        assertEquals(before, conn.written.size)
        s.disconnect()
    }
}
