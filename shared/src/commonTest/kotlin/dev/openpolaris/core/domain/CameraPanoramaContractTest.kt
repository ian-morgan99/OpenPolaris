@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for the panorama workflow (271, subtype 2), derived from
 * the Benro Connect APK `PolarisOrderCommunication.SP_PANORAMIC_*` and
 * `parseSP_PANORAMIC` (issue #85). Pins the START payload assembly
 * (`<params>isp/bgsem/num/bulb[/dir]`), steps 3–6, ret-gated acceptance,
 * and pre-send validation.
 */
class CameraPanoramaContractTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun lastWire(conn: FakeConnection) = String(conn.written.last(), Charsets.US_ASCII)

    @Test
    fun `start assembles params isp bgsem num bulb`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&271&2&ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.panoramaStart(
            parameters = "iso:0;",
            num = 12,
            isp = false,
            peopleRemove = true,
            bulbSeconds = 0,
        )

        assertEquals("1&271&2&iso:0;isp:0;bgsem:15;num:12;bulb:0;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `start with direction appends dir field`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&271&2&ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.panoramaStart(
            parameters = "iso:0;",
            num = 8,
            isp = true,
            peopleRemove = false,
            bulbSeconds = 5,
            direction = true,
        )

        assertEquals("1&271&2&iso:0;isp:1;bgsem:0;num:8;bulb:5;dir:1;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `invalid start values are rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        assertFalse(c.panoramaStart(" ", 1, false, false, 0).sent)
        assertFalse(c.panoramaStart("iso:0;", -1, false, false, 0).sent)
        assertFalse(c.panoramaStart("iso:0;", 1, false, false, -1).sent)
        assertEquals(before, conn.written.size, "invalid input must not reach the wire")
        s.disconnect()
    }

    @Test
    fun `completion number end completion and cancel send steps 3 to 6`() = runTest {
        val conn = FakeConnection()
        repeat(4) { conn.responses += "1&271&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.panoramaCompletionNumber().accepted)
        assertEquals("1&271&2&step:3;#", lastWire(conn))
        assertTrue(c.panoramaEnd().accepted)
        assertEquals("1&271&2&step:4;#", lastWire(conn))
        assertTrue(c.panoramaCompletion().accepted)
        assertEquals("1&271&2&step:5;#", lastWire(conn))
        assertTrue(c.panoramaCancel().accepted)
        assertEquals("1&271&2&step:6;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `negative and missing ret are not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&271&2&step:4;ret:-1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&271&2&step:4;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val neg = c.panoramaEnd()
        assertFalse(neg.accepted)
        assertEquals(-1, neg.ret)
        val missing = c.panoramaEnd()
        assertFalse(missing.accepted, "a reply without ret must not display as success")
        s.disconnect()
    }

    @Test
    fun `num state and pause are parsed from reply`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&271&2&step:3;ret:0;num:4;state:1;pause:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.panoramaCompletionNumber()

        assertTrue(result.accepted)
        assertEquals(4, result.num)
        assertEquals("1", result.state)
        assertEquals("0", result.pause)
        s.disconnect()
    }
}
