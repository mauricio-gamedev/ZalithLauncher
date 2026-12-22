package com.movtery.zalithlauncher.plugins.vulkan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VulkanDriverPackageValidatorTest {
    private val validMetadata = """
        {
          "schemaVersion": 1,
          "name": "Mesa PanVK",
          "packageVersion": "26.3.1",
          "description": "Experimental Mali Vulkan ICD",
          "author": "panvk-kbase-android",
          "libraryName": "libvulkan_panfrost.so",
          "abi": "android-aarch64-bionic",
          "backend": "panvk-kbase",
          "kernelInterface": "mali_kbase",
          "profile": "universal-mali",
          "sourceCommit": "5a07217f034b3e50d8c7c7794f97a2df1742613b",
          "minApi": 35,
          "prerelease": true
        }
    """.trimIndent()

    @Test
    fun acceptsAndroidArm64PanvkPackageForSupportedApi() {
        val metadata = VulkanDriverPackageValidator.validateMetadata(validMetadata, 36)

        assertEquals("libvulkan_panfrost.so", metadata.libraryName)
        assertEquals("android-aarch64-bionic", metadata.abi)
        assertEquals(35, metadata.minApi)
        assertTrue(metadata.experimental)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsGlibcPackageForAndroid() {
        val metadata = validMetadata.replace(
            "android-aarch64-bionic",
            "linux-aarch64-glibc"
        )
        VulkanDriverPackageValidator.validateMetadata(metadata, 36)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDriverRequiringNewerAndroidApi() {
        val metadata = validMetadata.replace("\"minApi\": 29", "\"minApi\": 37")
        VulkanDriverPackageValidator.validateMetadata(metadata, 36)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongKernelInterface() {
        val metadata = validMetadata.replace("mali_kbase", "kgsl")
        VulkanDriverPackageValidator.validateMetadata(metadata, 36)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMismatchedLibraryChecksum() {
        VulkanDriverPackageValidator.verifySha256(
            "0".repeat(64),
            "1".repeat(64)
        )
    }

    @Test
    fun findsOnlyTheChecksumForTheRequestedLibrary() {
        val sums = """
            aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa  another.so
            bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb  libvulkan_panfrost.so
        """.trimIndent()

        assertEquals(
            "b".repeat(64),
            VulkanDriverPackageValidator.expectedSha256(sums, "libvulkan_panfrost.so")
        )
    }

    @Test
    fun rejectsZipSlipAndNestedArchivePaths() {
        assertFalse(VulkanDriverPackageValidator.isSafeArchiveEntry("../outside"))
        assertFalse(VulkanDriverPackageValidator.isSafeArchiveEntry("folder/file.so"))
        assertFalse(VulkanDriverPackageValidator.isSafeArchiveEntry("C:\\outside"))
        assertTrue(VulkanDriverPackageValidator.isSafeArchiveEntry("meta.json"))
    }

    @Test
    fun recognizesOnlyLittleEndianAarch64ElfHeaders() {
        val header = ByteArray(20)
        header[0] = 0x7f.toByte()
        header[1] = 'E'.code.toByte()
        header[2] = 'L'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = 2
        header[5] = 1
        header[18] = 183.toByte()
        header[19] = 0

        assertTrue(VulkanDriverPackageValidator.isAarch64ElfHeader(header))
        header[18] = 62
        assertFalse(VulkanDriverPackageValidator.isAarch64ElfHeader(header))
    }
}
