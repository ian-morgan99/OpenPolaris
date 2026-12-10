@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.openpolaris.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract tests for people-removal (289) and holy-grail (305), derived from
 * the Benro Connect APK `SP_REMOVE_PEOPLE_SHOT_*` / `SP_HOLY_GRAIL_*` and
 * their parsers (issue #86). Pins exact wire payloads, ret-gated acceptance,
 * and pre-send validation.
 */
class CameraPeopleHolyGrailContractTest {

    private fun newSession(conn: FakeConnection, scope: CoroutineScope): Pair<MountSession, CameraController> {
        val s = MountSession({ conn }, readerScope = scope)
        return s to CameraController(s)
    }

    private fun lastWire(conn: FakeConnection) = String(conn.written.last(), Charsets.US_ASCII)

    // ---- people removal (289) ----------------------------------------------

    @Test
    fun `people start sends bulb and num`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&289&2&step:1;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.peopleRemovalStart(bulbSeconds = 2, num = 5)

        assertEquals("1&289&2&step:1;bulb:2;num:5;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `people negative values rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        assertFalse(c.peopleRemovalStart(-1, 5).sent)
        assertFalse(c.peopleRemovalStart(2, -1).sent)
        assertEquals(before, conn.written.size)
        s.disconnect()
    }

    @Test
    fun `people num end complete cancel send steps 2 to 5`() = runTest {
        val conn = FakeConnection()
        repeat(4) { conn.responses += "1&289&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.peopleRemovalNum().accepted)
        assertEquals("1&289&2&step:2;#", lastWire(conn))
        assertTrue(c.peopleRemovalEnd().accepted)
        assertEquals("1&289&2&step:3;#", lastWire(conn))
        assertTrue(c.peopleRemovalComplete().accepted)
        assertEquals("1&289&2&step:4;#", lastWire(conn))
        assertTrue(c.peopleRemovalCancel().accepted)
        assertEquals("1&289&2&step:5;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `people negative ret is not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&289&2&step:5;ret:-1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.peopleRemovalCancel()

        assertFalse(result.accepted)
        assertEquals(-1, result.ret)
        s.disconnect()
    }

    // ---- holy grail (305) ----------------------------------------------------

    @Test
    fun `holy grail model set and get`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&305&2&step:1;ret:0;state:1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&305&2&step:2;ret:0;state:1;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val set = c.holyGrailSetModel(true)
        assertEquals("1&305&2&step:1;state:1;#", lastWire(conn))
        assertTrue(set.accepted)
        assertEquals("1", set.state)
        assertTrue(c.holyGrailGetModel().accepted)
        assertEquals("1&305&2&step:2;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `holy grail priority iso f shutter payloads`() = runTest {
        val conn = FakeConnection()
        repeat(4) { conn.responses += "1&305&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.holyGrailSetPriority(1, 2, 3).accepted)
        assertEquals("1&305&2&step:3;priority:1,2,3;#", lastWire(conn))
        assertTrue(c.holyGrailSetIso(true, 100, 6400).accepted)
        assertEquals("1&305&2&step:5;state:1;iso:100,6400;#", lastWire(conn))
        assertTrue(c.holyGrailSetF(false, 2.8f, 8.0f).accepted)
        assertEquals("1&305&2&step:7;state:0;f:2.8,8.0;#", lastWire(conn))
        assertTrue(c.holyGrailSetShutter(true, listOf("125", "60", "30", "15")).accepted)
        assertEquals("1&305&2&step:9;state:1;s:125,60,30,15;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `holy grail brightness payload`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&305&2&step:11;ret:0;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val result = c.holyGrailSetBrightness(
            startTime = "18,30",
            nodes = listOf(0 to 10.0f, 60 to 5.5f),
        )

        assertEquals("1&305&2&step:11;startTime:18,30;nodeCnt:2;para:0,10.0,60,5.5;#", lastWire(conn))
        assertTrue(result.accepted)
        s.disconnect()
    }

    @Test
    fun `holy grail gets send steps 4 6 8 10 12`() = runTest {
        val conn = FakeConnection()
        repeat(5) { conn.responses += "1&305&2&ret:0;#".toByteArray(Charsets.US_ASCII) }
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        assertTrue(c.holyGrailGetPriority().accepted)
        assertEquals("1&305&2&step:4;#", lastWire(conn))
        assertTrue(c.holyGrailGetIso().accepted)
        assertEquals("1&305&2&step:6;#", lastWire(conn))
        assertTrue(c.holyGrailGetF().accepted)
        assertEquals("1&305&2&step:8;#", lastWire(conn))
        assertTrue(c.holyGrailGetShutter().accepted)
        assertEquals("1&305&2&step:10;#", lastWire(conn))
        assertTrue(c.holyGrailGetBrightness().accepted)
        assertEquals("1&305&2&step:12;#", lastWire(conn))
        s.disconnect()
    }

    @Test
    fun `holy grail invalid inputs rejected before sending`() = runTest {
        val conn = FakeConnection()
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()
        val before = conn.written.size

        assertFalse(c.holyGrailSetPriority(-1, 2, 3).sent)
        assertFalse(c.holyGrailSetIso(true, -100, 6400).sent)
        assertFalse(c.holyGrailSetF(true, -2.8f, 8.0f).sent)
        assertFalse(c.holyGrailSetShutter(true, emptyList()).sent)
        assertFalse(c.holyGrailSetBrightness("", listOf(0 to 1.0f)).sent)
        assertFalse(c.holyGrailSetBrightness("18,30", emptyList()).sent)
        assertEquals(before, conn.written.size)
        s.disconnect()
    }

    @Test
    fun `holy grail negative and missing ret are not accepted`() = runTest {
        val conn = FakeConnection()
        conn.responses += "1&305&2&step:2;ret:-1;#".toByteArray(Charsets.US_ASCII)
        conn.responses += "1&305&2&step:2;#".toByteArray(Charsets.US_ASCII)
        val (s, c) = newSession(conn, backgroundScope)
        s.connect()

        val neg = c.holyGrailGetModel()
        assertFalse(neg.accepted)
        assertEquals(-1, neg.ret)
        assertFalse(c.holyGrailGetModel().accepted)
        s.disconnect()
    }
}
