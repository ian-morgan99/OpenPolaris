package dev.openpolaris.core.domain

import java.net.HttpURLConnection
import java.net.URL

/**
 * Android actual of [defaultFirmwarePackageTransport]. Identical wire
 * behaviour to the JVM actual (`HttpURLConnection` is in the Android
 * stdlib); kept as a separate actual so the two platforms can diverge
 * (e.g. Android network-security policy) without touching commonMain.
 * The token is sent only as an Authorization header and never logged.
 */
actual fun defaultFirmwarePackageTransport(): FirmwarePackageTransport =
    HttpFirmwarePackageTransportAndroid()

class HttpFirmwarePackageTransportAndroid : FirmwarePackageTransport {

    override fun getJson(url: String, token: String): String =
        String(getBytes(url, token), Charsets.UTF_8)

    override fun getBytes(url: String, token: String): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 120_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            val detail = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull()
            throw IllegalStateException("GitHub request failed HTTP $code for $url: ${detail?.take(200).orEmpty()}")
        }
        return conn.inputStream.use { it.readBytes() }
    }
}
