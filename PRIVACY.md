# Privacy Policy — RewireVPN Open Source

This policy describes the open-source edition (`com.tahmidx.vpn.community`), not the official production app or website. The public edition is designed to operate without a Rewire account, backend or analytics service.

## Data the app stores on your device

- **Imported OpenVPN profiles** — encrypted with an Android Keystore-managed AES-GCM key and stored in app-private storage (`EncryptedProfileStore`). Profile text is not logged and not placed in preferences.
- **App preferences** — theme, Reduce Motion, selection mode, favorite profile IDs, last connected profile ID, DNS/ad-block/split-tunnelling choices and gate-free local build settings via Android DataStore.
- **Usage analytics** — local traffic totals (download/upload bytes, connected duration, daily/per-profile breakdown) stored in app-private DataStore. Collected from the VPN tunnel interface (`tun0`) byte counters only. No packet contents, destinations or browsing history are recorded.
- **Speed-test history and live traffic samples** — stored in memory for the live graph and locally for the bounded speed-test history. Speed-test results include measured Mbps, latency/jitter, path label, endpoint hostname, exit IP/server label and timestamp.
- **VPN connection state** — in memory/app-private state for the foreground service and Quick Settings tile.

No analytics SDK, advertising SDK, crash reporter, account system or tracking identifier is included. `android:allowBackup="false"` prevents Android cloud backup of app data.

## Network connections

The open-source edition does not contact any Rewire backend, Laravel API, release service or update server. It contacts only endpoints needed for user-facing functions:

- **Your VPN server** — the remote host in the OpenVPN profile you imported, via the OpenVPN 3 engine.
- **Speed Test / network-path verification** — public HTTPS endpoints at `speed.cloudflare.com` (download/upload/latency) and `api.ipify.org` (public exit IP echo) only when you explicitly start a speed test or the app refreshes its egress information. No credentials are sent; HTTP caching is disabled.
- **DNS** — the DNS server pushed by your VPN profile, or a DNS provider you explicitly choose (built-in provider catalog/custom DNS). DNS queries are handled by that resolver; the app does not log them.
- **External links** — optional community links in Settings (Facebook, YouTube, Telegram, WhatsApp) open your browser/app only when you tap them; the app does not track those visits and they are not required for VPN access.

No browsing history is stored. Live traffic display uses only tunnel interface counters and a bounded in-memory sample buffer.

## Data sharing and retention

- We do not collect or share your data with Rewire; there is no server-side account or telemetry.
- Data remains on the device until you delete profiles/clear usage/clear app data or uninstall the app. Android Keystore keys are app-scoped and are not included in backups.
- Your VPN server operator and DNS/speed-test endpoint operators have their own privacy practices.

## Children and sensitive data

This developer tool is not directed at children. Do not import profiles containing credentials or keys you are not authorized to use.

## Contact

For privacy questions, use the published issue/maintainer channel of [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource) once the repository is published. Do not post private profiles or keys publicly. See `SECURITY.md` for vulnerability reporting.
