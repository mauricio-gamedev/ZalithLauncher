#!/usr/bin/env bash
set -euo pipefail

APK_DIR="ZalithLauncher/build/outputs/apk/debug"
mapfile -t APK_FILES < <(find "$APK_DIR" -type f -name '*.apk' -print)

if [[ ${#APK_FILES[@]} -ne 1 ]]; then
  printf 'Expected exactly one ARM64 debug APK in %s; found %s\n' "$APK_DIR" "${#APK_FILES[@]}" >&2
  printf '%s\n' "${APK_FILES[@]}" >&2
  exit 1
fi

APK="${APK_FILES[0]}"
APK_NAME="$(basename "$APK")"
if [[ "$APK_NAME" != *-arm64-v8a.apk ]]; then
  printf 'Expected an arm64-v8a split APK, got: %s\n' "$APK_NAME" >&2
  exit 1
fi

mapfile -t APK_ENTRIES < <(unzip -Z1 "$APK")
entries_file="$(mktemp)"
bridge_file="$(mktemp)"
trap 'rm -f "$entries_file" "$bridge_file"' EXIT
printf '%s\n' "${APK_ENTRIES[@]}" > "$entries_file"

if ! grep -Eq '^lib/arm64-v8a/.+\.so$' "$entries_file"; then
  echo "APK does not contain ARM64 native libraries." >&2
  exit 1
fi

if grep -Eq '^lib/(armeabi-v7a|x86|x86_64)/.+\.so
for runtime in jre-8 jre-17 jre-21 jre-25; do
  expected_universal="assets/components/$runtime/universal.tar.xz"
  expected_arm64="assets/components/$runtime/bin-arm64.tar.xz"

  if ! grep -Fqx "$expected_universal" "$entries_file"; then
    printf 'Missing universal runtime payload: %s\n' "$expected_universal" >&2
    exit 1
  fi

  if ! grep -Fqx "$expected_arm64" "$entries_file"; then
    printf 'Missing ARM64 runtime payload: %s\n' "$expected_arm64" >&2
    exit 1
  fi

  if grep -Eq "^assets/components/$runtime/bin-(arm|x86|x86_64)\.tar\.xz$" "$entries_file"; then
    printf 'Non-ARM64 runtime payload found in %s:\n' "$runtime" >&2
    grep -E "^assets/components/$runtime/bin-(arm|x86|x86_64)\.tar\.xz$" "$entries_file" >&2
    exit 1
  fi
done

printf 'Verified ARM64-only APK: %s\n' "$APK"
printf 'Native libraries: arm64-v8a only\n'
printf 'Bundled runtimes: Java 8, 17, 21 and 25 (universal + arm64)\n'
 "$entries_file"; then
  echo "APK contains native libraries for a non-ARM64 ABI." >&2
  grep -E '^lib/(armeabi-v7a|x86|x86_64)/.+\.so
for runtime in jre-8 jre-17 jre-21 jre-25; do
  expected_universal="assets/components/$runtime/universal.tar.xz"
  expected_arm64="assets/components/$runtime/bin-arm64.tar.xz"

  if ! grep -Fqx "$expected_universal" "$entries_file"; then
    printf 'Missing universal runtime payload: %s\n' "$expected_universal" >&2
    exit 1
  fi

  if ! grep -Fqx "$expected_arm64" "$entries_file"; then
    printf 'Missing ARM64 runtime payload: %s\n' "$expected_arm64" >&2
    exit 1
  fi

  if grep -Eq "^assets/components/$runtime/bin-(arm|x86|x86_64)\.tar\.xz$" "$entries_file"; then
    printf 'Non-ARM64 runtime payload found in %s:\n' "$runtime" >&2
    grep -E "^assets/components/$runtime/bin-(arm|x86|x86_64)\.tar\.xz$" "$entries_file" >&2
    exit 1
  fi
done

printf 'Verified ARM64-only APK: %s\n' "$APK"
printf 'Native libraries: arm64-v8a only\n'
printf 'Bundled runtimes: Java 8, 17, 21 and 25 (universal + arm64)\n'
 "$entries_file" >&2
  exit 1
fi

if ! grep -Fqx 'lib/arm64-v8a/libpojavexec.so' "$entries_file"; then
  echo "APK is missing libpojavexec.so for ARM64." >&2
  exit 1
fi

unzip -p "$APK" 'lib/arm64-v8a/libpojavexec.so' > "$bridge_file"
if ! readelf --dyn-syms --wide "$bridge_file" | awk '$5 == "GLOBAL" && $7 != "UND" && $8 == "vkGetInstanceProcAddr" { found = 1 } END { exit !found }'; then
  echo "libpojavexec.so does not export vkGetInstanceProcAddr for the PanVK/LWJGL bridge." >&2
  exit 1
fi

for runtime in jre-8 jre-17 jre-21 jre-25; do
  expected_universal="assets/components/$runtime/universal.tar.xz"
  expected_arm64="assets/components/$runtime/bin-arm64.tar.xz"

  if ! grep -Fqx "$expected_universal" "$entries_file"; then
    printf 'Missing universal runtime payload: %s\n' "$expected_universal" >&2
    exit 1
  fi

  if ! grep -Fqx "$expected_arm64" "$entries_file"; then
    printf 'Missing ARM64 runtime payload: %s\n' "$expected_arm64" >&2
    exit 1
  fi

  if grep -Eq "^assets/components/$runtime/bin-(arm|x86|x86_64)\.tar\.xz$" "$entries_file"; then
    printf 'Non-ARM64 runtime payload found in %s:\n' "$runtime" >&2
    grep -E "^assets/components/$runtime/bin-(arm|x86|x86_64)\.tar\.xz$" "$entries_file" >&2
    exit 1
  fi
done

printf 'Verified ARM64-only APK: %s\n' "$APK"
printf 'Native libraries: arm64-v8a only\n'
printf 'Bundled runtimes: Java 8, 17, 21 and 25 (universal + arm64)\n'
