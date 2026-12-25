# OpenVPN Profile Import

RewireVPN Open Source accepts **local OpenVPN client profiles** (`.ovpn`) that you own or are authorized to use. No Rewire servers or shared profiles are bundled.

## How to import

1. Place your `.ovpn` file in a location reachable by Android's document picker (Downloads, cloud/file provider, etc.).
2. Open the app → **Locations** → **Import .ovpn profile**.
3. Select the file. It must be UTF-8 text, end in `.ovpn`, and be at most **512 KiB**.
4. On success, the profile appears under **My profiles**. Select it manually, mark it as a favorite, or choose **Automatic** for random selection among imported profiles.
5. Connect and accept Android's VPN permission dialog.

The imported profile is encrypted with an Android Keystore AES-GCM key and stored in app-private storage. To remove a profile, select it, ensure VPN is disconnected, and tap **Remove selected profile**.

## Accepted profile shape

The import validator is intentionally conservative. A profile must be a complete client configuration with server certificate validation:

- `client`
- at least one non-empty `remote <host> [port] [proto]`
- `remote-cert-tls server`

### Allowed directives

`client`, `dev`, `dev-type`, `proto`, `remote`, `remote-random`, `remote-cert-tls`, `verify-x509-name`, `resolv-retry`, `nobind`, `persist-key`, `persist-tun`, `auth`, `auth-nocache`, `cipher`, `data-ciphers`, `data-ciphers-fallback`, `tls-version-min`, `tls-cipher`, `key-direction`, `verb`, `mute`, `keepalive`, `ping`, `ping-restart`, `connect-retry`, `connect-retry-max`, `tun-mtu`, `mssfix`, `route`, `route-delay`, `redirect-gateway`, `dhcp-option`, `pull`, `pull-filter`, `explicit-exit-notify`, `sndbuf`, `rcvbuf`, `disable-dco`, `tls-client`, `hand-window`, `link-mtu`.

### Inline blocks

Inline `<ca>`, `<cert>`, `<key>`, `<tls-auth>`, `<tls-crypt>` and `<tls-crypt-v2>` blocks are allowed (must be non-empty and closed). External references (e.g. `ca ca.crt`, `cert client.crt`, `key client.key`, `tls-auth ta.key`) and all inline arguments are rejected because the app does not resolve local file paths for imported profiles.

### Explicitly rejected / unsupported

- **Username/password authentication:** `auth-user-pass` is **not supported** in this release and is rejected with `Username/password profiles are not supported yet.` The JNI bridge has no secure credential prompt/handoff. Do not embed credentials in the profile as a workaround.
- **Scripts/plugins/runtime hooks:** `plugin`, `script-security`, `up`, `down`, `route-up`, `ipchange`, `client-connect`, `client-disconnect`, `learn-address`, `user`, `group`, `chroot`, `cd`, `config`, `askpass`, `management`, `setenv`.
- **External key/secret stores:** `pkcs12`, `secret`, `crl-verify`, `extra-certs`, `dh`, `http-proxy-user-pass`, `tls-export-cert`, and local file references.
- **Unknown directives:** anything outside the allowlist is rejected rather than silently ignored.
- Profile file compression/directives not in the allowlist are rejected.
- `auth-user-pass` even without an argument is rejected.

### Validation limits

`ProfileValidator` is a conservative pre-check, not a full OpenVPN parser. The native OpenVPN engine still parses the profile and performs TLS/certificate verification when you connect. If the native engine rejects a profile or your server requires an unsupported option, the connection will fail with an error; no profile modification is attempted automatically.

## Security notes

- Only import profiles from sources you trust; a malicious server/profile can expose your traffic to that server operator.
- The profile name shown in the UI is derived from the imported filename (truncated to 120 characters); avoid putting secrets in filenames.
- Profile content is never logged by the open-source edition and is cleared from temporary buffers where practical. Clearing app data/uninstalling removes local profiles.
- Username/password authentication is deferred to a future release with a secure credential UI and JNI handoff; do not bypass the validator.
