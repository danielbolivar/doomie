<img src="assets/icon.svg" width="64" height="64" alt="hermes-android">

# hermes-android

A native, minimalist, and tactile Android companion app for **Hermes Agent** — built in **Kotlin + Jetpack Compose** with the **Midnight Mint** visual language and distributed directly through **GitHub Releases** (with built-in SHA-256 verified in-app self-updates).

## Highlights

- **Effortless messenger-style Home** — flat, airy chat list with live search, `All · Agents · Groups · Projects` filters, **Pin / Unpin** for any agent, group, or project, and a chunky bottom-right **Talk** FAB with your **pinned default Talk agent** (long-press to switch).
- **Real Hermes 1.0.x OpenRPC (`/api/ws`)** — direct HTTPS/WSS connection to your Hermes gateway (`:9120`) over Tailscale or LAN: `profiles.*` (Agents), `groups.*` (multi-bot Group Chats), `projects.*` (Projects & sessions), streaming tokens, collapsible thinking/tool steps, `session.interrupt` & `session.steer`.
- **1-Tap Approvals with High-Risk Guardrail** — approve or deny tool calls with big thumb-friendly buttons; `risk: high` commands surface an explicit warning and hide *"Always"*.
- **Voice-First Mode** — reactive Midnight Mint buddy, live & batch STT support (compatible with local Parakeet STT / Whisper), 1-tap barge-in, and instant Talk-agent switching.
- **GitHub-Only In-App Updates** — automatic release check against GitHub Releases (`ETag`), mandatory `SHA256SUMS.txt` verification, and seamless `PackageInstaller` updates (Obtainium-friendly too).

## Architecture

- **`:core:model`** — pure Kotlin domain models, pinning & sorting logic, approval risk guardrails.
- **`:core:protocol`** — Ktor/OkHttp HTTP discovery (`/api/health`, `/api/auth/providers`, `/api/auth/ws-ticket`) and OpenRPC 2.0 WebSocket client (`/api/ws`).
- **`:core:updater`** — GitHub Releases API client, `SHA256SUMS.txt` verifier, and `PackageInstaller` / `FileProvider` installer.
- **`:app`** — Jetpack Compose + Material 3 Midnight Mint UI (`Home`, `Chat`, `Voice`, `Settings & Connect`) with offline Demo Mode and live gateway switching.

## Build locally

```bash
./gradlew test :app:assembleDebug
```

Debug APKs are output to `app/build/outputs/apk/debug/app-debug.apk` and also built automatically by [GitHub Actions CI](.github/workflows/ci.yml). Tagging `v*` triggers [GitHub Releases](.github/workflows/release.yml) with `SHA256SUMS.txt`.

## Docs & Prototype

- **[01 · Hermes 1.0.x Connectivity & Protocol](docs/01-hermes-connectivity.md)**
- **[02 · Android Tech Stack, Architecture & GitHub Updates](docs/02-tech-stack-architecture.md)**
- **[03 · Midnight Mint Design System & UX Spec](docs/03-design-system-ux.md)**
- **[Interactive Prototype](docs/prototype/index.html)** (self-contained HTML)

## License

[MIT](LICENSE)
