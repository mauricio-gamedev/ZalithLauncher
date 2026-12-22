package com.movtery.zalithlauncher.plugins.vulkan

import java.io.File

data class VulkanDriver(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val author: String,
    val profile: String,
    val libraryFile: File?,
    val sha256: String,
    val minApi: Int,
    val experimental: Boolean,
    val system: Boolean = false
) {
    val label: String
        get() = if (system) name else "$name — $version"

    val summary: String
        get() = if (system) "Use the Vulkan driver provided by Android"
        else "PanVK · $profile · API $minApi+ · " + if (experimental) "experimental" else "custom"

    companion object {
        const val SYSTEM_ID = "system"

        fun systemDriver() = VulkanDriver(
            id = SYSTEM_ID,
            name = "Android system Vulkan",
            version = "",
            description = "Vulkan driver provided by the device manufacturer",
            author = "Android / device vendor",
            profile = "system",
            libraryFile = null,
            sha256 = "",
            minApi = 0,
            experimental = false,
            system = true
        )
    }
}
