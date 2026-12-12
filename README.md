<img src="assets/icon.svg" width="64" height="64" alt="Doomie">

# Doomie

**[Doomie](https://github.com/danielbolivar/doomie)** is a native Android client for Hermes, built in **Kotlin + Jetpack Compose** with the **Tinta** monochrome design system (Auto, Dark & Light) and distributed directly via **GitHub Releases** with SHA-256 verified in-app self-updates.

## Highlights

- **Tinta Design System (Auto · Dark · Light)** — calm monochrome ink-and-paper surfaces, restrained typographic hierarchy, tactile spring motion, floating **Plano Tinta** morph dock (`All · Agents · Groups · Projects` + `+`), **Carpeta Mate** project folders, and animated per-agent buddies that bring color and personality to every row.
- **Native Hermes Gateway Client (`/api/ws`)** — direct HTTPS/WSS connection to your Hermes gateway (`:9120`) over Tailscale or LAN: custom agent profiles with 8 animated buddy silhouettes, multi-agent group chats with live roster & `@mentions`, project workspaces, canonical **Bot Chat** sync across devices, and a **session history picker** for Telegram, routines, and Desktop threads.
- **Quiet, High-Craft Chat** — animated header status (`Thinking…` / `Writing…`), inline monochrome thinking indicator directly on canvas, 1-level expandable tool activity rail (no nested dropdowns), unified single-pill composer with inline `Stop` / `Steer`, rich Markdown + code copy + attachments.
- **Inline Voice Dictation & On-Device Parakeet v3 STT** — responsive live audio waveform inside the chat composer with selectable **Hermes server** or private offline **Parakeet v3** (`sherpa-onnx`, Spanish & English) transcription right on your phone.
- **1-Tap Approvals with High-Risk Guardrails** — soft amber waiting indicators, thumb-friendly approval cards where `risk: high` actions expose only *Yes, this once* and *No* (never *This session* or *Always*), plus interactive `clarify`, `sudo`, and `secret` prompts.
- **Private Background Alerts & Phone Capabilities** — hardware-backed Tink Keystore credential storage, direct background sync & daily brief alerts, optional UnifiedPush E2EE notifications, Glance home-screen widget, Quick Settings Tile, and opt-in phone capabilities (alarms, timers, reminders, calendar).
- **SHA-256 Verified Self-Updates** — automatic release check against GitHub Releases (`ETag`), mandatory `SHA256SUMS.txt` verification, and seamless in-app `PackageInstaller` upgrades.

## Modules

- **`:core:model`** — domain models, smart timestamp formatting, pinning & sorting logic, theme modes, approval guardrails, and capability models.
- **`:core:protocol`** — Ktor/OkHttp server discovery (`/api/health`, `/api/auth/providers`, password/PKCE auth, `/api/webapp/socket-ticket`) and OpenRPC 2.0 WebSocket client (`/api/ws`) with `replay_epoch`/watermark recovery.
- **`:core:database`** — Room offline cache for profiles, groups, sessions, messages, and `sync_watermarks`.
- **`:core:updater`** — GitHub Releases API client, `SHA256SUMS.txt` verifier, and `PackageInstaller` / `FileProvider` installer.
- **`:app`** — Jetpack Compose + Material 3 **Tinta** UI (`Connect`, `Home`, `Project`, `Chat`, `Settings`), bundled `Plus Jakarta Sans` & `JetBrains Mono` fonts, Predictive Back navigation, Tink Keystore vault, `VoiceStreamEngine`, `ParakeetOnDeviceStt`, background sync worker, Glance widget, and Quick Settings tile.

## Build locally

```bash
./gradlew test lintDebug :app:assembleDebug
```

Debug APKs are output to `app/build/outputs/apk/debug/app-debug.apk` and built automatically by [GitHub Actions CI](.github/workflows/ci.yml) (`doomie-debug-apk`). Tagging `v*` triggers [GitHub Releases](.github/workflows/release.yml) publishing `doomie-<version>-release.apk` and `SHA256SUMS.txt`.

## Docs

- **[01 · Hermes Connectivity & Protocol](docs/01-hermes-connectivity.md)**
- **[02 · Android Tech Stack, Architecture & Updates](docs/02-tech-stack-architecture.md)**
- **[03 · Design System & UX Spec](docs/03-design-system-ux.md)**

## License

[MIT](LICENSE)
