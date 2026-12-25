# Changelog

All notable changes to the open-source edition are recorded here. This edition is based on RewireVPN v0.9.0 — Rewire Glass 2.0.

## [0.9.0-oss] — 2026-12-25 — Official GPL-3.0-or-later open-source release

### Added / adapted for standalone use

- Public edition application ID `com.tahmidx.vpn.community` (separate from the official `com.tahmidx.vpn` package).
- Encrypted local profile storage (`EncryptedProfileStore`, Android Keystore AES-GCM + app-private `AtomicFile` records).
- Conservative `ProfileValidator` with explicit rejection of unsupported external references, script/plugin directives and `auth-user-pass` username/password profiles.
- Storage Access Framework `.ovpn` import, validation before storage, local profile selection, selected-profile deletion, favorites and Automatic random selection over local profiles.
- `LocalCatalogRepository` as the only catalog/profile source; Home, Quick Settings and profile preparation consume local profiles.
- Local-only build-status dialog; no remote updater, APK downloader, private release backend or `REQUEST_INSTALL_PACKAGES` permission.
- Pinned native build inputs and reproducible PowerShell scripts for `arm64-v8a` and `armeabi-v7a` OpenVPN 3 Core engines, mbed TLS, Asio, lz4 and JsonCpp; 16 KiB ELF load alignment.
- Documentation: README (English/Bengali), build and native build guides, architecture, profile import, known limitations, privacy/security/contribution/conduct/trademark policies, licensing and third-party notices.
- Minimal GitHub Actions CI workflow for secret scanning, unit tests/lint and debug build, with a documented native build path.

### Removed from the public edition

- Mandatory Facebook/YouTube social gate enforcement, gate screen/ViewModel/unlock store, gate domain models/DTOs/defaults, gate-only resources/strings and obsolete gate tests.
- Private Rewire API/backend integration: Retrofit API client/DTOs, network catalog repository, private base URL configuration, branding downloader, backend update manifest/rules/installer and private release-management paths.
- Automatic backend update checks; the settings dialog only reports the installed build and directs users to their chosen distribution source.
- Unused promo widget/avatar assets and gate-only drawables.
- Private production signing configuration remains external; no signing key, keystore or production endpoint is included.

### Preserved from v0.9.0

- Rewire Glass 2.0 visual system and approved UI composition (Home, Locations, Insights, Settings, Privacy/DNS/Split, dialogs, dock), dark/light themes and Reduce Motion.
- OpenVPN 3 native engine/JNI, VpnService lifecycle, connection state machine, Automatic/manual selection, favorites, live traffic monitoring, Data Usage accounting (including the v0.9.0 session traffic baseline fix), Speed Test/History, DNS/custom DNS, Ad blocking, Split tunnelling, Kill Switch/Always-on guidance and Quick Settings tile.
- JVM unit tests adapted to local-only models; obsolete network/gate/update tests removed.

### Known limitations in this candidate

- No new physical-device VPN tunnel test was performed for this modified edition; see `docs/KNOWN_LIMITATIONS.md`.
- Username/password OpenVPN authentication is deferred and rejected explicitly.
- Final license finalized: GPL-3.0-or-later, Copyright (C) 2026 Rewire (`LICENSE`, `COPYRIGHT`); third-party notices preserved. Official production APKs are released separately under `v0.9.0-official-apks` with corresponding source and third-party notices assets (see `OFFICIAL_BINARY_LICENSING.md`).
