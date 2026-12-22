# Agent Instructions

## Project intent
- This repository is the user's Zalith Launcher 1 fork. Keep Zalith Launcher 1 as the development base; do not migrate to Zalith Launcher 2 or replace the launcher architecture unless explicitly requested.
- Primary target: Samsung Galaxy S21 FE 5G, Exynos 2100, Mali-G78 MP14, ARM64, 6 GB RAM.
- Prefer measured improvements to the existing Pojav/Zalith JVM, JNI, renderer, and Android integration over rebuilding those systems.

## Change boundaries
- Preserve Minecraft version support, mod-loader compatibility, renderer plugins, controls, account flows, and existing launcher features.
- Do not change the default renderer, RAM allocation, JVM flags, CPU affinity, resolution, refresh behavior, or thermal policy based only on assumptions.
- Do not enable experimental big-core affinity globally. Validate scheduling and sustained thermals on the physical target before considering changes.
- Treat GL4ES and the Android system Vulkan ICD as the safe baseline until measurements on the S21 FE establish a better compatible path.
- Freedreno/Turnip is Adreno-specific; do not treat it as a Mali driver.
- Keep the legacy FCL Turnip driver plugin separate from the Vulkan ICD manager. They are different integration paths.
- PanVK import is experimental and opt-in. Never auto-select an imported ICD, never make it the default, and never change the existing renderer default.
- In this first iteration, only accept the Android ARM64 Bionic PanVK package: root-level .adpkg.zip with meta.json, SHA256SUMS.txt, libvulkan_panfrost.so, backend panvk-kbase, and kernel interface mali_kbase.
- Reject glibc packages, arbitrary shared libraries, non-ARM64 binaries, unsupported package metadata, and packages whose declared minApi exceeds the device API.
- Keep imported Vulkan drivers in the app-private files directory. Verify package checksum and ELF ABI before installation, and re-verify before handing a selected path to native code.
- The custom Vulkan ICD path may be passed only when the Vulkan Zink renderer is selected and the user explicitly selects an imported driver. Keep system Vulkan as the fallback.
- The PanVK ICD bridge must export vkGetInstanceProcAddr for LWJGL and forward to the ICD's vk_icdGetInstanceProcAddr. Do not bypass this contract or claim runtime compatibility without device tests.
- Keep Java 8, 17, 21, and 25 runtime assets consistent when changing ABI packaging. Do not remove a runtime or architecture without an explicit project decision.

## Build and verification
- Target APK: ARM64 (arm64-v8a).
- Android CI builds the ARM64 debug APK, runs unit tests, verifies the APK ABI/runtime assets, and checks that libpojavexec.so exports the Vulkan ICD bridge symbol.
- A successful Gradle task is not proof of Vulkan runtime stability. Report source/build validation and physical-device validation separately.
- Do not claim CI is green unless an actual GitHub Actions run is green.
- Keep changes isolated on a feature branch and record the current state in docs/SESSION_CHECKPOINT.md.
