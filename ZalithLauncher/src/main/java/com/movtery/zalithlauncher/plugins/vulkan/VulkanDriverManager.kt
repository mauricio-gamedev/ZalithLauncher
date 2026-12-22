package com.movtery.zalithlauncher.plugins.vulkan

import android.content.Context
import android.net.Uri
import android.os.Build
import com.movtery.zalithlauncher.feature.log.Logging
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

object VulkanDriverManager {
    private const val DRIVER_FOLDER = "vulkan_drivers"
    private const val MAX_ARCHIVE_ENTRIES = 64
    private const val MAX_ENTRY_BYTES = 96L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 128L * 1024L * 1024L

    @JvmStatic
    fun getDrivers(context: Context): List<VulkanDriver> {
        val result = mutableListOf(VulkanDriver.systemDriver())
        if (!supportsArm64Runtime()) return result
        val root = File(context.filesDir, DRIVER_FOLDER)
        val directories = root.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?: return result

        directories.sortedBy { it.name }.forEach { directory ->
            runCatching {
                readInstalledDriver(context.filesDir, directory.name)
            }.onFailure { error ->
                Logging.w("VulkanDriverManager", "Ignoring invalid driver " + directory.name + ": " + error.message)
            }.getOrNull()?.let(result::add)
        }
        return result
    }

    @JvmStatic
    fun getSelectedDriverPath(privateFilesDir: File, driverId: String): String? {
        if (!supportsArm64Runtime() ||
            driverId == VulkanDriver.SYSTEM_ID ||
            !isSafeDriverId(driverId)
        ) return null
        return runCatching {
            readInstalledDriver(privateFilesDir, driverId, verifyBinary = true).libraryFile?.absolutePath
        }.onFailure { error ->
            Logging.e("VulkanDriverManager", "Selected Vulkan driver failed validation; the native loader will use the system path", error)
        }.getOrNull()
    }

    @JvmStatic
    fun deleteDriver(context: Context, driverId: String): Boolean {
        if (driverId == VulkanDriver.SYSTEM_ID || !isSafeDriverId(driverId)) return false
        val directory = File(File(context.filesDir, DRIVER_FOLDER), driverId)
        if (!directory.exists() || !directory.isDirectory) return false
        return directory.deleteRecursively() && !directory.exists()
    }

    @JvmStatic
    fun importDriver(context: Context, uri: Uri): Result<VulkanDriver> {
        if (!supportsArm64Runtime()) {
            return Result.failure(
                IllegalStateException("PanVK requires the launcher process to run on Android ARM64")
            )
        }
        val root = File(context.filesDir, DRIVER_FOLDER)
        val stage = File(root, ".import_" + UUID.randomUUID())
        return try {
            if (!root.exists() && !root.mkdirs()) {
                throw IllegalStateException("Could not create the private Vulkan driver directory")
            }
            if (!stage.mkdirs()) {
                throw IllegalStateException("Could not create a temporary import directory")
            }

            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Could not open the selected driver package")

            var entryCount = 0
            var totalBytes = 0L
            input.use { rawInput ->
                ZipInputStream(rawInput).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        entryCount++
                        require(entryCount <= MAX_ARCHIVE_ENTRIES) {
                            "Driver package contains too many files"
                        }
                        require(!entry.isDirectory &&
                            VulkanDriverPackageValidator.isSafeArchiveEntry(entry.name)
                        ) {
                            "Driver package contains an invalid or nested ZIP entry"
                        }

                        val output = File(stage, entry.name)
                        require(output.canonicalFile.parentFile == stage.canonicalFile) {
                            "Unsafe path in driver package"
                        }
                        require(!output.exists()) { "Driver package contains duplicate files" }

                        var entryBytes = 0L
                        FileOutputStream(output).use { fileOutput ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                if (count == 0) continue
                                entryBytes += count
                                totalBytes += count
                                require(entryBytes <= MAX_ENTRY_BYTES) {
                                    "A driver package file exceeds the size limit"
                                }
                                require(totalBytes <= MAX_TOTAL_BYTES) {
                                    "Expanded driver package exceeds the size limit"
                                }
                                fileOutput.write(buffer, 0, count)
                            }
                        }

                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }

            val metadataFile = File(stage, "meta.json")
            val checksumFile = File(stage, "SHA256SUMS.txt")
            require(metadataFile.isFile && metadataFile.length() <= 64 * 1024L && checksumFile.isFile && checksumFile.length() <= 32 * 1024L) {
                "This is not a supported PanVK Android package (meta.json or SHA256SUMS.txt is missing or too large)"
            }

            val metadata = VulkanDriverPackageValidator.validateMetadata(
                metadataFile.readText(Charsets.UTF_8),
                Build.VERSION.SDK_INT
            )
            val libraryFile = File(stage, metadata.libraryName)
            require(libraryFile.isFile && libraryFile.length() > 1024 * 1024L) {
                "The PanVK shared library is missing or incomplete"
            }

            val header = ByteArray(20)
            FileInputStream(libraryFile).use { fileInput ->
                var offset = 0
                while (offset < header.size) {
                    val count = fileInput.read(header, offset, header.size - offset)
                    require(count > 0) { "Could not read the Vulkan library ELF header" }
                    offset += count
                }
            }
            require(VulkanDriverPackageValidator.isAarch64ElfHeader(header)) {
                "The imported Vulkan library is not an Android ARM64 ELF binary"
            }

            val actualSha256 = sha256(libraryFile)
            val expectedSha256 = VulkanDriverPackageValidator.expectedSha256(
                checksumFile.readText(Charsets.UTF_8),
                metadata.libraryName
            )
            VulkanDriverPackageValidator.verifySha256(expectedSha256, actualSha256)

            val driverId = UUID.randomUUID().toString()
            val destination = File(root, driverId)
            require(stage.renameTo(destination)) {
                "Could not move the verified Vulkan driver into its installed directory"
            }

            val installedLibrary = File(destination, metadata.libraryName)
            Result.success(
                VulkanDriver(
                    id = driverId,
                    name = metadata.name,
                    version = metadata.version,
                    description = metadata.description,
                    author = metadata.author,
                    profile = metadata.profile,
                    libraryFile = installedLibrary,
                    sha256 = actualSha256,
                    minApi = metadata.minApi,
                    experimental = metadata.experimental
                )
            )
        } catch (error: Exception) {
            stage.deleteRecursively()
            Logging.e("VulkanDriverManager", "PanVK import failed", error)
            Result.failure(error)
        }
    }

    private fun readInstalledDriver(privateFilesDir: File, driverId: String, verifyBinary: Boolean = false): VulkanDriver {
        require(isSafeDriverId(driverId)) { "Invalid driver identifier" }
        val directory = File(File(privateFilesDir, DRIVER_FOLDER), driverId).canonicalFile
        val root = File(privateFilesDir, DRIVER_FOLDER).canonicalFile
        require(directory.parentFile == root && directory.isDirectory) {
            "Installed Vulkan driver directory is missing"
        }

        val metadataFile = File(directory, "meta.json")
        require(metadataFile.isFile && metadataFile.length() <= 64 * 1024L) {
            "Installed Vulkan driver metadata is missing or invalid"
        }
        val metadata = VulkanDriverPackageValidator.validateMetadata(
            metadataFile.readText(Charsets.UTF_8),
            Build.VERSION.SDK_INT
        )
        val libraryFile = File(directory, metadata.libraryName).canonicalFile
        require(libraryFile.parentFile == directory && libraryFile.isFile && libraryFile.length() > 1024 * 1024L) {
            "Installed Vulkan driver library is missing"
        }

        val checksumFile = File(directory, "SHA256SUMS.txt")
        require(checksumFile.isFile && checksumFile.length() <= 32 * 1024L) {
            "Installed Vulkan driver checksum file is missing or invalid"
        }
        val storedSha256 = VulkanDriverPackageValidator.expectedSha256(
            checksumFile.readText(Charsets.UTF_8),
            metadata.libraryName
        ) ?: throw IllegalStateException("Installed Vulkan driver checksum is missing")

        if (verifyBinary) {
            val header = ByteArray(20)
            FileInputStream(libraryFile).use { fileInput ->
                var offset = 0
                while (offset < header.size) {
                    val count = fileInput.read(header, offset, header.size - offset)
                    require(count > 0) { "Could not read the installed Vulkan library ELF header" }
                    offset += count
                }
            }
            require(VulkanDriverPackageValidator.isAarch64ElfHeader(header)) {
                "Installed Vulkan library is not an Android ARM64 ELF binary"
            }
            VulkanDriverPackageValidator.verifySha256(storedSha256, sha256(libraryFile))
        }

        return VulkanDriver(
            id = driverId,
            name = metadata.name,
            version = metadata.version,
            description = metadata.description,
            author = metadata.author,
            profile = metadata.profile,
            libraryFile = libraryFile,
            sha256 = storedSha256,
            minApi = metadata.minApi,
            experimental = metadata.experimental
        )
    }

    private fun supportsArm64Runtime(): Boolean =
        android.os.Process.is64Bit() &&
            Build.SUPPORTED_64_BIT_ABIS.contains("arm64-v8a")

    private fun isSafeDriverId(id: String): Boolean =
        id.matches(Regex("^[A-Za-z0-9_-]{1,64}$")) && id != "." && id != ".."

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
