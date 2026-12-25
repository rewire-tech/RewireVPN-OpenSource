# Dependency and License Inventory

Inventory basis: `app/build.gradle.kts` and the resolved `releaseRuntimeClasspath` from Gradle 8.10.2 (offline run on 2026-12-25). Native versions are from `third_party/manifest.json` and the pinned archives. No dependency license is inferred solely from a package name; native files were checked against their actual upstream license files.

## Direct Android/Gradle dependencies

| Scope | Coordinate | Version | License |
|---|---|---|---|
| Plugin | `com.android.application` | `8.8.2` | Apache-2.0 |
| Plugin | `org.jetbrains.kotlin.android` / `.plugin.compose` / `.plugin.serialization` | `2.1.0` | Apache-2.0 |
| Wrapper | Gradle | `8.10.2` | Apache-2.0 |
| Implementation | `androidx.compose:compose-bom` | `2025.02.00` | Apache-2.0 |
| Implementation | `androidx.core:core-ktx` | `1.15.0` | Apache-2.0 |
| Implementation | `androidx.lifecycle:lifecycle-runtime-ktx` | `2.8.7` | Apache-2.0 |
| Implementation | `androidx.lifecycle:lifecycle-runtime-compose` | `2.8.7` | Apache-2.0 |
| Implementation | `androidx.lifecycle:lifecycle-viewmodel-ktx` | `2.8.7` | Apache-2.0 |
| Implementation | `androidx.lifecycle:lifecycle-viewmodel-compose` | `2.8.7` | Apache-2.0 |
| Implementation | `androidx.datastore:datastore-preferences` | `1.1.2` | Apache-2.0 |
| Implementation | `androidx.activity:activity-compose` | `1.10.0` | Apache-2.0 |
| Implementation | `androidx.compose.ui:ui` / `ui-tooling-preview` | `1.7.8` | Apache-2.0 |
| Implementation | `androidx.compose.material3:material3` | `1.3.1` | Apache-2.0 |
| Implementation | `com.squareup.okhttp3:okhttp` | `4.12.0` | Apache-2.0 |
| Implementation | `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.7.3` | Apache-2.0 |
| Test | `junit:junit` | `4.13.2` | EPL-1.0 (test-only) |
| Test | `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.8.1` | Apache-2.0 |
| Android test | `androidx.test.ext:junit`, `espresso-core`, Compose `ui-test-junit4` | `1.2.1`, `3.6.1`, BOM | Apache-2.0 |
| Debug | `androidx.compose.ui:ui-tooling`, `ui-test-manifest` | `1.7.8` | Apache-2.0 |

Removed during standalone cleanup: Retrofit `2.11.0`, `retrofit2-kotlinx-serialization-converter` (converter dependency), private network catalog/API code, private branding downloader and APK updater. OkHttp remains as the legitimate HTTPS transport for the public speed-test/egress probes.

## Resolved runtime transitive components (from Gradle report)

- `androidx.activity:activity{,-ktx,-compose}:1.10.0`
- `androidx.annotation:annotation{,-experimental,-jvm}:1.8.1/1.4.1`
- `androidx.arch.core:core-{common,runtime}:2.2.0`
- `androidx.autofill:autofill:1.0.0`
- `androidx.collection:collection{,-jvm,-ktx}:1.4.4`
- `androidx.compose.animation:animation{,-android,-core,-core-android}:1.7.8`
- `androidx.compose.foundation:foundation{,-android,-layout,-layout-android}:1.7.8`
- `androidx.compose.material:material-icons-core{,-android}:1.7.8`, `material-ripple{,-android}:1.7.8`
- `androidx.compose.material3:material3{,-android}:1.3.1`
- `androidx.compose.runtime:runtime{,-android,-saveable,-saveable-android}:1.7.8`
- `androidx.compose.ui:ui{,-android,-geometry,-geometry-android,-graphics,-graphics-android,-text,-text-android,-tooling-preview,-tooling-preview-android,-unit,-unit-android,-util,-util-android}:1.7.8`
- `androidx.concurrent:concurrent-futures:1.1.0`
- `androidx.core:core{,-ktx}:1.15.0`
- `androidx.customview:customview-poolingcontainer:1.0.0`
- `androidx.datastore:datastore{,-android,-core,-core-android,-core-okio,-core-okio-jvm,-preferences,-preferences-android,-preferences-core,-preferences-core-jvm,-preferences-external-protobuf,-preferences-proto}:1.1.2`
- `androidx.emoji2:emoji2:1.3.0`, `androidx.graphics:graphics-path:1.0.1`, `androidx.interpolator:interpolator:1.0.0`
- `androidx.lifecycle:lifecycle-common{,-java8,-jvm}`, `-livedata-core`, `-process`, `-runtime{,-android,-compose,-compose-android,-ktx,-ktx-android}`, `-viewmodel{,-android,-compose,-compose-android,-ktx,-savedstate}`: `2.8.7`
- `androidx.profileinstaller:profileinstaller:1.4.0`
- `androidx.savedstate:savedstate{,-ktx}:1.2.1`
- `androidx.startup:startup-runtime:1.1.1`
- `androidx.tracing:tracing:1.2.0`
- `androidx.versionedparcelable:versionedparcelable:1.1.1`
- `com.google.guava:listenablefuture:1.0`
- `com.squareup.okhttp3:okhttp:4.12.0`
- `com.squareup.okio:okio{,-jvm}:3.6.0`
- `org.jetbrains.kotlin:kotlin-stdlib{,-common}:2.1.0`, `kotlin-stdlib-jdk7/jdk8:1.9.10`, `kotlin-android-extensions-runtime`/`kotlin-parcelize-runtime:1.9.22`
- `org.jetbrains.kotlinx:kotlinx-coroutines-{android,bom,core,core-jvm}:1.7.3`
- `org.jetbrains.kotlinx:kotlinx-serialization-{bom,core,core-jvm,json,json-jvm}:1.7.3`
- `org.jetbrains:annotations:23.0.0`

All AndroidX/JetBrains/KotlinX/OkHttp components above are Apache-2.0 except where a platform artifact is otherwise marked (none observed as copyleft). The source archive does not vendor these artifacts; Gradle resolves them from `google()` and `mavenCentral()` per `settings.gradle.kts`.

## Native components

| Component | Pin | Archive SHA-256 | Actual license / selection |
|---|---|---|---|
| OpenVPN 3 Core | `release/3.11.8` / `4f3bdef73245d4ee9e8216c5d65baccc9568f6ef` | `522faf3f7485117423a9c398606062105c4453c11d4d5ebab45e7c209cc3a9ef` | MPL-2.0 selected from `MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception` |
| mbed TLS | `3.6.7` / `068ff080b369adfac81509f9b57b2afabaf82dc5` | `a7e8bcbec0e6f761b4af24f25677626b35f762f68eef79c08677a363212d11f6` | Apache-2.0 selected from `Apache-2.0 OR GPL-2.0-or-later` |
| Asio | `asio-1-24-0` / `147f7225a96d45a2807a64e443177f621844e51c` | `cbcaaba0f66722787b1a7c33afe1befb3a012b5af3ad7da7ff0f6b8c9b7a8a5b` | Boost Software License 1.0 |
| lz4 | `v1.10.0` / `ebb370ca83af193212df4dcbadcc5d87bc0de2f0` | `537512904744b35e232912055ccf8ec66d768639ff3abe5788d90d792ec5f48b` | BSD-2-Clause for `lib/` |
| JsonCpp | `1.9.8` / `8519b8381f3c741ad1421f88237b1deda0b11412` | `51828cf3574281d2b79ec2a1c56a9e4c20cc1103711321ea96384cffb8d2d904` | Public Domain / MIT |

## Assets

- No bundled font files; platform sans-serif is used.
- Launcher icons, vector icons and `ic_home_brand.png` are project assets supplied with RewireVPN (Rewire identity); no third-party icon pack or stock media is included.
- Upstream test certificates/keys in the OpenVPN 3 archive are not vendored or packaged.

## Obligations summary

1. Retain `licenses/` and `THIRD_PARTY_NOTICES.md` in source distributions.
2. Publish/offer the exact MPL-covered OpenVPN 3 source and tracked patch for source or binary distributions; `third_party/manifest.json` records the exact upstream archive and `third_party/openvpn3/patches/` records the modification.
3. Preserve Apache-2.0/BSL/BSD/MIT notices in binary distributions; verify any upstream `NOTICE` files for the exact AAR/JAR artifacts shipped.
4. No final license is yet applied to Rewire-owned code; see `LICENSING.md`.
5. Production APK distribution has separate corresponding-source/notice obligations not satisfied merely by publishing this gate-free edition.
