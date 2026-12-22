# S21 FE ARM64 + PanVK ICD — Session Checkpoint

**Date:** 2026-12-22  
**Repository:** mauricio-gamedev/ZalithLauncher  
**Working branch:** work/s21fe-arm64-baseline  
**Base branch:** main  
**Base commit:** ed8a5c873b25f19d08aef5bdfc1084fd9aff836c

## Target device

- Samsung Galaxy S21 FE 5G
- Exynos 2100
- Mali-G78 MP14 (Valhall v9/JM)
- ARM64 / arm64-v8a
- 6 GB RAM

## Completed in this branch

1. Added Java 25 to the ABI-specific JRE asset filtering, alongside Java 8, 17, and 21.
2. Adapted fork CI so feature branches/fork pushes build an ARM64 debug APK.
3. Added .github/scripts/verify-s21fe-arm64-apk.sh to validate ARM64-only packaging, Java 8/17/21/25 runtime payloads, and the native vkGetInstanceProcAddr bridge export.
4. Added AGENTS.md with project scope and guardrails.
5. Added an opt-in PanVK Android ARM64 ICD import manager, package validator, video-settings selector/import/manage UI, and private driver storage.
6. Added the LWJGL Vulkan function-address bridge from vkGetInstanceProcAddr to PanVK's vk_icdGetInstanceProcAddr.
7. Added unit tests for package metadata, ABI/backend/kernel/API rejection, checksum mismatch, ZIP path validation, and ELF architecture.
8. Added CI steps to run testDebugUnitTest.

## PanVK package facts used for implementation

- Reference package: panvk-kbase-v26.3.1 from zenithblue-oss/panvk-kbase-android.
- Android ARM64 library: libvulkan_panfrost.so.
- Package metadata: abi=android-aarch64-bionic, backend=panvk-kbase, kernelInterface=mali_kbase.
- The current .adpkg.zip package generator sets minApi=35 until an API 29 rebuild is proven. The importer reads the actual metadata value and compares it against Build.VERSION.SDK_INT; it does not hardcode API 35.
- PanVK is experimental. Upstream reports Mali-G78 testing on Pixel 6/6a, but this is not S21 FE validation.

## Validation status — be precise

- Source changes have been committed to this feature branch, not main.
- Unit tests have been authored but have not been executed.
- No Android Gradle build has been executed.
- No GitHub Actions run has been observed.
- No PanVK ICD has been installed or run on the physical S21 FE.
- No FPS, frame pacing, memory, temperature, Vulkan feature, device-create, or swapchain benchmark has been recorded on the target device.
- The APK verifier has not yet run against a built APK.
- The native bridge is a source-level integration. The APK export check, LWJGL function lookup, Vulkan instance/device creation, and presentation still require CI and physical-device verification.

## Guardrails

- The Android system Vulkan ICD remains the default.
- PanVK is opt-in and only passed for Vulkan Zink.
- The legacy FCL Turnip selector remains independent and untouched.
- Do not enable Turnip/Freedreno for the Mali GPU.
- Do not claim PanVK is a faster renderer before testing actual Minecraft workloads on the S21 FE.
- Do not change JVM flags, RAM defaults, renderer defaults, resolution, refresh policy, or thermal behavior as part of this driver-import milestone.

## Next steps

1. Enable GitHub Actions for the fork in the repository Actions tab if workflows are still disabled.
2. Run the ARM64 debug CI, unit tests, APK ABI/runtime verifier, and native bridge symbol check.
3. Install the debug APK on the physical S21 FE.
4. First test a normal Minecraft launch with system Vulkan and the existing GL4ES baseline.
5. Then import the PanVK .adpkg.zip, explicitly select PanVK, select Vulkan Zink, restart the launcher, and test Vulkan device creation plus an actual Minecraft workload.
6. If PanVK fails any load/device/swapchain stage, return the ICD selection to system and preserve the failure log.
7. Only after repeatable success should PanVK performance and stability be compared with the existing renderer path.
