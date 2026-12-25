# Third-party native dependencies

This directory contains the pinned, checksum-verified build inputs for the OpenVPN 3 Core engine used by RewireVPN Open Source (`arm64-v8a` and `armeabi-v7a`). All downloaded archives, extracted upstream source trees, build trees and installed static libraries are generated locally and excluded from the public source repository/archive.

## Pin and license record

The authoritative machine-readable record is [`manifest.json`](manifest.json).

| Dependency | Pinned version / commit | Archive SHA-256 | Selected license |
|---|---|---|---|
| OpenVPN 3 Core | `release/3.11.8`, commit `4f3bdef73245d4ee9e8216c5d65baccc9568f6ef` | `522faf3f7485117423a9c398606062105c4453c11d4d5ebab45e7c209cc3a9ef` | MPL-2.0 (dual-licensed `MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception`) |
| mbed TLS | `3.6.7`, commit `068ff080b369adfac81509f9b57b2afabaf82dc5` | `a7e8bcbec0e6f761b4af24f25677626b35f762f68eef79c08677a363212d11f6` | Apache-2.0 (dual `Apache-2.0 OR GPL-2.0-or-later`) |
| Asio (standalone) | `asio-1-24-0`, commit `147f7225a96d45a2807a64e443177f621844e51c` | `cbcaaba0f66722787b1a7c33afe1befb3a012b5af3ad7da7ff0f6b8c9b7a8a5b` | Boost Software License 1.0 |
| lz4 | `v1.10.0`, commit `ebb370ca83af193212df4dcbadcc5d87bc0de2f0` | `537512904744b35e232912055ccf8ec66d768639ff3abe5788d90d792ec5f48b` | BSD-2-Clause (`lib/`) |
| JsonCpp | `1.9.8`, commit `8519b8381f3c741ad1421f88237b1deda0b11412` | `51828cf3574281d2b79ec2a1c56a9e4c20cc1103711321ea96384cffb8d2d904` | Public Domain / MIT |

Archive URLs and tag/commit provenance are recorded in `manifest.json`. Build scripts download an archive only when it is absent and always verify the pinned SHA-256 before extraction.

## Local upstream patch

`openvpn3/patches/0001-mbedtls-3.6-client-certificate-hostname.patch` is the only modification applied to the pinned OpenVPN 3 Core source. It records the explicit "no hostname check" decision required by mbed TLS 3.6 for client sessions that rely on OpenVPN `remote-cert-tls` and `verify-x509-name`; certificate-chain and trust verification are unchanged. The patch is idempotently applied by `build-openvpn3-arm64.ps1`.

Under MPL-2.0, the MPL-covered OpenVPN source files and this tracked modification remain available from the pinned upstream URL plus the patch in this directory. License texts and notices are in `../licenses/` and `../THIRD_PARTY_NOTICES.md`.

## Build inputs and outputs

- `downloads/`, `src/`, `build/`, `install/`: local generated directories, excluded by `.gitignore` and absent from the public source archive.
- `openvpn3/CMakeLists.txt`: standalone CMake project building `libtahmidx_vpn_engine.so` and the debug diagnostic `libtahmidx_openvpn3.so`.
- `openvpn3/tahmidx_vpn_engine_jni.cpp`: production JNI bridge (`TunBuilderBase` and engine lifecycle/connect); no profile or credential logging.
- `openvpn3/tahmidx_openvpn3_jni.cpp`: diagnostic-only version/offline config eval wrapper.
- `openvpn3/patches/`: tracked upstream patch(es).

Run the two PowerShell build scripts for each ABI from this directory; see [`../docs/NATIVE_BUILD.md`](../docs/NATIVE_BUILD.md) for prerequisites, commands and verification. The Android Gradle build copies `build/openvpn3-<ABI>/libtahmidx_vpn_engine.so` into the app automatically when present.

No prebuilt native library is required to be present in the public source tree: a clean checkout can rebuild both ARM engines from the pinned public archives. A compiled library or APK does not by itself demonstrate a working VPN tunnel.
