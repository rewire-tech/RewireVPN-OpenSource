# Known Limitations and Honest Verification Scope

This is a final-review candidate for the open-source edition. Limitations are documented rather than hidden.

## Runtime and testing

- **No new physical-device VPN tunnel test.** The owner explicitly approved skipping repeated physical-device VPN testing and the full production regression matrix for this modified edition. Previous v0.9.0 production device evidence applies only to unchanged components and does not verify the community package, local profile storage/import, or removed-gate flows on a device.
- **No device-level test of `EncryptedProfileStore`/SAF import** was performed for this edition. The implementation compiles and the validator has JVM tests; Keystore AES-GCM storage, document picker behavior and actual tunnel connections with imported profiles remain unverified on hardware.
- **No emulator/physical device available** in the preparation environment; screenshots of the modified edition were not captured. No screenshots are fabricated.
- **No network-free cold build was performed.** Independent-copy verification reused publicly obtainable pinned native archives cached locally and a pre-populated Gradle dependency cache. See the release build-verification report for exact commands/results; a cache-free build on a fresh machine is expected to work with public repositories but was not executed offline.
- **Linux/macOS native build not validated.** Native PowerShell build scripts are validated on Windows; Linux paths are not adapted/tested. CI uses a Windows runner.
- **Linux/macOS native scripts were not validated.** GitHub Actions CI was executed successfully on the private GitHub repository (Gitleaks secret scan + Windows Android native build/tests/lint/debug APK, run `51776858610`); CI uses `windows-latest` and documents native prerequisites.
- **ARM32 and Android 8.0 (API 26) runtime** are build/unit-test verified only; no corresponding physical hardware/OS was tested.
- **Older Android/low-RAM blur fallback, three-button navigation, large-font, reduce-motion, TalkBack/accessibility scanner** were not re-exercised on this modified edition; the approved UI is unchanged from v0.9.0 where those limitations were also documented.
- **Play Protect side-load flow** not repeated for this edition.
- **Full v0.8.0/v0.9.0 functional matrix** (lockdown traffic blocking/recovery, per-app split-tunnel IP routing, cellular data warning, browser fallback gate path, physical Quick Settings tile, network interruption recovery, rapid switch matrix) was not repeated; gate code was removed and other core code is preserved from v0.9.0 with unit tests.

## Feature limitations

- **Username/password authentication deferred.** `auth-user-pass` profiles are explicitly rejected by `ProfileValidator`; the JNI bridge has no secure credential UI/handoff. No bypass is provided.
- **Restricted profile allowlist.** External file references, scripts/plugins, management interfaces, PKCS#12, `config`/`cd`, unknown directives and profiles without `remote-cert-tls server` are rejected. See `docs/PROFILE_IMPORT.md`.
- **Locations latency probing unavailable for local profiles.** The local profile model has no separate server hostname/port inventory (and no Rewire catalog), so the app does not perform TCP latency probes or show latency badges for imported profiles. Live traffic, session duration, exit IP/HTTPS probe and speed tests remain available.
- **No server inventory, favorites sync, announcements, maintenance flags from backend, or dynamic remote server discovery.** Everything is local; "My profiles" is the only group.
- **No in-app remote update service.** Settings only reports the installed build and directs users to their distribution source; no APK download/install logic or install-packages permission remains.
- **No backend integration.** No Laravel/Filament API, account, registration, telemetry, social unlock gate or production VPN profiles are included. The public app makes no request to any private Rewire API or release CDN for its core operation.
- **Optional public endpoints are external services:** `speed.cloudflare.com`, `api.ipify.org`, selected DNS providers and your own VPN server. Their availability/privacy terms are outside this project's control.

## Licensing / publication

- **Final license applied.** Rewire-owned public client source is licensed under GPL-3.0-or-later, Copyright (C) 2026 Rewire (`LICENSE`, `COPYRIGHT`). Third-party notices/license texts are preserved in `THIRD_PARTY_NOTICES.md` and `licenses/`.
- **Production APK licensing resolved separately.** The official production binary release (`v0.9.0-official-apks`) distinguishes the official `com.tahmidx.vpn` APKs from this gate-free community source and attaches the corresponding production source archive + third-party notices package; see `OFFICIAL_BINARY_LICENSING.md`.
- **Repository is public** at [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource) with releases `v0.9.0-oss` (open-source source) and `v0.9.0-official-apks` (official production binaries).
- **Source CDN URL is not live/verified yet.** The source archive still requires owner CDN upload and live URL/checksum verification; website download actions stay disabled until configured and verified.
- **Brand/mark use** is governed by `TRADEMARKS.md`; modified redistributions must not imply official endorsement or use the production package ID.
