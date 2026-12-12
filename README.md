<p align="center">
  <img src="assets/icon.svg" width="76" height="76" alt="Doomie">
</p>

<h1 align="center">Doomie</h1>

<p align="center">
  A calm, native Android companion for your <strong>Hermes</strong> agents.<br>
  Talk by text or voice notes, approve tool runs in a tap, and stay in sync from your phone.
</p>

<p align="center">
  <a href="https://github.com/danielbolivar/doomie/releases/latest"><strong>Download APK</strong></a>
  &nbsp;·&nbsp;
  <a href="docs/">Documentation</a>
  &nbsp;·&nbsp;
  <a href="LICENSE">MIT License</a>
</p>

<br>

<p align="center">
  <img src="assets/screenshots/home-dark.png" width="23%" alt="Home — Dark Tinta" />
  &nbsp;
  <img src="assets/screenshots/chat-voice.png" width="23%" alt="Chat & Voice Notes" />
  &nbsp;
  <img src="assets/screenshots/approvals-light.png" width="23%" alt="Approvals — Light Tinta" />
  &nbsp;
  <img src="assets/screenshots/onboarding.png" width="23%" alt="3-Step Onboarding" />
</p>

<br>

## What is Doomie?

Doomie connects directly to your own **Hermes** server over Wi-Fi or Tailscale so you can work with your AI agents from Android without relying on third-party messaging bridges or web wrappers.

It is designed around **Tinta** — a quiet, monochrome dark & light interface where the chrome stays out of the way and your agents' animated buddies bring warmth and personality to each conversation.

## What you can do

- **Chat with all your agents, groups, and projects** — switch smoothly across *All*, *Agents*, *Groups*, and *Projects*, jump into past Telegram, routine, or Desktop threads, or search everything instantly with highlighted matches.
- **Send fast voice notes** — tap or hold the mic to record, slide to cancel or lock hands-free, and send immediately as a playable voice note with scrubbing and `1x / 1.5x / 2x` speed. Transcribe on your Hermes server or privately offline on your phone with **Parakeet v3** (Spanish & English).
- **Approve actions effortlessly** — review commands right inside the conversation and approve or deny in one tap, with single-use guardrails for high-risk actions and secure prompts for sensitive inputs.
- **Notifications without the noise** — choose whether alerts come from *All agents*, *Default only*, or a *Custom* list, with *Quiet* background sync by default so there is no annoying permanent notification in your shade.
- **Optional phone superpowers** — let your agents set alarms, timers, reminders, or read your upcoming calendar events whenever you opt in.
- **Direct in-app updates** — distributed via GitHub Releases with automatic SHA-256 verification and one-tap upgrades.

## Getting started

1. **Install Doomie** — grab the latest `doomie-*-release.apk` from [GitHub Releases](https://github.com/danielbolivar/doomie/releases/latest).
2. **Pair your Hermes server** — open Doomie and either tap your auto-discovered server on Wi-Fi / Tailscale, scan the QR code (`Hermes Desktop → Mobile` or `hermes mobile pair`), or enter your server address.
3. **Start chatting** — your agents, groups, projects, and active conversations sync right away.

## Documentation

Looking for architecture details, protocol notes, or design specs?

- [Hermes Connectivity & Protocol](docs/01-hermes-connectivity.md)
- [Tech Stack, Architecture & Releases](docs/02-tech-stack-architecture.md)
- [Design System & UX Spec](docs/03-design-system-ux.md)

If you want to build Doomie from source:

```bash
./gradlew test :app:assembleDebug
```

## License

Doomie is open-source software licensed under the [MIT License](LICENSE).
