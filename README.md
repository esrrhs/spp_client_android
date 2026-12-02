# spp-client-android

[![Unit Tests](https://github.com/esrrhs/spp_client_android/actions/workflows/unit-test.yml/badge.svg)](https://github.com/esrrhs/spp_client_android/actions/workflows/unit-test.yml)
[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![API](https://img.shields.io/badge/API-26%2B-brightgreen)](https://apilevels.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License](https://img.shields.io/badge/License-MIT%20%2F%20Apache--2.0-blue)](#license)
[![GitHub Stars](https://img.shields.io/github/stars/esrrhs/spp_client_android?style=flat)](https://github.com/esrrhs/spp_client_android)

An Android VPN protocol client based on [SPP](https://github.com/esrrhs/spp).

<a href="https://play.google.com/store/apps/details?id=com.esrrhs.spp.client"><img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png" height="80"></a>

The goal is simple: **route device traffic (including DNS) through your own user-configured SPP or SOCKS5 server for protocol research, weak-network testing, and authorized diagnostics.**

> **Disclaimer & Positioning**:
> - **Authorized Use Only**: This project is intended exclusively for **network protocol research, weak-network connectivity testing, and authorized intranet diagnostics**. It is strictly prohibited for violating local laws and regulations, bypassing billing/accounting/captive-portal systems, or unauthorized network penetration/access.
> - **Pure Empty-Shell Client**: This client ships with **no built-in servers or nodes**, **no built-in regional or circumvention routing rulesets**, and **no one-click subscription import**. All server endpoints, routing rules, and optional language packs must be explicitly provided by the user.
> - **Zero Commercialization**: No paywalls, no advertisements, no affiliate/referral links, and no cryptocurrency donation addresses.

---

## Capabilities

| Capability | Description |
|------|------|
| One-tap VPN | A single switch on the main screen to start/stop the system VPN |
| Full-traffic capture | `0.0.0.0/0` (IPv6 optional) is captured via TUN |
| DNS over proxy | System DNS points to a virtual address; queries are resolved through the configured upstream via SOCKS5/UDP ASSOCIATE |
| SPP & SOCKS5 upstreams | Runs a local `socks5_client` for SPP tunnels or connects directly to a user-configured SOCKS5 server |
| Generic split routing | Optional LAN/private-range bypass, plus **user-imported** IPv4/IPv6 CIDR lists and domain direct rules (none bundled) |
| Custom language packs | Built-in English UI only; users can optionally import an external `.json` language pack in Settings |
| Per-app routing | Allow-list or deny-list mode per installed app (the app itself is always excluded) |
| Profiles & sharing | Multiple manual server profiles, import/export via JSON files, QR code, or `spp://` links |
| Traffic & history | Live up/down rate and totals, per-connection history, and native logs for troubleshooting |
| Self-check | Built-in connectivity, DNS-leak and tunnel checks, plus real end-to-end latency measurement |
| Trusted Wi-Fi | Pause the data plane on chosen SSIDs and resume automatically when leaving |
| Start on boot | Optionally reconnect automatically after reboot (system always-on VPN is configured in system settings) |
| Loop prevention | `addDisallowedApplication(own package name)` excludes the app from the VPN, so SPP outbound traffic bypasses the TUN |

**Out of scope:** built-in servers/nodes, subscription URLs, built-in regional rulesets, managing the system always-on VPN switch on the user's behalf (Android does not allow apps to enable it), and RICMP (unavailable without root).

---

## Architecture

```
  App UI (switch / config)
        │
        ▼
  SppVpnService extends VpnService
        │  Builder.establish() → TUN fd
        │  addRoute(0.0.0.0/0) + addDnsServer(virtual DNS)
        ▼
  ┌─────────────────────────────────────────┐
  │  tun2socks (hev-socks5-tunnel)          │
  │  IP packets ↔ local SOCKS5 (incl. UDP)  │
  └─────────────────┬───────────────────────┘
                    │ 127.0.0.1:local SOCKS port
                    ▼
  ┌─────────────────────────────────────────┐
  │  RuleSocksServer (optional local split) │
  │  Applies user-imported CIDR/domain rules│
  └─────────────────┬───────────────────────┘
                    │
                    ▼
  ┌─────────────────────────────────────────┐
  │  SPP socks5_client (libspp.so process)  │
  │  -type socks5_client -server ...        │
  │  The whole app is excluded from the VPN │
  │  via addDisallowedApplication, so      │
  │  outbound sockets bypass the TUN        │
  └─────────────────┬───────────────────────┘
                    │ SPP tunnel (tcp/rudp/kcp/quic…)
                    ▼
              SPP Server
```

Data-plane responsibilities:

1. **System layer**: `VpnService` creates the virtual interface and feeds traffic into the TUN.
2. **Stack-conversion layer**: `hev-socks5-tunnel` converts IP/TCP/UDP into SOCKS5; DNS also travels as UDP/53 via UDP ASSOCIATE.
3. **Rule layer (optional)**: `RuleSocksServer` applies LAN bypass and any user-imported CIDR/domain direct rules.
4. **Tunnel layer**: the SPP client encrypts SOCKS5 traffic and sends it to the user's server, which accesses the network and resolves DNS.

---

## Relationship to Existing Repositories & External Links

> **External Links**: Third-party or community repositories linked in this document are independent — *Third-party project, not audited or maintained by this repo.*

| Repository | Role |
|------|------|
| [esrrhs/spp](https://github.com/esrrhs/spp) | Core SPP protocol and server/client implementation (Third-party project, not audited or maintained by this repo) |
| [esrrhs/spp-shadowsocks-plugin-android](https://github.com/esrrhs/spp-shadowsocks-plugin-android) | Prior cross-compilation / packaging reference for `libspp.so` on Android (Third-party project, not audited or maintained by this repo) |
| [heiher/hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) | Native TUN-to-SOCKS5 engine (Third-party project, not audited or maintained by this repo) |
| **This repository** | Standalone Android client: `VpnService` + Compose UI + `tun2socks` + embedded SPP client |

---

## User-Loaded Modules (Routing Rules & Language Packs)

The client contains **zero built-in routing rulesets** and **English-only built-in UI strings**. Users can load their own modules from **Settings**:

### 1. Custom Routing Rules (`.txt`)

- **Direct Domain List (`.txt`)**: One domain per line (`example.com`, `.example.com`, or `*.example.com`); blank lines and `#` comments are ignored. Users can import a `.txt` file or type rules in Settings.
- **Custom CIDR List (`.txt`)**: One IPv4 or IPv6 CIDR per line (e.g. `10.0.0.0/8`, `198.51.100.0/24`, `2001:db8::/32`); blank lines and `#` comments are ignored. Enabled per profile via **Direct for custom CIDRs**.

### 2. Custom Language Pack (`.json`)

Import a `.json` file in **Settings → Language pack** to override any string key in `app/src/main/res/values/strings.xml`. Both formats are supported:

- **With metadata**:
  ```json
  {
    "name": "My Language Pack",
    "strings": {
      "app_name": "SPP Client",
      "settings_title": "Settings"
    }
  }
  ```
- **Flat key-value map**:
  ```json
  {
    "app_name": "SPP Client",
    "settings_title": "Settings"
  }
  ```

You can clear the loaded language pack at any time to reset back to built-in English.

---

## User Flow

1. Install the APK and open the app.
2. Add a server profile manually (or import via file / QR / `spp://` link) with `server`, `proto`, `key`, and optionally `encrypt`, compression, etc.
3. Tap "Connect" → approve the system VPN authorization prompt.
4. A foreground notification shows the connection status.
5. Tap again to disconnect.

Server example:

```bash
./spp -type server -proto tcp -listen :8888 \
  -key 'your-auth-key' -encrypt 'your-encrypt-key'
```

---

## Technology Choices

| Layer | Choice | Reason |
|------|------|------|
| Language / UI | Kotlin + Jetpack Compose | Modern Android UI toolkit |
| VPN | `android.net.VpnService` + Foreground Service | Official Android VPN API (`specialUse` FGS on Android 14+) |
| TUN→SOCKS | [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) *(Third-party project, not audited or maintained by this repo)* | Lightweight native TUN-to-SOCKS5 engine with UDP/DNS support |
| SPP embedding | Go cross-compilation packaged as `libspp.so` in `jniLibs` | Runs the upstream SPP binary via `exec` without modifying SPP source |
| Config storage | DataStore | Lightweight local persistence |
| Minimum SDK | API 26+ | Covers mainstream Android devices |

---

## Repository Layout

```text
spp_client_android/
├── README.md                 # This file
├── IMPLEMENTATION_PLAN.md    # Historical phased implementation notes
├── app/                      # Android app (Kotlin + Compose)
│   └── src/main/
│       ├── java/com/esrrhs/spp/client/   # ui/ vpn/ spp/ tun/ proxy/ data/ util/
│       ├── java/hev/htproxy/             # hev JNI binding class (do not rename)
│       ├── jniLibs/                      # Native artifacts (gitignored)
│       └── res/values/strings.xml        # Built-in English strings only
├── gradle/                   # Wrapper + version catalog
└── scripts/                  # build_spp.sh / build_hev.sh / build_native.sh
```

`third_party/` (spp and hev-socks5-tunnel sources) is cloned by the build scripts on first run and is not committed.

---

## Development Environment

- JDK 17+
- Android SDK (compileSdk 37.2 / NDK r27+ / cmake)
- Go 1.26+

```bash
# 1. Build native artifacts (clones spp / hev-socks5-tunnel and cross-compiles on first run)
./scripts/build_native.sh

# 2. Run unit tests & build debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Default ABIs are `arm64-v8a` + `x86_64` (matching `abiFilters`); extend with `SPP_ABIS` / `HEV_ABIS`.

### Release Signing

Create `keystore.properties` in the project root (gitignored):

```properties
storeFile=/absolute/path/to/your.jks
storePassword=******
keyAlias=spp
keyPassword=******
```

Then `./gradlew :app:assembleRelease` produces a signed APK; if the file is missing, it produces an unsigned APK.

---

## License

MIT / Apache-2.0 (see repository license terms).
