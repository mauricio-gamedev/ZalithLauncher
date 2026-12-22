# S21 FE ARM64 Baseline — Session Checkpoint

**Date:** 2026-12-22  
**Repository:** mauricio-gamedev/ZalithLauncher  
**Working branch:** work/s21fe-arm64-baseline  
**Base branch:** main  
**Base commit:** ed8a5c873b25f19d08aef5bdfc1084fd9aff836c  
**Code commit before this checkpoint:** 8c58b4be417e54467679a82505702f263d1378a1

## Target device

- Samsung Galaxy S21 FE 5G
- Exynos 2100
- Mali-G78 MP14
- ARM64 / arm64-v8a
- 6 GB RAM

## Completed in this branch

1. Audited the current Gradle/Android setup, Java runtime catalog, runtime selection path, native launcher, and renderer registry.
2. Updated ZalithLauncher/build.gradle.kts so ABI-specific packaging filters Java 25 assets alongside Java 8, 17, and 21. Previously Java 25 was listed in Jre.kt and its assets existed, but it was absent from the ABI-pruning list.
3. Updated .github/workflows/android.yml so fork/branch debug builds target ARM64 and fork pushes to main are eligible for the debug job. The upstream-only release job remains unchanged.
4. Added .github/scripts/verify-s21fe-arm64-apk.sh, which checks the APK ABI, rejects non-ARM64 native libraries and runtime binpacks, and confirms universal + ARM64 binpacks for Java 8, 17, 21, and 25.
5. Added AGENTS.md with the project scope and change guardrails.

## Validation status

- Repository diff verified: 3 implementation/configuration files changed before this checkpoint.
- The APK verification script passed bash -n syntax validation.
- No Gradle build has been executed yet.
- No GitHub Actions run is available yet. GitHub documents that workflows in forked repositories do not run until Actions is enabled in the fork's Actions tab.
- No changes have been made to Java launch behavior, RAM defaults, JVM flags, renderer defaults, CPU affinity, resolution, or thermal policy.
- No validation has been performed on the physical S21 FE yet.

## Open audit points

- Jre.kt catalogs Java 8, 17, 21, and 25; LaunchGame.kt selects an installed runtime based on the Minecraft version's required Java major.
- JREUtils.checkAndUsedJSPH() selects libjsph21 for Java versions other than 17 when the runtime major is above 11. Verify this behavior for Java 25 before changing it.
- The renderer registry includes GL4ES, Vulkan Zink, VirGL, Freedreno, and Panfrost. The current compatibility filter checks Vulkan/Zink availability but does not visibly filter Freedreno by GPU vendor. Confirm actual device behavior before changing renderer discovery.
- bigCoreAffinity is an experimental setting and remains disabled by default. No affinity or scheduling changes are authorized by this checkpoint.

## Next steps

1. In the repository's Actions tab, enable workflows for this fork (GitHub's fork safety behavior blocks workflow execution until explicitly enabled).
2. Run the ARM64 Android CI build and inspect the APK verification output.
3. Install the debug APK on the physical S21 FE and establish a clean baseline with the existing default renderer and the Java runtime selected for each target Minecraft version.
4. Collect launcher logs, FPS/frame pacing, memory use, and temperature under repeatable test conditions before changing runtime or renderer behavior.
5. Implement one measured optimization at a time, keeping each change isolated and reversible.
