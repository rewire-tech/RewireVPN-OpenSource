# Official Production APK Licensing and Source Distribution

This document records the **separate** licensing and source-distribution package for the official RewireVPN v0.9.0 production APK binaries. It is distinct from the gate-free Open Source Edition source in this repository.

## Official production binary release

- Release tag: **`v0.9.0-official-apks`**
- Release URL: `https://github.com/rewire-tech/RewireVPN-OpenSource/releases/tag/v0.9.0-official-apks`
- Application ID: `com.tahmidx.vpn`
- Version: `0.9.0` (`versionCode 11`), Rewire Glass 2.0
- Binary assets are the original verified production files, attached **unchanged** (no rebuild, modification, rename or re-sign):
  - `RewireVPN-v0.9.0-Universal.apk` — 12,349,601 bytes, SHA-256 `07ab1ba97457ed3a281469de1f136a7cb0ed924eeb24405dcf339c06243daafb`
  - `RewireVPN-v0.9.0-arm64-v8a.apk` — 10,674,035 bytes, SHA-256 `3b7998e47b71e3ccc819c9f4f2feb79f46e51cb43cb7155b2b7e1a621f1d754d`
  - `RewireVPN-v0.9.0-armeabi-v7a.apk` — 9,789,305 bytes, SHA-256 `e1c3f0619f8c657ca29dd8d0a5cf1815113ac7bf46a336c4daf7118f04c17d45`
  - `SHA256SUMS.txt` — original checksum file, 293 bytes, SHA-256 `f93393586c61f786bb61bee8fdaf9cc3f2d6ce5daabd49d59d6ddda8de41158e`

The gate-free Open Source Edition (`com.tahmidx.vpn.community`) is built from separate source and is released under tag `v0.9.0-oss`. The production APKs include the Rewire Tech Facebook follow gate and production catalog/API integration and must not be confused with that community source.

## License for Rewire-owned production code

- **License:** GPL-3.0-or-later (GNU General Public License v3.0 or later)
- **Copyright:** `Copyright (C) 2026 Rewire`
- **Full text:** `LICENSE` (also included in the corresponding source archive and third-party notices archive, and in this repository).

Rewire-owned production app source is released under the same GPL-3.0-or-later terms as the public client code. Third-party components remain under their own licenses; see `THIRD_PARTY_NOTICES.md`, `docs/DEPENDENCY_LICENSE_INVENTORY.md` and `licenses/`.

## Corresponding source and notices assets (attached to `v0.9.0-official-apks`)

| Asset | Bytes | SHA-256 | Purpose |
|---|---:|---|---|
| `RewireVPN-v0.9.0-Official-Source.zip` | 1,696,858 | `f1a19486fdda4bb06aaadd3af8a6df5c12432722f5e9e9ef76101cee253bb541` | Exact corresponding Android production source (app source/resources/tests, Gradle wrapper/build files, native JNI/CMake/scripts/pinned manifest, branding source, LICENSE/COPYRIGHT/notices/licenses) |
| `RewireVPN-v0.9.0-Official-Source-MANIFEST.txt` | 27,716 | `93d4c8fe0eae338038dcaa6ecb4b2b3ba2754c916a6949594d42b99d082b1176` | SHA-256 and byte size for every file in the corresponding source archive |
| `RewireVPN-v0.9.0-Official-ThirdPartyNotices.zip` | 39,270 | `2e023b24c70ecdae15652b35f64196a2b50e4644d7618a5f773d591bea435123` | Standalone delivery of LICENSE, COPYRIGHT, THIRD_PARTY_NOTICES.md and full third-party license texts (`licenses/`) |

### MPL-2.0 / third-party source compliance

- **OpenVPN 3 Core (MPL-2.0 selected):** upstream source archive URL and SHA-256 are in `third_party/manifest.json`; the only tracked modification is `third_party/openvpn3/patches/0001-mbedtls-3.6-client-certificate-hostname.patch`; JNI/CMake build sources are included in the corresponding source archive. The MPL-2.0 license text is included in `licenses/MPL-2.0.txt` and `licenses/openvpn3-LICENSE.md`.
- **mbed TLS 3.6.7:** Apache-2.0 selected; archive URL/SHA-256 pinned in `third_party/manifest.json`; `licenses/mbedtls-LICENSE.txt` and `licenses/Apache-2.0.txt` included.
- **Asio 1.24.0 (BSL-1.0), lz4 1.10.0 `lib/` (BSD-2-Clause), JsonCpp 1.9.8 (Public Domain/MIT):** pinned in `third_party/manifest.json`; license texts included in `licenses/`.
- **AndroidX / Jetpack Compose / Kotlin / KotlinX / OkHttp:** Apache-2.0 notices/license text included; complete resolved runtime inventory is in `docs/DEPENDENCY_LICENSE_INVENTORY.md`.
- **Backend:** the Laravel backend is separate server-side software not packaged in the APK and is not part of the Android client corresponding source.
- **Excluded from source/notice assets:** generated build outputs, native dependency build trees, Gradle caches, logs, local SDK config, signing keystores/passwords, operational VPN profiles and production signing keys.

## Compliance verification

- The three production APKs and original `SHA256SUMS.txt` were hash-verified against `RewireVPN-v0.9.0-release/SHA256SUMS.txt`; all match.
- The corresponding source archive was assembled from the production Android working tree source without modifying the private production project; it was scanned for private keys, tokens, keystores, signing secrets, private absolute paths and logs (0 findings) and matches its published manifest.
- Rewire-owned production source is GPL-3.0-or-later with `Copyright (C) 2026 Rewire`; third-party notices/license texts are preserved and delivered with both source and binary releases.
- This resolves the previously documented production-APK licensing/source-distribution blocker for the `v0.9.0-official-apks` release. This document is an engineering compliance record, not legal advice.

## Release URLs

- Open-source source release: `https://github.com/rewire-tech/RewireVPN-OpenSource/releases/tag/v0.9.0-oss`
- Official production APK release: `https://github.com/rewire-tech/RewireVPN-OpenSource/releases/tag/v0.9.0-official-apks`
