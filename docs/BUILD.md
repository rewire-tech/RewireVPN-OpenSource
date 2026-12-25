# Building RewireVPN Open Source

## Prerequisites

- **JDK 21** (JAVA_HOME set)
- **Android SDK** with platform `android-35`, build-tools `35.0.0`
- **Android NDK** `27.0.12077973`
- **Android SDK CMake** `3.22.1` (includes Ninja for the NDK toolchain)
- **Git** (applies the tracked OpenVPN patch)
- **PowerShell** 5.1+ (Windows) or PowerShell 7+ (other platforms, with script path caveats below)
- Network access to Google Maven, Maven Central and GitHub (for dependency and pinned native source archive download), unless using a local cache

Set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) to your Android SDK, or create an untracked `local.properties` with `sdk.dir=/path/to/Android/Sdk`. Never commit `local.properties`.

The public repository target is [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource) (default branch `main`, release tag `v0.9.0-oss`). Clone it with:

```bash
git clone https://github.com/rewire-tech/RewireVPN-OpenSource.git
```

## 1. Build the native engine libraries

The Android app expects OpenVPN 3 engine libraries in:

- `third_party/build/openvpn3-arm64-v8a/libtahmidx_vpn_engine.so`
- `third_party/build/openvpn3-armeabi-v7a/libtahmidx_vpn_engine.so`

From `third_party/` (Windows paths are the script defaults; pass parameters if your SDK is elsewhere):

```powershell
.\build-mbedtls-arm64.ps1 -Abi arm64-v8a
.\build-openvpn3-arm64.ps1  -Abi arm64-v8a
.\build-mbedtls-arm64.ps1 -Abi armeabi-v7a
.\build-openvpn3-arm64.ps1  -Abi armeabi-v7a
```

The scripts:

1. download the pinned public archives into `third_party/downloads/` only if absent;
2. verify each archive's SHA-256 against the pinned value;
3. extract into `third_party/src/` and apply the tracked OpenVPN patch idempotently;
4. cross-compile mbed TLS, lz4, JsonCpp and OpenVPN 3 Core for the requested ABI with NDK/CMake/Ninja;
5. emit the engine shared library under `third_party/build/openvpn3-<ABI>/`.

All downloaded/extracted/built files are ignored by Git and omitted from the source archive. See [`NATIVE_BUILD.md`](NATIVE_BUILD.md) and `third_party/README.md` for pins, licenses and verification.

> The build scripts currently use Windows path conventions (`\` in `Join-Path`) and are validated on Windows with PowerShell. On Linux/macOS, use a Windows VM/runner or adapt the path separators (`/`) in a fork; Linux native build reproduction is not claimed as tested in this release. The GitHub Actions workflow uses a `windows-latest` runner for this reason.

## 2. Gradle build and tests

From the repository root (Windows):

```powershell
# JVM unit tests
.\gradlew.bat :app:testDebugUnitTest --offline

# Debug APK (requires native libraries above)
.\gradlew.bat :app:assembleDebug --offline

# Optional lint
.\gradlew.bat :app:lintDebug --offline
```

On Linux/macOS use `./gradlew` instead of `.\gradlew.bat`. Remove `--offline` on a fresh machine so Gradle can populate its dependency cache from the public repositories declared in `settings.gradle.kts` (`google()` and `mavenCentral()`).

Outputs:

- `app/build/outputs/apk/debug/app-debug.apk`
- JVM test reports under `app/build/reports/tests/testDebugUnitTest/`

To force a clean test run: `.\gradlew.bat :app:testDebugUnitTest --rerun-tasks`.

## 3. Release build / signing

The release build is **unsigned by default** and does not require any private production key. If you want a signed release build for your own distribution, create a keystore properties file outside the repository (see `keystore.properties.example`) containing:

```properties
storeFile=/absolute/path/to/your-release.jks
storePassword=CHANGE_ME
keyAlias=CHANGE_ME
keyPassword=CHANGE_ME
```

Then run:

```powershell
.\gradlew.bat :app:assembleRelease -PtahmidxSigningProperties=C:\path\to\keystore.properties
```

The build enables v1/v2/v3 signing with your key when properties are supplied. Never commit `keystore.properties`, `.jks`/`.keystore` files or passwords; `.gitignore` excludes them. The configured release `applicationId` defaults to `com.tahmidx.vpn.community`; `tahmidxApplicationId`/`tahmidxVersionCode`/`tahmidxVersionName` Gradle properties can override local build identity, but do not impersonate the official `com.tahmidx.vpn` app or use its signing key.

## 4. Cache and disk notes

- Gradle cache: use the standard `GRADLE_USER_HOME` (`~/.gradle`). Reusing a pre-populated Gradle cache is a development convenience, not a source requirement.
- Native build trees can be large (hundreds of MB). `third_party/downloads`, `src`, `build`, `install` are disposable generated directories and are excluded from Git.
- If disk space is tight, remove generated native build trees after copying the two engine `.so` files into place for Gradle packaging, or rely on the build scripts to recreate them.

## 5. Independence verification

A clean extracted-source build was performed in a separate verification directory with only the public source tree, publicly obtainable dependency archives cached locally and the Gradle cache; it did not use the private production project, production signing keys or private endpoints. See `docs/KNOWN_LIMITATIONS.md` and the release verification report for the exact scope (the test used a warm Gradle cache and local copies of the five pinned archives; a fully network-cache-free cold build was not run). GitHub Actions CI run `51776858610` passed both the Gitleaks secret-scan job and the Windows Android native build/tests/lint/debug-APK job; check the repository Actions page for newer run status.

## 6. CI notes

`.github/workflows/ci.yml` runs secret scanning (Gitleaks) and a Windows Android job that locates the preinstalled Android SDK, installs the pinned platform/build-tools/NDK/CMake, builds both native ABIs from the pinned public sources, runs debug unit tests/lint and assembles a debug APK. The workflow has read-only repository permissions and does not publish binaries or create releases. It was executed successfully on GitHub Actions for the private repository (secret scan + Windows Android job, run `51776858610`). Native builds on hosted CI can take around 10â€“12 minutes; if NDK/CMake installation is unavailable in a fork's CI environment, the native build is the documented prerequisite to run locally.
