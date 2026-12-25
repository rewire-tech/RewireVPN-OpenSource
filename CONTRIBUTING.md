# Contributing to RewireVPN Open Source

Thank you for helping improve the standalone open-source client. This project is in final v0.9.0-oss release preparation; please keep changes focused and avoid unrelated redesigns or new dependencies without discussion. The public repository target is [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource) (publication pending final license approval).

## Ground rules

- Be respectful and follow [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md).
- **Never commit** credentials, API keys, signing keystores/passwords, real `.ovpn` files, private keys, production endpoints or private development paths.
- Do not add a private backend, mandatory social gate, tracking/analytics or advertising SDK.
- Do not change the public application ID (`com.tahmidx.vpn.community`) without owner approval.
- Preserve Android VPN consent, Kill Switch/Always-on safeguards, DNS/split policy checks and profile validation.
- Keep the public edition free of private production artifacts and signing material.

## Development setup

Follow [`docs/BUILD.md`](docs/BUILD.md). Quick checklist:

1. Install JDK 21, Android SDK platform 35/build-tools 35.0.0, NDK `27.0.12077973`, CMake `3.22.1`, Ninja.
2. Build native engines with `third_party/build-mbedtls-arm64.ps1` and `build-openvpn3-arm64.ps1` for both ABIs (see [`docs/NATIVE_BUILD.md`](docs/NATIVE_BUILD.md)). Required archives are checksum-verified; do not commit extracted upstream trees or binary libraries.
3. Build and test:
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest --offline
   .\gradlew.bat :app:assembleDebug --offline
   ```
4. Use the Gradle wrapper; do not upgrade Gradle, Android Gradle Plugin or Kotlin versions casually. New dependencies need justification, license review and updates to `docs/DEPENDENCY_LICENSE_INVENTORY.md`, `THIRD_PARTY_NOTICES.md` and `licenses/`.

## Pull request expectations

- Explain the problem, the approach and any security/privacy impact.
- Include or update JVM unit tests for pure logic where practical.
- Keep native changes reproducible: update `third_party/manifest.json` pins/checksums and tracked patches if upstream inputs change; never hand-edit generated build outputs.
- Confirm no secrets or private profiles were added (`git diff --check` and a secret scan).
- State honestly what was tested (unit tests, build, device) and what was not.
- Do not claim a physical-device VPN tunnel test unless you actually ran one with your own profile/server.

## Source style

- Kotlin: follow the existing style, four-space indentation, explicit visibility where already used, small composables and pure helpers where practical.
- Jetpack Compose: use the existing Rewire Glass 2.0 tokens/components; prevent unnecessary cards, full-screen blur or continuous animation loops.
- No hardcoded credentials, no logging of profile text/credentials/keys or DNS queries.
- Keep profile plaintext in wipeable buffers where the existing code does, and avoid persisting secrets outside `EncryptedProfileStore`.

## License of contributions

Rewire-owned code licensing is pending owner approval (recommended GPL-3.0-or-later). Do not submit code you cannot license under the eventual approved project license. By contributing you confirm you have the right to submit the change and it contains no third-party code without compatible licensing and attribution. See [`LICENSING.md`](LICENSING.md).

## Security issues

Do not open public issues for vulnerabilities. Follow [`SECURITY.md`](SECURITY.md).
