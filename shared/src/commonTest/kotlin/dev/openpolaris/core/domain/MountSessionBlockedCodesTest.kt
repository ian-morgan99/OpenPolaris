package dev.openpolaris.core.domain

import dev.openpolaris.core.protocol.Codes
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Issue #64: code 789 (FILE_DELETE_ALL) must never reach the wire.
 * One malformed frame silently wiped 43.5 MB of captures with no
 * firmware log line. [MountSession] refuses it on every send path.
 */
class MountSessionBlockedCodesTest {

    private class RecordingConnection : Connection {
        val written = mutableListOf<ByteArray>()
        override suspend fun connect(host: String, port: Int, timeoutMs: Int) {}
        override suspend fun write(data: ByteArray) { written += data }
        override suspend fun read(buffer: ByteArray, timeoutMs: Int): Int = -1
        override fun close() {}
    }

    @Test
    fun request789IsRefusedBeforeConnectCheck() = runTest {
        val conn = RecordingConnection()
        val s = MountSession({ conn }, readerScope = this)
        val result = s.request(Codes.FILE_DELETE_ALL, "path:normal/") { it }
        val err = assertIs<MountSession.CmdResult.ProtocolError>(result)
        assertTrue(err.message!!.contains("FILE_DELETE_ALL"), "got: ${err.message}")
        assertTrue(err.message!!.contains("#64"), "got: ${err.message}")
        assertEquals(0, conn.written.size, "blocked code must never be written")
    }

    @Test
    fun send789IsRefusedAndRecorded() = runTest {
        val conn = RecordingConnection()
        val s = MountSession({ conn }, readerScope = this)
        s.send(Codes.FILE_DELETE_ALL, "path:normal/")
        assertEquals(0, conn.written.size, "blocked code must never be written")
        val err = assertIs<MountSession.CmdResult.ProtocolError>(s.lastError)
        assertTrue(err.message!!.contains("FILE_DELETE_ALL"), "got: ${err.message}")
    }

    @Test
    fun sendOnly789Throws() = runTest {
        val conn = RecordingConnection()
        val s = MountSession({ conn }, readerScope = this)
        try {
            s.sendOnly(Codes.FILE_DELETE_ALL, "path:normal/")
            fail("sendOnly(789) must throw")
        } catch (e: ConnectionException) {
            assertTrue(e.message!!.contains("FILE_DELETE_ALL"), "got: ${e.message}")
        }
        assertEquals(0, conn.written.size, "blocked code must never be written")
    }
}
