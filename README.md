<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_home_brand.png" width="96" alt="RewireVPN logo">
</p>

# RewireVPN Open Source

**RewireVPN Open Source** is a standalone, modified Android VPN client based on **RewireVPN v0.9.0 — Rewire Glass 2.0**, prepared for developers and privacy-conscious users who want to inspect, build, modify and use an open-source OpenVPN client with their own OpenVPN profiles.

- **Public edition application ID:** `com.tahmidx.vpn.community`
- **Base version:** `0.9.0` (`versionCode 11`), Rewire Glass 2.0
- **Repository:** [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource)
- **Official website:** [https://vpn.rewire.bd](https://vpn.rewire.bd)

> **Important:** This is **not** the exact source snapshot of the official production APK (`com.tahmidx.vpn`). The open-source edition removes the mandatory social media follow gate and the private Rewire backend/catalog, and stores user-imported profiles locally. See [Differences from the official production edition](#differences-from-the-official-production-edition).

## Features

- Import local `.ovpn` profiles through Android's Storage Access Framework (SAF).
- Validate profiles before storage; store them encrypted with an Android Keystore AES-GCM key in app-private storage.
- Manual profile connection and Automatic random profile selection, with recent-failure avoidance and bounded retries.
- Favorite profiles, profile deletion, and selected-profile state.
- VPN connect/disconnect through the rebuilt OpenVPN 3 native engine (ARM64-v8a and ARMv7/armeabi-v7a).
- Rewire Glass 2.0 interface: Home, Locations, Insights (Speed Test, Data Usage, History), Settings, Privacy & Protection, DNS, Split Tunnelling, dark/light themes and Reduce Motion.
- Live traffic monitoring and Data Usage analytics stored locally on the device.
- Internet Speed Test using public Cloudflare endpoints and Speed Test History.
- DNS provider selection, custom DNS, Ad blocking, Split tunnelling and Kill Switch support through Android Always-on VPN/lockdown.
- Quick Settings tile for connect/disconnect, with Android VPN consent still required.
- No account, registration, analytics, advertising SDK or mandatory social media gate.

## Screenshots

No freshly sanitized screenshots of the modified open-source edition are bundled yet. The approved Rewire Glass 2.0 UI is unchanged apart from the removed gate and local-profile workflow; capturing new screenshots requires a device run with a locally supplied profile and is intentionally not fabricated. See `docs/KNOWN_LIMITATIONS.md`.

## Android compatibility

- Minimum: **Android 8.0 (API 26)**
- Target / compile SDK: **35**
- Native ABIs built and packaged: **arm64-v8a**, **armeabi-v7a**
- No x86/x86_64 VPN engine is shipped. Release builds exclude debug smoke libraries.
- Built with Kotlin 2.1.0, Jetpack Compose BOM 2025.02.00 / Material3, Android Gradle Plugin 8.8.2, Gradle 8.10.2, JDK 21, NDK 27.0.12077973, CMake 3.22.1.

## Build prerequisites

- JDK 21
- Android SDK platform 35, build-tools 35.0.0
- Android NDK `27.0.12077973`, SDK CMake `3.22.1`, Ninja `1.10.2`
- Git (used by the native build scripts to apply the tracked OpenVPN patch) and PowerShell 5.1+ / PowerShell 7+
- Internet access to Google Maven / Maven Central for Gradle dependencies and to GitHub for pinned native source archives (unless using a prepared local cache)

See [`docs/BUILD.md`](docs/BUILD.md) for full instructions, Windows commands and cache notes.

## Quick build

1. Rebuild the native engine libraries (needed only when `third_party/build/openvpn3-<ABI>/libtahmidx_vpn_engine.so` is absent):
   ```powershell
   cd third_party
   .\build-mbedtls-arm64.ps1 -Abi arm64-v8a
   .\build-openvpn3-arm64.ps1  -Abi arm64-v8a
   .\build-mbedtls-arm64.ps1 -Abi armeabi-v7a
   .\build-openvpn3-arm64.ps1  -Abi armeabi-v7a
   ```
2. Build a debug APK from the repository root:
   ```powershell
   .\gradlew.bat :app:assembleDebug
   ```
   The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
3. Run unit tests:
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest
   ```

Release builds are unsigned by default and never require the private production signing key. If you supply your own signing properties via `-PtahmidxSigningProperties=<path>` or `TAHMIDX_SIGNING_PROPERTIES`, the Gradle build can sign a release with your own key; see `keystore.properties.example`. Never commit signing material.

```powershell
.\gradlew.bat :app:assembleRelease -PtahmidxSigningProperties=path\to\your\keystore.properties
```

## Installation

Install the debug APK with ADB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or transfer a signed APK to an Android device and open it with the system package installer (you may need to allow installation from your chosen file manager). The public edition uses a different application ID from the official production app, so it installs alongside the official app rather than upgrading it.

## OpenVPN profile import

1. Open **Locations** in the app.
2. Tap **Import .ovpn profile** and choose a `.ovpn` file using Android's document picker.
3. The file must be UTF-8, no larger than 512 KiB, named `.ovpn`, and pass the conservative `ProfileValidator` allowlist.
4. After validation, the profile is encrypted with an Android Keystore AES-GCM key and stored in app-private storage. Profile text is not logged and is not written to preferences.
5. Select the imported profile (or use **Automatic** for random selection) and connect. Android will ask for VPN consent the first time.

A selected profile can be removed from **Locations** with **Remove selected profile**; disconnect first.

See [`docs/PROFILE_IMPORT.md`](docs/PROFILE_IMPORT.md) for supported directives and limitations.

### Supported authentication modes

- Supported: client certificate/key OpenVPN profiles that satisfy the validator (for example certificate-based client profiles with inline `ca`, `cert`, `key`, and `remote-cert-tls server` / `verify-x509-name` identity checks).
- **Deferred / rejected:** username/password authentication (`auth-user-pass`, including challenge/response-style profiles) is not supported in this release. The validator rejects such profiles explicitly because the JNI bridge does not yet provide a secure credential prompt/handoff. Do not put credentials in profile files as a workaround.
- Not supported: external file references for keys/certificates, scripts/plugins, management interfaces, PKCS#12, `config`/`cd` includes, and directives outside the validator allowlist. Inline keys/certificates are accepted; external security-sensitive directives are rejected.

## Differences from the official production edition

| Area | Official production edition | Open Source Edition |
|---|---|---|
| Application ID | `com.tahmidx.vpn` | `com.tahmidx.vpn.community` |
| Server inventory | Rewire production catalog/API | User-imported local profiles only |
| Backend | Laravel API, release management, dynamic config | Not used or bundled |
| Social access gate | Mandatory Facebook follow gate | Removed completely; no social media visit required |
| Profile storage | Shared production profiles via backend | Encrypted local storage on device |
| Updates | In-app update service | None; install updates from your distribution source |
| Signing key | Rewire production key | Your own key for local release builds; no private key required |
| Version | 0.9.0 (11) | 0.9.0 (11) base, community package |

The public edition does **not** require Laravel, Filament, the Rewire production API, the Rewire server inventory, the Rewire release backend, registration, or Facebook/YouTube unlock. No operational Rewire VPN profiles or backend source are included.

## Native source build

The OpenVPN 3 Core engine and its pinned dependencies are built from checksum-verified public source archives; see [`docs/NATIVE_BUILD.md`](docs/NATIVE_BUILD.md) and [`third_party/README.md`](third_party/README.md). Required archives are downloaded if absent and verified before compilation. No prebuilt library is required to be checked into the source tree.

## Contribution guidance

See [`CONTRIBUTING.md`](CONTRIBUTING.md). In short: keep changes small and security-conscious, never commit credentials, private keys, operational `.ovpn` files or production paths, add/update unit tests, and run the debug unit tests plus debug build before opening a pull request. Native engine changes require both ABI builds and the checksum/patch process to remain reproducible.

## Security reporting

See [`SECURITY.md`](SECURITY.md). Please report vulnerabilities privately through the repository host's private security advisory channel rather than opening a public issue with exploit details. Do not include real VPN profiles, credentials or private keys in reports.

## Privacy

See [`PRIVACY.md`](PRIVACY.md). The app has no analytics, advertising or tracking SDKs. Profile contents, usage totals, speed-test history and preferences stay on the device. Optional internet endpoints (the VPN server in your imported profile, Cloudflare speed-test endpoints, an IP echo service and selected DNS resolvers) are contacted only for their user-facing functions.

## License

RewireVPN Open Source is licensed under the **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)**.

**Copyright (C) 2026 Rewire.**

See [`LICENSE`](LICENSE), [`COPYRIGHT`](COPYRIGHT), [`LICENSING.md`](LICENSING.md), [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) and [`licenses/`](licenses/). Third-party components remain under their respective licenses and notices. The separate official production APK binary release and its corresponding-source/notices are documented in [`OFFICIAL_BINARY_LICENSING.md`](OFFICIAL_BINARY_LICENSING.md).

## Known limitations

See [`docs/KNOWN_LIMITATIONS.md`](docs/KNOWN_LIMITATIONS.md). Key points:

- This modified edition has **not** undergone a new physical-device VPN tunnel test; the owner approved skipping repeated physical-device VPN testing and the full production regression matrix.
- Username/password profiles are rejected/deferred.
- Profile latency probing in Locations is not available for local profiles (no server hostname/port inventory).
- No in-app remote updates or private Rewire infrastructure.
- ARM32 and API 26 compatibility are build/unit-test verified, not physically device-tested in this edition.
- License and separate production-APK source/notice obligations remain for owner approval before public publication.

## Official website

[https://vpn.rewire.bd](https://vpn.rewire.bd)
