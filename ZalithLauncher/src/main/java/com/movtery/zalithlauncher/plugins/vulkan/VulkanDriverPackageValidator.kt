package com.movtery.zalithlauncher.plugins.vulkan

import org.json.JSONObject
import java.util.Locale

data class VulkanDriverPackageInfo(
    val name: String,
    val version: String,
    val description: String,
    val author: String,
    val libraryName: String,
    val abi: String,
    val backend: String,
    val kernelInterface: String,
    val profile: String,
    val sourceCommit: String,
    val minApi: Int,
    val experimental: Boolean
)

object VulkanDriverPackageValidator {
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")
    private val LIBRARY_NAME_REGEX = Regex("^[A-Za-z0-9._-]+\\.so$")

    @JvmStatic
    fun validateMetadata(metadataText: String, sdkInt: Int): VulkanDriverPackageInfo {
        require(metadataText.length <= 64 * 1024) { "meta.json exceeds 64 KiB" }
        val metadata = JSONObject(metadataText)

        require(metadata.optInt("schemaVersion", -1) == 1) {
            "Unsupported driver package schema"
        }

        val libraryName = metadata.optString("libraryName", "")
        require(
            LIBRARY_NAME_REGEX.matches(libraryName) &&
                !libraryName.contains("..") &&
                libraryName == "libvulkan_panfrost.so"
        ) {
            "This package does not contain the supported PanVK Android library"
        }

        val abi = metadata.optString("abi", "")
        require(abi == "android-aarch64-bionic") {
            "Wrong driver ABI: expected Android ARM64 (Bionic), got '$abi'"
        }

        val backend = metadata.optString("backend", "")
        require(backend == "panvk-kbase") {
            "Unsupported Vulkan backend: '$backend'"
        }

        val kernelInterface = metadata.optString("kernelInterface", "")
        require(kernelInterface == "mali_kbase") {
            "This driver requires the mali_kbase kernel interface"
        }

        val sourceCommit = metadata.optString("sourceCommit", "")
        require(sourceCommit.isNotBlank()) { "Driver source commit is missing" }

        val profile = metadata.optString("profile", "")
        require(profile.isNotBlank()) { "Driver GPU profile is missing" }

        val minApi = metadata.optInt("minApi", -1)
        require(minApi >= 29) { "Driver package has no valid Android API requirement" }
        require(sdkInt >= minApi) {
            "Driver requires Android API $minApi; this device reports API $sdkInt"
        }

        val name = metadata.optString("name", "Mesa PanVK").take(120)
        val version = metadata.optString("packageVersion", "").ifBlank {
            metadata.optString("driverVersion", "unknown")
        }.take(80)
        val description = metadata.optString("description", "").take(1000)
        val author = metadata.optString("author", "Unknown").take(120)

        return VulkanDriverPackageInfo(
            name = name,
            version = version,
            description = description,
            author = author,
            libraryName = libraryName,
            abi = abi,
            backend = backend,
            kernelInterface = kernelInterface,
            profile = profile,
            sourceCommit = sourceCommit,
            minApi = minApi,
            experimental = metadata.optBoolean("prerelease", false)
        )
    }

    @JvmStatic
    fun expectedSha256(checksumsText: String, libraryName: String): String? {
        if (checksumsText.length > 32 * 1024) return null
        for (line in checksumsText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val parts = trimmed.split(Regex("\\s+"), limit = 2)
            if (parts.size != 2) continue
            val listedName = parts[1].trim().removePrefix("*")
            if (listedName == libraryName && SHA256_REGEX.matches(parts[0])) {
                return parts[0].lowercase(Locale.ROOT)
            }
        }
        return null
    }

    @JvmStatic
    fun verifySha256(expectedSha256: String?, actualSha256: String) {
        require(expectedSha256 != null && SHA256_REGEX.matches(expectedSha256)) {
            "SHA256SUMS.txt does not contain a valid checksum for the Vulkan library"
        }
        require(SHA256_REGEX.matches(actualSha256) &&
            expectedSha256.equals(actualSha256, ignoreCase = true)
        ) {
            "Vulkan driver checksum verification failed"
        }
    }

    @JvmStatic
    fun isSafeArchiveEntry(entryName: String): Boolean {
        return entryName.isNotBlank() &&
            entryName.length <= 160 &&
            entryName != "." &&
            entryName != ".." &&
            !entryName.startsWith("/") &&
            !entryName.contains('/') &&
            !entryName.contains('\\') &&
            !entryName.contains("..")
    }

    @JvmStatic
    fun isAarch64ElfHeader(header: ByteArray): Boolean {
        if (header.size < 20) return false
        if (header[0] != 0x7f.toByte() ||
            header[1] != 'E'.code.toByte() ||
            header[2] != 'L'.code.toByte() ||
            header[3] != 'F'.code.toByte()
        ) return false

        val elfClass = header[4].toInt() and 0xff
        val dataEncoding = header[5].toInt() and 0xff
        val machine = (header[18].toInt() and 0xff) or
            ((header[19].toInt() and 0xff) shl 8)

        return elfClass == 2 && dataEncoding == 1 && machine == 183
    }
}
