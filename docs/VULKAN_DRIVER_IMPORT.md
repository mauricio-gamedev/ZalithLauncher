# Vulkan Driver Import — Zalith Launcher 1

## Scope

The first iteration adds a private, opt-in PanVK Vulkan ICD import flow for Android ARM64 devices using Mali GPUs with the mali_kbase kernel interface. It is separate from the legacy FCL driver plugin (Turnip/Freedreno), which targets Adreno.

The default selection remains the Android system Vulkan driver. Importing a driver does not activate it.

## UI flow

1. Open Settings → Video.
2. Keep the Vulkan ICD selector on **Android system Vulkan** for normal use.
3. Use **Import Mali Vulkan Driver** to select a supported PanVK Android .adpkg.zip.
4. The importer validates the package and installs it into private app storage.
5. Select the imported PanVK entry in Vulkan ICD.
6. Select the **Vulkan Zink** renderer and restart the launcher before testing.
7. Use **Manage Imported Vulkan Drivers** to remove an imported package. Removing the selected package switches its setting back to system Vulkan and prompts for restart.

The Vulkan ICD selector is independent from the existing Vulkan Driver / FCL Turnip selector.

## Supported package format (v1)

The importer accepts a flat/root-level ZIP package containing at least:

- libvulkan_panfrost.so
- meta.json
- SHA256SUMS.txt

The v1 metadata contract is:

- schemaVersion: 1
- libraryName: libvulkan_panfrost.so
- abi: android-aarch64-bionic
- backend: panvk-kbase
- kernelInterface: mali_kbase
- non-empty profile and sourceCommit
- minApi: integer read from package metadata

The importer rejects glibc packages, other backends, KGSL/Adreno packages, non-ARM64 ELF binaries, nested ZIP paths, duplicate entries, oversized archives, and unsupported API requirements. It verifies the SHA-256 digest of the shared library against SHA256SUMS.txt before installing, then rechecks the digest and ELF header before handing the selected path to native code.

Drivers are installed under the launcher's private filesDir/vulkan_drivers/<UUID>/ directory. No root access or external shared-storage permission is used.

The current upstream PanVK panvk-kbase-v26.3.1 .adpkg.zip generator marks the package minApi=35 while the API 29 rebuild is unproven. The launcher reads this field from each package rather than assuming a fixed value. A device with an API level lower than the package requirement will reject the import.

## Native integration

Pojav LWJGL expects the Vulkan library handle passed through getVulkanDriverHandle() to expose vkGetInstanceProcAddr. PanVK is an ICD and exposes vk_icdGetInstanceProcAddr.

The native bridge therefore:
1. Loads the selected PanVK shared library from its private absolute path.
2. Resolves vk_icdGetInstanceProcAddr.
3. Confirms the ICD can provide vkCreateInstance.
4. Exposes vkGetInstanceProcAddr from libpojavexec.so, forwarding calls to the ICD.
5. Returns the libpojavexec.so handle to the existing LWJGL Vulkan loader.

The custom ICD path is passed only when the selected renderer is vulkan_zink. If loading or the entry-point preflight fails, the native code falls back to the existing system Vulkan path. GL4ES and the default system ICD selection are unchanged.

## Current limitations

- Only the Android ARM64 Bionic PanVK package format is supported in v1.
- This is an experimental ICD path, not a new OpenGL renderer.
- A successful import does not prove the driver can create a Vulkan device, present swapchain frames, or run Minecraft.
- PanVK has published Mali-G78 (v9) test results on Pixel 6/6a, but the Galaxy S21 FE's Exynos 2100 firmware/kernel/vendor stack still requires its own test.
- Do not compare or advertise FPS until a repeatable Minecraft workload is working on the S21 FE.

## Validation sequence

1. Run unit tests and ARM64 Android CI.
2. Verify libpojavexec.so exports vkGetInstanceProcAddr in the built APK.
3. Install the APK and launch Minecraft with system Vulkan / the current baseline first.
4. Import PanVK, select it explicitly, choose Vulkan Zink, and restart.
5. Capture logs for dlopen, ICD entry-point lookup, vkCreateInstance, physical-device enumeration, vkCreateDevice, swapchain creation, presentation, and game startup.
6. On failure, return to system Vulkan and preserve the complete log before changing code.
