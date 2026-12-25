# Third-Party Notices

RewireVPN Open Source includes or builds against the following third-party components. Full upstream license texts are retained in [`licenses/`](licenses/). This file is provided for attribution and notice purposes; it does not replace the upstream license texts.

## Native components (built from pinned public sources)

| Component | Copyright / attribution | License | Full text |
|---|---|---|---|
| **OpenVPN 3 Core** `release/3.11.8`, commit `4f3bdef73245d4ee9e8216c5d65baccc9568f6ef` | Copyright (C) 2012- OpenVPN Inc. and contributors | `MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception`; this project selects **MPL-2.0** | `licenses/MPL-2.0.txt`, `licenses/openvpn3-LICENSE.md`, `licenses/openvpn3-openssl-exception.txt` |
| **mbed TLS** `3.6.7` | Copyright The Mbed TLS Contributors | `Apache-2.0 OR GPL-2.0-or-later`; this project selects **Apache-2.0** | `licenses/mbedtls-LICENSE.txt`, `licenses/Apache-2.0.txt` |
| **Asio** `1.24.0` | Copyright (c) 2003-2022 Christopher M. Kohlhoff | Boost Software License 1.0 | `licenses/asio-LICENSE_1_0.txt`, `licenses/asio-COPYING.txt` |
| **lz4** `1.10.0` (`lib/`) | Copyright (c) 2011-2020 Yann Collet and contributors | BSD 2-Clause | `licenses/lz4-LICENSE.txt` |
| **JsonCpp** `1.9.8` | Copyright (c) 2007-2010 Baptiste Lepilleur and The JsonCpp Authors | Public Domain / MIT (dual election) | `licenses/jsoncpp-LICENSE.txt` |

Pinned archive URLs, SHA-256 values, the OpenVPN 3 build patch and JNI bridge are in `third_party/`. The OpenVPN 3 Core and dependency source archives are not vendored; they are downloaded and checksum-verified by the build scripts. The tracked OpenVPN 3 modification is `third_party/openvpn3/patches/0001-mbedtls-3.6-client-certificate-hostname.patch` and is made available under MPL-2.0.

## Android / JVM runtime libraries (resolved by Gradle; not vendored)

Unless noted, these are licensed under **Apache License 2.0** (full text: `licenses/Apache-2.0.txt`):

- AndroidX Core `1.15.0` (`core`, `core-ktx`)
- AndroidX Activity `1.10.0` (`activity`, `activity-compose`, `activity-ktx`)
- AndroidX Lifecycle `2.8.7` (`lifecycle-runtime-*`, `lifecycle-viewmodel-*`, `lifecycle-common`, `lifecycle-process`, `lifecycle-livedata-core`)
- AndroidX Compose BOM `2025.02.00`: Compose UI/Foundation/Animation/Runtime/Material icons `1.7.8`, Material3 `1.3.1`
- AndroidX DataStore `1.1.2` (`datastore`, `datastore-preferences`, and transitive components)
- AndroidX Annotation `1.8.1`, Collection `1.4.4`, Arch Core `2.2.0`, Concurrent Futures `1.1.0`, CustomView `1.0.0`, Emoji2 `1.3.0`, Graphics Path `1.0.1`, Interpolator `1.0.0`, ProfileInstaller `1.4.0`, SavedState `1.2.1`, Startup Runtime `1.1.1`, Tracing `1.2.0`, VersionedParcelable `1.1.1`
- Google Guava `listenablefuture` `1.0`
- Kotlin stdlib `2.1.0`, KotlinX Coroutines `1.7.3`, KotlinX Serialization JSON/Core `1.7.3`
- Square OkHttp `4.12.0`, Okio `3.6.0`
- `org.jetbrains:annotations` `23.0.0`

The complete resolved runtime dependency list is recorded in [`docs/DEPENDENCY_LICENSE_INVENTORY.md`](docs/DEPENDENCY_LICENSE_INVENTORY.md). AndroidX libraries may carry `NOTICE`/license files inside their AAR/POM artifacts; binary distributors should include the notices for the exact artifacts shipped. No third-party Java/Kotlin source code is vendored in this repository.

## Test-only dependencies (not packaged in the app)

- JUnit `4.13.2` — Eclipse Public License 1.0 (test-only).
- KotlinX Coroutines Test `1.8.1` — Apache-2.0 (test-only).
- AndroidX Test Ext JUnit `1.2.1`, Espresso Core `3.6.1`, Compose UI Test JUnit4 (Compose BOM `2025.02.00`) — Apache-2.0 (test-only).

## Build tools

Gradle `8.10.2`, Android Gradle Plugin `8.8.2`, Kotlin Gradle plugin/Compose compiler plugin `2.1.0`, Android SDK/NDK/CMake/Ninja and JDK are build-time tools and are not bundled in the app source archive or APK beyond the compiled artifacts of the libraries listed above.

## Fonts, icons and media

- No third-party font files are bundled; the UI uses the Android system sans-serif family.
- App vector drawables, launcher icons and the RewireVPN logo/brand artwork are project assets; no third-party icon pack is included.

## License status of Rewire-owned code

Rewire-owned public client source code is licensed under **GPL-3.0-or-later**, copyright **Copyright (C) 2026 Rewire**; see [`LICENSE`](LICENSE), [`COPYRIGHT`](COPYRIGHT) and [`LICENSING.md`](LICENSING.md). Third-party components remain under their respective licenses above. The separate official production APK binary release, corresponding-source archive and notices package are documented in [`OFFICIAL_BINARY_LICENSING.md`](OFFICIAL_BINARY_LICENSING.md).
