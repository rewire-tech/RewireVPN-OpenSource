# Native OpenVPN Build

The Android app packages independently built OpenVPN 3 Core engine libraries for `arm64-v8a` and `armeabi-v7a`. No prebuilt OpenVPN binary is required in a clean checkout: `third_party/` contains the pinned public archive URLs, SHA-256 values, upstream patch, CMake project and JNI wrappers needed to reproduce both engines from source.

## Pinned inputs

Authoritative data is in [`../third_party/manifest.json`](../third_party/manifest.json).

| Dependency | Version / commit | Archive SHA-256 |
|---|---|---|
| OpenVPN 3 Core | `release/3.11.8`, commit `4f3bdef73245d4ee9e8216c5d65baccc9568f6ef` | `522faf3f7485117423a9c398606062105c4453c11d4d5ebab45e7c209cc3a9ef` |
| mbed TLS | `3.6.7` | `a7e8bcbec0e6f761b4af24f25677626b35f762f68eef79c08677a363212d11f6` |
| Asio | `asio-1-24-0` | `cbcaaba0f66722787b1a7c33afe1befb3a012b5af3ad7da7ff0f6b8c9b7a8a5b` |
| lz4 | `v1.10.0` | `537512904744b35e232912055ccf8ec66d768639ff3abe5788d90d792ec5f48b` |
| JsonCpp | `1.9.8` | `51828cf3574281d2b79ec2a1c56a9e4c20cc1103711321ea96384cffb8d2d904` |

License selection and full texts: OpenVPN 3 Core under **MPL-2.0** (dual-licensed option), mbed TLS under **Apache-2.0**, Asio under **BSL-1.0**, lz4 `lib/` under **BSD-2-Clause**, JsonCpp under **Public Domain/MIT**. See `../LICENSING.md`, `../THIRD_PARTY_NOTICES.md` and `../licenses/`.

## Toolchain

- JDK 21 (for Gradle; not required by CMake native compilation itself)
- Android NDK `27.0.12077973`
- Android SDK CMake `3.22.1` (includes Ninja `1.10.2`)
- Android API level 26 minimum
- Git for applying the tracked patch
- PowerShell 5.1+ on Windows

The scripts default to `C:\Android\Sdk` paths. Pass `-NdkRoot`, `-CmakePath` and `-NinjaPath` if your SDK location differs.

## Build commands (Windows, validated)

From `third_party/`:

```powershell
.\build-mbedtls-arm64.ps1 -Abi arm64-v8a
.\build-openvpn3-arm64.ps1  -Abi arm64-v8a
.\build-mbedtls-arm64.ps1 -Abi armeabi-v7a
.\build-openvpn3-arm64.ps1  -Abi armeabi-v7a
```

Required tools are checked before building. Archives are downloaded only when absent and always SHA-256 verified. Extraction uses CMake's built-in archive extractor (Windows `tar.exe` lacks a bzip2 backend for the mbed TLS archive). The scripts generate `third_party/build/openvpn3-<ABI>/libtahmidx_vpn_engine.so` and the debug-only diagnostic `libtahmidx_openvpn3.so`; Android Gradle copies the engine library into the app through the `syncOpenVpn3EngineLibrary*` tasks when present.

## Upstream patch

`third_party/openvpn3/patches/0001-mbedtls-3.6-client-certificate-hostname.patch` is the only modification to the pinned OpenVPN 3 Core source. It makes the explicit "no CN/SAN hostname check" decision required by mbed TLS 3.6 for OpenVPN client sessions, because OpenVPN verifies identity via `remote-cert-tls` and `verify-x509-name`. Certificate-chain/trust verification, key usage and OpenVPN identity checks are unchanged. The patch is applied idempotently by `build-openvpn3-arm64.ps1` and is published under MPL-2.0 with the pinned upstream source.

## Output verification

The built `.so` files were inspected with NDK `llvm-readelf`:

- `arm64-v8a` → ELF64 / AArch64 `DYN`, Load segments aligned to `0x4000` (16 KiB);
- `armeabi-v7a` → ELF32 / ARM `DYN`, Load segments aligned to `0x4000` (16 KiB);
- no `x86`/`x86_64` native engine library is produced or packaged (release builds also exclude `lib/x86_64/**` and debug smoke libraries).

`llvm-readelf` path example:

```powershell
& "$env:ANDROID_HOME\ndk\27.0.12077973\toolchains\llvm\prebuilt\windows-x86_64\bin\llvm-readelf.exe" -h third_party\build\openvpn3-arm64-v8a\libtahmidx_vpn_engine.so
```

## Platform note

The scripts use Windows path conventions and are validated on Windows. Linux/macOS users should use a Windows environment/runner or adapt path separators in a fork; Linux reproduction is not claimed as tested. The GitHub Actions workflow uses `windows-latest` for the native+Android job.

## Authentication limitation and runtime scope

Username/password OpenVPN authentication is deferred beyond this release. `ProfileValidator` rejects `auth-user-pass` profiles with an explicit message because the bridge has no secure credential prompt/JNI handoff; do not embed credentials in profile files as a workaround.

A successfully compiled library or APK does not demonstrate a working VPN tunnel. The modified open-source edition has not received a new physical-device VPN tunnel test; runtime tunnel behavior with user-supplied profiles/servers must be validated by the user or a future authorized test pass.
