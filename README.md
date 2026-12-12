<img src="assets/icon.svg" width="64" height="64" alt="hermes-android">

# hermes-android

Cliente nativo de Android — táctil, cálido y absurdamente sencillo — para conversar con tus bots de **Hermes Agent** desde el teléfono.

Diseñado para superar por mucho la experiencia web móvil y Telegram: tarjetas grandes para tus bots, aprobaciones de un toque, voz a pantalla completa con *barge-in*, conexión directa por QR/Tailscale y actualizaciones in-app directamente desde GitHub Releases.

## Documentación de diseño y arquitectura

- **[01 · Conectividad y protocolo Hermes 1.0.x](docs/01-hermes-connectivity.md)** — Auditoría de Hermes Agent (`v1.0.2+`), OpenRPC WebSocket (`/api/ws`), perfiles como bots, voz en vivo/lotes, aprobaciones HITL y `hermes-mobile-app-connector`.
- **[02 · Tech stack, arquitectura y distribución GitHub](docs/02-tech-stack-architecture.md)** — Stack nativo Android (Kotlin + Jetpack Compose + Material 3 Expressive), arquitectura modular, auto-updater in-app con verificación SHA-256 sobre GitHub Releases, CI y análisis de licencia.
- **[03 · Sistema de diseño y UX ("Arcilla y papel")](docs/03-design-system-ux.md)** — Dirección de arte, paletas **Crema** y **Noche**, sistema de mascotas **Hermitos** con 8 expresiones ligadas a eventos reales del servidor y flujos táctiles de una mano.
- **[Prototipo interactivo](docs/prototype/index.html)** — Prototipo navegable autocontenido (4 pantallas, temas Crema/Noche, inspector de Hermitos y flujos interactivos).

## Estado

Fase 1 completada: arquitectura, protocolo Hermes 1.0.x, diseño visual y prototipo interactivo.  
Siguiente paso: scaffold del proyecto Kotlin/Compose y conexión real al gateway de Hermes.
