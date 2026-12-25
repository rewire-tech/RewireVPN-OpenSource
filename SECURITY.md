# Security Policy

## Supported version

| Version | Status |
|---|---|
| `0.9.0-oss` (`com.tahmidx.vpn.community`) | Review candidate — security fixes accepted for the open-source edition |
| Official production `0.9.0` (`com.tahmidx.vpn`) | Not maintained in this repository; report through the official RewireVPN channel |

## Reporting a vulnerability

**Please do not open a public issue containing vulnerability details, exploit code, credentials or private keys.**

Once the repository is published at [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource), report vulnerabilities privately through GitHub's Security Advisories for that repository (https://github.com/rewire-tech/RewireVPN-OpenSource/security/advisories/new). Do not open public issues for vulnerabilities and do not send reports to unrelated addresses. Include:

- affected version/commit and component (Kotlin app, JNI/OpenVPN integration, profile import/storage, build scripts, documentation);
- steps to reproduce and impact;
- suggested fix if available;
- whether you consent to credit.

**Never include** real `.ovpn` profiles, private keys, credentials, signing material, production endpoints or personal browsing data in a report. Use synthetic test material.

We aim to acknowledge reports and coordinate a fix/disclosure in good faith; no bug bounty is offered. Please allow reasonable time for a fix before public disclosure.

## Security scope and design notes

- **Profile storage:** `EncryptedProfileStore` encrypts profile JSON with an Android Keystore AES-GCM key (`rewire_local_profiles_v1`) into app-private `AtomicFile` records. Profiles are not written to preferences or logs. Clearing app data or uninstalling removes records and the keystore key is not backed up (`allowBackup=false`).
- **Profile validation:** `ProfileValidator` is a conservative import allowlist. It rejects scripts/plugins, external file references, management interfaces, unknown/sensitive directives and `auth-user-pass` (username/password authentication is deferred because the JNI bridge has no secure credential prompt/handoff). Inline `ca`/`cert`/`key`/`tls-*` blocks are accepted, and a complete client configuration with `remote-cert-tls server` is required. Native OpenVPN parsing and server-certificate verification remain required at connection time.
- **Network scope:** the public edition has no private Rewire API, no account/registration, no remote update/downloader and no analytics/ads SDK. `REQUEST_INSTALL_PACKAGES` and the updater `FileProvider` were removed. Release manifest sets `usesCleartextTraffic=false`, `allowBackup=false`, not debuggable; VPN service is non-exported with `BIND_VPN_SERVICE`, Quick Settings tile requires `BIND_QUICK_SETTINGS_TILE`.
- **VPN controls:** Android VPN consent (`VpnService.prepare`) is always required before starting the service; Kill Switch/Always-on VPN relies on Android system settings; DNS/ad-block/split policy validation runs before connecting and the tunnel builder fails closed if a required Android operation fails.
- **Native engine:** OpenVPN 3 Core, mbed TLS, Asio, lz4 and JsonCpp are built from checksum-pinned public archives. The single tracked OpenVPN patch is documented in `third_party/manifest.json` + `third_party/openvpn3/patches/`; libraries are built with 16 KiB load alignment for newer Android pages. No prebuilt production native binaries are shipped in the source archive.
- **No secrets in repository:** production keystore, passwords, private endpoints and private development paths are excluded. Release signing is optional and external to the repo; see `keystore.properties.example`.

## Out of scope / known limitations

- The modified open-source edition has **not** undergone a new physical-device VPN tunnel test; security correctness of end-to-end tunnels with third-party servers depends on the user's profile/server and was not independently verified here.
- Username/password profiles are rejected; do not bypass the validator or embed credentials in `.ovpn` files.
- Android < 12 / low-RAM / ARM32 hardware compatibility is build/unit-test verified only.
- Production APK source/notice compliance and backend deployment are separate owner responsibilities; see `LICENSING.md`.
