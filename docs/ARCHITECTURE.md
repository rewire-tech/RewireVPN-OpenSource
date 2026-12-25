# Architecture

RewireVPN Open Source is a single-module Android app (`:app`, application ID `com.tahmidx.vpn.community`, Kotlin namespace `com.tahmidx.vpn`). It keeps the approved Rewire Glass 2.0 UI and VPN core from v0.9.0, with the private backend/catalog and social gate removed.

## Layers

| Layer | Location | Responsibility |
|---|---|---|
| UI (Compose) | `ui/` | Rewire Glass 2.0 screens/components: Home, Locations, Insights (Speed Test, Data Usage, History), Settings, Privacy/DNS/Split, dialogs, floating dock, themes, splash, local build-status dialog. |
| ViewModels/state | `ui/catalog`, `ui/profile`, `ui/privacy`, `ui/settings`, `ui/insights`, `ui/stats`, `ui/locations`, `ui/update` | Catalog/selection UI state, profile preparation (plaintext held briefly in memory), privacy/kill-switch state, live stats, speed-test/usage/history state, local build status. |
| Local data | `data/local/`, `data/` | `EncryptedProfileStore` (Keystore AES-GCM + `AtomicFile`), `ProfileValidator` (import allowlist), `LocalCatalogRepository` (only catalog/profile source), `ServerPreferencesStore` (selection mode, favorites, last server), usage ledger, speed-test history, DNS catalog. |
| Networking | `data/speedtest/`, `data/net/` | Explicit speed-test HTTPS client (Cloudflare) and egress-IP probe (ipify); no private backend or catalog API. |
| VPN core | `vpn/` | `TahmidxVpnService`, `OpenVpn3Engine`, `OpenVpn3Native`, `OpenVpn3TunnelBridge`, `VpnConnectionManager`, `AutoServerSelector`, `QuickConnectRules`, `TunnelPolicy`, traffic rate accumulator, reconnect/switch state machines. |
| Native engine | `app/src/main/cpp`, `third_party/openvpn3` | Debug JNI smoke target; production OpenVPN 3 engine JNI built as `libtahmidx_vpn_engine.so` for ARM64/ARMv7 from pinned public sources. |
| Build | Gradle files, `third_party/*.ps1`, `third_party/manifest.json` | Public dependency repositories, optional external signing, native source download/verify/patch/build, ABI filters. |

## Profile lifecycle

1. UI launches Android SAF `OpenDocument` for `.ovpn` files.
2. `MainActivity` caps the file at 512 KiB, requires `.ovpn` filename and strict UTF-8, wipes the temporary byte buffer, then calls `LocalCatalogRepository.import(name, content)`.
3. `ProfileValidator` checks the allowlist/inline blocks/required client + remote + `remote-cert-tls server`; username/password (`auth-user-pass`) and external file/script/config directives are rejected.
4. `EncryptedProfileStore` encrypts `{"name","content"}` with an Android Keystore AES-256-GCM key and writes an atomic app-private record under a UUID filename. No profile text goes to logs/preferences.
5. `CatalogViewModel` loads local profiles as countries/servers (one synthetic "My profiles" country); selection mode, favorites and last connected ID persist in DataStore.
6. `ProfilePreparationViewModel` reads/decrypts the selected profile into memory and hands a wipeable `CharArray` to `VpnConnectionManager.setPendingProfile`; the service consumes/wipes it when connecting. Plaintext is cleared on selection change/ViewModel clear.
7. Automatic mode uses `AutoServerSelector` + `AutoServerHealth` over eligible local profiles, with bounded retries and recent-failure avoidance; Quick Settings/always-on path `QuickConnect` uses the same local repository and policy.

## VPN core flow

- `MainActivity` requests Android VPN consent (`VpnService.prepare`); only after consent does it start `TahmidxVpnService` with `ACTION_CONNECT`.
- `TahmidxVpnService` is a non-exported `VpnService` protected by `BIND_VPN_SERVICE`, runs in foreground with a connection notification, and serializes commands through `ServicePhaseMachine`.
- `OpenVpn3Engine` wraps the native JNI handle; `OpenVpn3TunnelBridge` implements `TunBuilderBase` callbacks for addresses/routes/DNS/MTU/split tunnelling, failing closed when an Android builder operation fails.
- `TunnelPolicy` carries selected DNS/split policy from preferences just before connection. Split tunnelling uses exactly one of allowed/disallowed package mode; `TunConfigValidation` validates IPs/prefixes/MTU/DNS.
- Live traffic and usage accounting use tunnel-interface (`tun0`) byte counters with `SessionTrafficAccumulator`: first post-connect sample anchors baseline, only real non-negative deltas are accumulated for live totals and persistent usage, counter resets re-baseline. Usage is stored in atomic local DataStore ledgers with local-midnight splitting and bounded retry.
- `RewireTileService` only requests connect/disconnect via the service (or opens the app for consent/missing selection); it does not bypass Android VPN consent.
- Kill Switch/Always-on VPN relies on Android system VPN settings; the privacy screen opens system VPN settings for lockdown recovery and never disables lockdown programmatically.

## What was intentionally removed

- Facebook/YouTube follow gate enforcement, screen, unlock store, domain/DTO fields, gate resources/strings and related tests.
- Private backend API/Retrofit client, DTOs, network catalog repository, branding downloader, backend update manifest/rules/installer, private base URL configuration and `REQUEST_INSTALL_PACKAGES`/updater FileProvider.
- Any automatic backend update check; local build-status dialog only.

## Optional external endpoints

- VPN server in user profile (OpenVPN).
- `speed.cloudflare.com` for speed test; `api.ipify.org` for exit-IP echo.
- Selected public DNS resolver (or server-pushed DNS) for DNS; optional community links in Settings open only on user tap.
