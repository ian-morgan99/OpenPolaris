package dev.openpolaris.core.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * PrivateResearch firmware-package picker (issue #88).
 *
 * Registered FwPkt builds live in the private
 * `ian-morgan99/PrivateResearch` repo under `firmware-packets/<id>/`.
 * This client lists those builds over the GitHub contents API using a
 * user-supplied PAT (held in memory only, never logged, mirroring
 * [AuthConfig]'s password handling) and downloads the selected
 * `FwPkt.zip` so the existing firmware-update flow can flash it.
 *
 * The network seam is [FirmwarePackageTransport] (expect/actual, like
 * [PlateSolveTransport]) so the listing/parsing logic is unit-testable
 * without a live GitHub call.
 */
interface FirmwarePackageTransport {
    /** GET JSON from [url] with bearer auth; returns the response body. */
    fun getJson(url: String, token: String): String

    /** GET raw bytes from [url] with bearer auth. */
    fun getBytes(url: String, token: String): ByteArray
}

expect fun defaultFirmwarePackageTransport(): FirmwarePackageTransport

/** One downloadable firmware build in PrivateResearch. */
data class FirmwarePackage(
    val registryId: String,
    val downloadUrl: String,
    val sizeBytes: Long? = null,
)

object PrivateResearchFirmware {
    const val OWNER = "ian-morgan99"
    const val REPO = "PrivateResearch"
    const val PACKAGES_PATH = "firmware-packets"

    private val json = Json { ignoreUnknownKeys = true }

    fun listUrl(): String =
        "https://api.github.com/repos/$OWNER/$REPO/contents/$PACKAGES_PATH"

    fun packageUrl(registryId: String): String =
        "https://api.github.com/repos/$OWNER/$REPO/contents/$PACKAGES_PATH/$registryId/FwPkt.zip"

    fun rawDownloadUrl(registryId: String): String =
        "https://raw.githubusercontent.com/$OWNER/$REPO/main/$PACKAGES_PATH/$registryId/FwPkt.zip"

    /**
     * Parses a contents-API listing into firmware packages. Only
     * directories are kept; malformed entries are skipped rather than
     * failing the whole listing.
     */
    fun parseListing(body: String): List<FirmwarePackage> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray
            ?: return emptyList()
        fun JsonObject.stringField(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

        return root.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            if (obj.stringField("type") != "dir") return@mapNotNull null
            val name = obj.stringField("name")?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            FirmwarePackage(
                registryId = name,
                downloadUrl = rawDownloadUrl(name),
                sizeBytes = (obj["size"] as? JsonPrimitive)?.content?.toLongOrNull(),
            )
        }.sortedBy { it.registryId }
    }

    /** Lists available firmware builds. Throws on transport/HTTP failure. */
    fun listPackages(transport: FirmwarePackageTransport, token: String): List<FirmwarePackage> {
        require(token.isNotBlank()) { "GitHub token must not be blank" }
        return parseListing(transport.getJson(listUrl(), token))
    }

    /** Downloads one package's FwPkt.zip bytes. Throws on failure. */
    fun downloadPackage(
        transport: FirmwarePackageTransport,
        token: String,
        registryId: String,
    ): ByteArray {
        require(token.isNotBlank()) { "GitHub token must not be blank" }
        require(registryId.isNotBlank()) { "registry id must not be blank" }
        return transport.getBytes(rawDownloadUrl(registryId), token)
    }
}
