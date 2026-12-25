# Licensing

Status: **final license approved and applied for Rewire-owned public client code; third-party notices preserved; official production binary source/notice obligations resolved through the separate official binary release.**

## Final project license

- **License:** GNU General Public License v3.0 or later (`GPL-3.0-or-later`, SPDX: `GPL-3.0-or-later`).
- **Copyright notice:** `Copyright (C) 2026 Rewire`.
- **Full license text:** [`LICENSE`](LICENSE) (GNU GPL v3, 29 June 2007; verbatim).
- **Copyright/notice statement:** [`COPYRIGHT`](COPYRIGHT).
- Applies to original Rewire-owned source code in this repository unless a file states otherwise. Third-party components remain under their own licenses and notices.

### Ownership and compatibility verification basis

- **Ownership:** verified through the authorized Rewire project owner/repository account `rewire-tech` instruction that Rewire-owned client code is to be released under GPL-3.0-or-later with `Copyright (C) 2026 Rewire`. Rewire-owned project source files were checked and contain no conflicting third-party copyright/license headers; third-party files/dependencies remain separately identified.
- **Compatibility:** GPL-3.0-or-later is compatible with all distributed components actually used: OpenVPN 3 Core under its MPL-2.0 option (MPL-2.0 is compatible with GPLv3 when MPL file-level source/notice obligations are met; no incompatible-secondary-license marker found in the pinned upstream source), mbed TLS under Apache-2.0, Asio under BSL-1.0, lz4 `lib/` under BSD-2-Clause, JsonCpp under Public Domain/MIT, and AndroidX/Kotlin/KotlinX/OkHttp under Apache-2.0. GPLv2 would be incompatible with Apache-2.0; AGPL was unnecessary. See [`docs/DEPENDENCY_LICENSE_INVENTORY.md`](docs/DEPENDENCY_LICENSE_INVENTORY.md).

## Third-party notices

All third-party attribution and license texts are preserved without change:

- [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)
- [`docs/DEPENDENCY_LICENSE_INVENTORY.md`](docs/DEPENDENCY_LICENSE_INVENTORY.md)
- [`licenses/`](licenses/) — OpenVPN 3 `MPL-2.0.txt`, `openvpn3-LICENSE.md`, `openvpn3-openssl-exception.txt`; mbed TLS `mbedtls-LICENSE.txt` + `Apache-2.0.txt`; Asio `asio-LICENSE_1_0.txt` + `asio-COPYING.txt`; lz4 `lz4-LICENSE.txt`; JsonCpp `jsoncpp-LICENSE.txt`.
- OpenVPN 3 Core archive URL, SHA-256 and the tracked modification (`third_party/openvpn3/patches/0001-mbedtls-3.6-client-certificate-hostname.patch`) remain in `third_party/manifest.json` and `third_party/`.

## Official production APK licensing and source-distribution resolution

The official production APKs (`com.tahmidx.vpn`, version `0.9.0`/`11`) are **separate** from the gate-free public client source in this repository (`com.tahmidx.vpn.community`). Their separate licensing/source-distribution obligations are resolved and documented in [`OFFICIAL_BINARY_LICENSING.md`](OFFICIAL_BINARY_LICENSING.md):

- Rewire-owned production app code is released under the same **GPL-3.0-or-later**, `Copyright (C) 2026 Rewire`.
- Exact corresponding production source is published as GitHub Release asset **`RewireVPN-v0.9.0-Official-Source.zip`** (1,696,858 bytes, SHA-256 `f1a19486fdda4bb06aaadd3af8a6df5c12432722f5e9e9ef76101cee253bb541`) on the official binary release, together with its manifest.
- Third-party license texts/notices are delivered as **`RewireVPN-v0.9.0-Official-ThirdPartyNotices.zip`** (39,270 bytes, SHA-256 `2e023b24c70ecdae15652b35f64196a2b50e4644d7618a5f773d591bea435123`) and included in the corresponding source archive.
- The original production APKs and original `SHA256SUMS.txt` are attached unchanged; no APK was rebuilt, modified, renamed or re-signed.
- The production backend is separate server-side software not packaged in the APK and is not part of the Android client corresponding source.
- No production signing key or operational VPN profile is included in any source/notice asset.

Release URLs:

- Open-source source release: `https://github.com/rewire-tech/RewireVPN-OpenSource/releases/tag/v0.9.0-oss`
- Official production APK release: `https://github.com/rewire-tech/RewireVPN-OpenSource/releases/tag/v0.9.0-official-apks`

## Public distribution requirements

Retain `LICENSE`, `COPYRIGHT`, `THIRD_PARTY_NOTICES.md` and `licenses/` in source/binary distributions; preserve MPL-2.0 source availability and tracked patch; include Apache-2.0/BSL-1.0/BSD-2-Clause/MIT notices in binary distributions. No public repository or release is blocked by licensing after these steps; website/CDN deployment still requires owner upload/configuration and live checksum verification.
