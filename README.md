<img src="assets/icon.svg" width="64" height="64" alt="Doomie">

# Doomie

**Doomie — the Android companion for Hermes Agent.** A native, minimalist, and tactile Android app built in **Kotlin + Jetpack Compose** with the **Midnight Mint** visual language and distributed directly through **GitHub Releases** (`danielbolivar/hermes-android`) with SHA-256 verified in-app self-updates.

## Highlights

- **Effortless messenger-style Home** — flat, airy chat list with live search, `All · Agents · Groups · Projects` filters, **Pin / Unpin** for any agent, group, or project, and a chunky bottom-right **Talk** FAB with your **pinned default Talk agent** (long-press to switch).
- **Real Hermes 1.0.x OpenRPC (`/api/ws`)** — direct HTTPS/WSS connection to your Hermes gateway (`:9120`) over Tailscale or LAN: `profiles.*` (Agents), `groups.*` (multi-bot Group Chats with participant roster & `@mentions`), `projects.*` (Projects & sessions), streaming tokens, collapsible thinking/tool steps, `session.interrupt` & `session.steer`, and lossless `replay_epoch`/watermark reconnection.
- **1-Tap Approvals with High-Risk Guardrail** — clean Midnight Mint approval cards with thumb-friendly actions; `risk: high` commands surface an explicit warning and expose only *Yes, this once* and *No* (never *This session* or *Always*), alongside interactive `clarify`, `sudo`, and `secret` prompts.
- **Voice-First Mode & Quick Access** — reactive Midnight Mint buddy, live & batch STT (`WS /api/audio/transcribe-stream` + `POST /api/audio/transcribe` Parakeet-compatible fallback), low-latency `AudioTrack` TTS (`WS /api/audio/speak-stream`) with instant barge-in, plus a **Glance** home-screen widget and **Quick Settings Tile** (`Talk · Doomie`).
- **Hardware-Backed Security & E2EE Alerts** — Google Tink + Android Keystore/StrongBox credential encryption, optional UnifiedPush + `hermes-mobile-app-connector` AES-256-GCM actionable notifications, and opt-in phone capabilities (alarms, timers, reminders, calendar).
- **GitHub-Only In-App Updates** — automatic release check against `danielbolivar/hermes-android` GitHub Releases (`ETag`), mandatory `SHA256SUMS.txt` verification, and seamless `PackageInstaller` updates (Obtainium-friendly too).

## Architecture

- **`:core:model`** — pure Kotlin domain models, pinning & sorting logic, approval risk guardrails, interactive prompt & capability models.
- **`:core:protocol`** — Ktor/OkHttp HTTP discovery (`/api/health`, `/api/auth/providers`, password/PKCE auth, `/api/webapp/socket-ticket`) and OpenRPC 2.0 WebSocket client (`/api/ws`) with `replay_epoch`/watermark recovery.
- **`:core:database`** — Room offline cache for profiles, groups, sessions, messages, and `sync_watermarks`.
- **`:core:updater`** — GitHub Releases API client (`danielbolivar/hermes-android`), `SHA256SUMS.txt` verifier, and `PackageInstaller` / `FileProvider` installer.
- **`:app`** — Jetpack Compose + Material 3 Midnight Mint UI (`Connect`, `Home`, `Project`, `Chat`, `Voice`, `Settings`) with bundled `Plus Jakarta Sans` & `JetBrains Mono` fonts, Predictive Back navigation, Tink Keystore vault, `VoiceStreamEngine`, UnifiedPush E2EE notifications, Glance widget, and Quick Settings tile.

## Build locally

```bash
./gradlew test lintDebug :app:assembleDebug
```

Debug APKs are output to `app/build/outputs/apk/debug/app-debug.apk` and also built automatically by [GitHub Actions CI](.github/workflows/ci.yml) (`doomie-debug-apk`). Tagging `v*` triggers [GitHub Releases](.github/workflows/release.yml) publishing `doomie-<version>-release.apk` (or `-unsigned.apk`) and `SHA256SUMS.txt`.

## Docs & Prototype

- **[01 · Hermes 1.0.x Connectivity & Protocol](docs/01-hermes-connectivity.md)**
- **[02 · Android Tech Stack, Architecture & GitHub Updates](docs/02-tech-stack-architecture.md)**
- **[03 · Midnight Mint Design System & UX Spec](docs/03-design-system-ux.md)**
- **[Interactive Prototype](docs/prototype/index.html)** (self-contained HTML)

## License

[MIT](LICENSE)
