# Licensing

Status: **licensing review prepared — final license choice is pending owner approval.**
The file [`LICENSE-PROPOSED-GPL-3.0.txt`](LICENSE-PROPOSED-GPL-3.0.txt) is a **proposal only** and has not been applied as the project's active license. Until the owner approves and applies a license, Rewire-owned source in this workspace should be treated as all-rights-reserved and must not be publicly published as an officially licensed release.

This document is an engineering license audit, not legal advice. It records the actual dependencies and obligations observed in this source tree.

## Recommendation for owner approval

**Recommended license for Rewire-owned code: GNU General Public License v3.0 or later (`GPL-3.0-or-later`, SPDX: `GPL-3.0-or-later`).**

### Why GPL-3.0-or-later

1. **Compatible with every distributed dependency in the app.** The app links the OpenVPN 3 Core library under its MPL-2.0 option, mbed TLS under Apache-2.0, Asio under BSL-1.0, lz4 under BSD-2-Clause and JsonCpp under Public Domain/MIT. AndroidX, Jetpack Compose, Kotlin, OkHttp and kotlinx libraries are Apache-2.0. Each of those is compatible with GPLv3; MPL-2.0 is compatible with GPLv3 when the MPL-covered files remain under MPL-2.0 and their source is made available (the OpenVPN headers in the pinned source carry no "Incompatible With Secondary Licenses" notice; see `third_party/src/.../LICENSE.md` at the pinned commit and `licenses/openvpn3-LICENSE.md`). Apache-2.0 is compatible with GPLv3 (and not with GPLv2 alone), which is why GPLv3 rather than GPLv2 is appropriate.
2. **Strong, well-understood copyleft for a security-sensitive VPN client.** It keeps modifications to the client source open when distributed, includes an express patent grant and is widely accepted in the Android/OpenVPN ecosystem.
3. **Clear patent and source-distribution posture.** GPLv3 pairs naturally with the MPL-2.0/BSD/Apache/BSL/MIT notices already required here and avoids the additional network-use source obligation of AGPL beyond what GPLv3 already requires for distribution.
4. **`or-later` flexibility.** GPL-3.0-or-later allows the project to adopt a later GPL version if the owner chooses; if the owner prefers a fixed version, `GPL-3.0-only` is also compatible and requires only changing the SPDX identifier/notice.

AGPL-3.0 is not necessary for this Android client (it is not a hosted network service), and MPL-2.0 alone would leave app-specific files weaker than the owner's stated open-source intent. Final selection and any copyright-holder notice remain an owner decision.

## Actual third-party licenses found

| Component | Version / pin | Actual upstream license | Selected option / obligation |
|---|---|---|---|
| OpenVPN 3 Core | `release/3.11.8`, commit `4f3bdef…` | `MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception` (verified from `openvpn/legal/copyright.hpp` and `LICENSE.md`) | **MPL-2.0 selected** for this build. MPL is file-level copyleft: keep notices/source available for MPL-covered files and publish the tracked modification (`third_party/openvpn3/patches/0001-...patch`) under MPL. The full OpenVPN 3 source archive is not vendored in this repository; exact URL + SHA-256 + patch are in `third_party/manifest.json`. |
| mbed TLS | `3.6.7` | `Apache-2.0 OR GPL-2.0-or-later` (`LICENSE`) | **Apache-2.0 selected**: include copyright/license text, preserve notices, state changes if modified (none; built unmodified). Full dual-license text retained in `licenses/mbedtls-LICENSE.txt`; Apache-2.0 text in `licenses/Apache-2.0.txt`. |
| Asio (standalone) | `1.24.0` | Boost Software License 1.0 (`asio/COPYING`, `LICENSE_1_0.txt`) | Include BSL notice/text in source/binary distributions; retained in `licenses/asio-*.txt`. No source modifications. |
| lz4 | `1.10.0` | BSD-2-Clause for `lib/` (repository root notice says `lib/` BSD-2; other upstream dirs GPL-2.0-or-later) | Only `lib/` is built and linked, under BSD-2-Clause; retain copyright/license in redistributions. `licenses/lz4-LICENSE.txt`. |
| JsonCpp | `1.9.8` | Public Domain or MIT (dual election) | Treated as MIT option; include copyright/license. `licenses/jsoncpp-LICENSE.txt`. |
| AndroidX / Jetpack Compose / Lifecycle / DataStore / Activity | BOM `2025.02.00` (Compose UI `1.7.8`, Material3 `1.3.1`), core-ktx `1.15.0`, lifecycle `2.8.7`, datastore `1.1.2`, activity `1.10.0` | Apache-2.0 | Include Apache-2.0 notice/license and NOTICE files where applicable in binary distributions (`licenses/Apache-2.0.txt`). No Java sources vendored. |
| Kotlin stdlib / coroutines / serialization | Kotlin `2.1.0`; coroutines `1.7.3`; serialization-json `1.7.3` | Apache-2.0 | Same as above. |
| OkHttp / Okio | `4.12.0` / `3.6.0` | Apache-2.0 | Same as above. |
| Google Guava `listenablefuture` | `1.0` | Apache-2.0 | Transitive AndroidX dependency. |
| JUnit / AndroidX test / coroutines-test (test-only) | JUnit `4.13.2`; coroutines-test `1.8.1`; AndroidX test runner/espresso/junit4 | JUnit EPL-1.0; others Apache-2.0 | Test-only, not packaged into the app; not vendored in this source tree. Kept in inventory for completeness. EPL-1.0 is not relied on for any distributed app binary. |
| Android Gradle Plugin / Kotlin Gradle plugin / Gradle wrapper | AGP `8.8.2`, Kotlin plugin `2.1.0`, Gradle `8.10.2` | Apache-2.0 | Build-time tools downloaded by Gradle wrapper/plugin resolution; not distributed in APKs. |

See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md), [`docs/DEPENDENCY_LICENSE_INVENTORY.md`](docs/DEPENDENCY_LICENSE_INVENTORY.md) and the full texts in [`licenses/`](licenses/).

## Fonts, icons and brand assets

- No bundled third-party fonts: the UI uses `FontFamily.SansSerif` (platform system font).
- App vector drawables and launcher/brand images are project assets supplied with RewireVPN; no third-party icon packs are included. RewireVPN name, logo and visual identity are addressed in [`TRADEMARKS.md`](TRADEMARKS.md).
- The OpenVPN 3 source archive contains upstream test certificates/keys used only by upstream unit tests; those upstream test fixtures are not included in this repository or app.

## Rewire-owned source license status

- **Not yet licensed for public release.** The owner must approve a license and add a final `LICENSE` file and copyright notice to Rewire-owned code. The proposed GPL-3.0 text is kept separately in `LICENSE-PROPOSED-GPL-3.0.txt` to avoid implying it is already applied.
- If GPL-3.0-or-later is approved, each Rewire-owned source file should receive an SPDX header (for example `SPDX-License-Identifier: GPL-3.0-or-later`) and the repository root should contain the final `LICENSE` plus a short notice in `README.md`. Third-party files and `licenses/` retain their own notices.

## Separate obligations for the official production APK (important)

The open-source edition is a modified standalone client (`com.tahmidx.vpn.community`) with the social gate and private backend integration removed. It is **not** the corresponding source snapshot of the official production APK (`com.tahmidx.vpn`, RewireVPN v0.9.0), and publishing this source archive does **not** by itself satisfy every source-distribution obligation that may apply to the production binary.

Before distributing the production APK, the owner should separately:

1. Confirm which license governs the production app and publish the **exact corresponding source** for the production binary (including its Facebook gate and production-specific components) under compatible terms; GPL/MPL/Apache/BSD/BSL obligations apply to the binaries actually distributed.
2. Make the MPL-2.0 OpenVPN 3 Core source and modifications (if any) available for the production binary, with license text and source-offer path.
3. Include the Apache-2.0, BSL-1.0, BSD-2-Clause, MIT/Public Domain and other required notices/NOTICE files in production distribution materials. The app's existing release documentation is not a substitute for third-party license notices.
4. Ensure any production backend deployment and brand/trademark use are separately authorized.

This is an unresolved compliance action for the production release, not a defect in the open-source source archive itself. It must be acknowledged/resolved by the owner before any public publication claiming full compliance.

## Public publication gate

The confirmed repository target is [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource) (default branch `main`, release tag `v0.9.0-oss`). Do not create/push the public remote, upload the source archive, deploy the website page, or label the release as officially licensed until the owner approves:

- the final software license (recommended GPL-3.0-or-later) and any copyright holder wording;
- public repository creation/publication using the confirmed account `rewire-tech` and repository `RewireVPN-OpenSource`;
- the source archive hosting/upload and website deployment;
- the separate production-APK corresponding-source/notice plan above.
