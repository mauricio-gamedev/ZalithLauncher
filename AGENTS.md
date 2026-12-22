# Agent Instructions

## Project intent
- This repository is the user's Zalith Launcher 1 fork. Keep Zalith Launcher 1 as the development base; do not migrate to Zalith Launcher 2 or replace the launcher architecture unless explicitly requested.
- The primary target is the Samsung Galaxy S21 FE 5G with Exynos 2100, Mali-G78 MP14, ARM64, and 6 GB RAM.
- Prefer measured improvements to the existing Pojav/Zalith JVM, JNI, native renderer, and Android integration over rebuilding those systems.

## Change boundaries
- Preserve Minecraft version support, mod-loader compatibility, renderer plugins, controls, account flows, and existing launcher features.
- Do not change default renderer, RAM allocation, JVM flags, CPU affinity, resolution, refresh behavior, or power/thermal policy based only on assumptions.
- Do not enable experimental big-core affinity globally. Validate CPU scheduling and sustained thermals on the physical target before considering changes.
- Treat GL4ES as the current baseline until measurements on the S21 FE establish a better compatible renderer.
- Freedreno is identified in this codebase as Adreno-specific; do not recommend it for the Mali target without new device evidence.
- Keep Java 8, 17, 21, and 25 runtime assets consistent when changing ABI packaging. Do not remove a runtime or architecture without an explicit project decision.

## Build and verification
- The target APK for this fork is ARM64 (arm64-v8a).
- The Android CI workflow builds the ARM64 debug APK and runs .github/scripts/verify-s21fe-arm64-apk.sh.
- A successful Gradle task is not proof of in-game stability. Report build validation and physical-device validation separately.
- Do not claim a CI build passed unless the actual GitHub Actions run is green.
- Keep changes isolated on a feature branch and record the current state in docs/SESSION_CHECKPOINT.md.
