package dev.openpolaris.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Contract tests for the PrivateResearch firmware picker (issue #88):
 * contents-API listing parsing (dirs only, sorted, malformed skipped)
 * and download URL construction. Transport is faked; no live GitHub.
 */
class PrivateResearchFirmwareTest {

    private class FakeTransport(
        private val jsonBody: String = "[]",
        private val bytes: ByteArray = byteArrayOf(1, 2, 3),
    ) : FirmwarePackageTransport {
        var lastJsonUrl: String? = null
        var lastBytesUrl: String? = null
        var lastToken: String? = null

        override fun getJson(url: String, token: String): String {
            lastJsonUrl = url
            lastToken = token
            return jsonBody
        }

        override fun getBytes(url: String, token: String): ByteArray {
            lastBytesUrl = url
            lastToken = token
            return bytes
        }
    }

    @Test
    fun parseListingKeepsDirsSortedAndSkipsMalformed() {
        val body = """
            [
              {"name":"o-v9j-latest","type":"dir","size":0},
              {"name":"README.md","type":"file","size":120},
              {"name":"o-v9b-reviewed","type":"dir","size":0},
              {"type":"dir"},
              {"name":"  ","type":"dir"},
              "not-an-object"
            ]
        """.trimIndent()

        val packages = PrivateResearchFirmware.parseListing(body)

        assertEquals(listOf("o-v9b-reviewed", "o-v9j-latest"), packages.map { it.registryId })
        assertTrue(packages.all { it.downloadUrl.contains("/firmware-packets/") })
        assertTrue(packages.all { it.downloadUrl.endsWith("/FwPkt.zip") })
    }

    @Test
    fun parseListingRejectsNonArrayAndGarbage() {
        assertTrue(PrivateResearchFirmware.parseListing("{}").isEmpty())
        assertTrue(PrivateResearchFirmware.parseListing("not json").isEmpty())
        assertTrue(PrivateResearchFirmware.parseListing("").isEmpty())
    }

    @Test
    fun listPackagesUsesContentsApiWithToken() {
        val transport = FakeTransport(
            jsonBody = """[{"name":"o-v9g","type":"dir"}]""",
        )

        val packages = PrivateResearchFirmware.listPackages(transport, "tok123")

        assertEquals(1, packages.size)
        assertEquals("o-v9g", packages[0].registryId)
        assertEquals(
            "https://api.github.com/repos/ian-morgan99/PrivateResearch/contents/firmware-packets",
            transport.lastJsonUrl,
        )
        assertEquals("tok123", transport.lastToken)
    }

    @Test
    fun downloadPackageUsesRawUrl() {
        val transport = FakeTransport(bytes = byteArrayOf(9, 8, 7))

        val bytes = PrivateResearchFirmware.downloadPackage(transport, "tok123", "o-v9g")

        assertEquals(listOf(9.toByte(), 8.toByte(), 7.toByte()), bytes.toList())
        assertEquals(
            "https://raw.githubusercontent.com/ian-morgan99/PrivateResearch/main/firmware-packets/o-v9g/FwPkt.zip",
            transport.lastBytesUrl,
        )
    }

    @Test
    fun blankTokenOrIdRejected() {
        val transport = FakeTransport()
        assertFailsWith<IllegalArgumentException> {
            PrivateResearchFirmware.listPackages(transport, " ")
        }
        assertFailsWith<IllegalArgumentException> {
            PrivateResearchFirmware.downloadPackage(transport, "tok", "")
        }
        assertFailsWith<IllegalArgumentException> {
            PrivateResearchFirmware.downloadPackage(transport, "", "o-v9g")
        }
    }
}
