# Stack Tecnológico, Arquitectura y Pipeline de Build para **Doomie** (`hermes-android`)

> **Documento técnico público (02)** — Evaluación de stack móvil (estándares finales de 2026) para **Doomie — the Android companion for Hermes Agent** (`danielbolivar/hermes-android`), arquitectura modular alineada 1:1 con el protocolo real de **Hermes Agent `1.0.x`** (ver [01-hermes-connectivity.md](./01-hermes-connectivity.md)), pipeline de audio/voz en tiempo real y guía de compilación headless en Linux + CI/CD en GitHub Actions.

---

## 1. Resumen ejecutivo de decisiones

| Decisión | Elección recomendada | Razón principal |
|---|---|---|
| **Stack principal** | **Android Nativo: Kotlin `2.5.0` + Jetpack Compose (`BOM 2026.11.01`) + Material 3 Expressive (`1.5.0`)** | Máxima fluidez (120 Hz), animaciones físicas con resortes (*spring physics*), háptica rica, audio PCM de baja latencia (`AudioRecord`/`AudioTrack`), Widgets (`Glance`), Quick Settings Tile, Foreground Service real y APK ligero (~10–14 MB). |
| **Modularización futura** | **Módulos `:core:model` y `:core:protocol` en Kotlin puro (JVM/KMP-ready)** | Aíslan por completo el contrato OpenRPC de Hermes `1.0.x`: tests unitarios en milisegundos sin emulador y puerta abierta si en el futuro la comunidad quiere un cliente iOS/Desktop compartiendo la capa de red. |
| **Red y Streaming** | **Ktor Client `3.6.2` (motor OkHttp `5.5.1`) + `kotlinx.serialization` `1.13.0`** | Un solo stack basado en Coroutines/`Flow` para REST (`/api/*`), WebSocket JSON-RPC 2.0 (`/api/ws`) y WebSockets binarios PCM (`/api/audio/*`), heredando el pool HTTP/2 y TLS/Tailscale de OkHttp 5. |
| **Persistencia y Secretos** | **Room `2.8.5` (caché offline + watermarks) + Proto DataStore `1.3.0` + Google Tink `1.24.0` (Android Keystore/StrongBox)** | Reemplaza al deprecado `EncryptedSharedPreferences` con cifrado asíncrono sin bloqueos ni corrupción de keysets. |
| **Navegación e Inyección** | **Jetpack Navigation 3 (`1.3.x`) + Koin `4.2.2`** | Backstack declarativo nativo en estado Compose (ideal para Predictive Back y diseños adaptativos) y DI ligera sin penalizar tiempos de build en Linux headless ni CI. |
| **Mascota y Micro-interacciones** | **Compose `Canvas` procedural + `SpringSpec` (base) + soporte sprites `pet.info` + Rive `11.16.3` (opcional)** | Reacción a 120 FPS al volumen real del micrófono (RMS) y a los estados del bot (`idle`, `listening`, `thinking`, `using_tool`, `waiting_approval`, `speaking`, `happy`) con 0 KB de assets pesados y adaptación automática a los temas *Crema* / *Noche*. |
| **Escáner QR y FOSS** | **CameraX `1.6.x`/`1.7.x` (`CameraXViewfinder`) + ZXing** | 100% open-source sin dependencia de Google Play Services (compatible con F-Droid, Obtainium y GrapheneOS). |
| **Build, Distribución & Updates** | **JDK 17 + Android `cmdline-tools` (Linux headless, ~1.3 GB) + GitHub Releases + Auto-Actualizador In-App** | 100% fuera de Play Store: APK firmado en GitHub Actions en cada tag `v*`, auto-actualización segura dentro de la app (API GitHub Releases + SHA-256 + `PackageInstaller`) y compatibilidad nativa con Obtainium. |

---

## 2. Evaluación de Stack: ¿Por qué Android Nativo vence para *esta* UX?

El objetivo de **Doomie** (`hermes-android`) no es "mostrar un chat web en una caja", sino lograr una experiencia táctil, inmediata y adorable (al nivel de **Openbot** o **Grok Bot**) que haga que usar Telegram o la web móvil se sienta torpe y anticuado.

### Comparativa técnica (ecosistema late-2026)

| Criterio clave para Doomie | **Android Nativo (Kotlin + Compose + M3 Expressive)** | **Compose Multiplatform (`v1.13.0`)** | **Flutter (`v3.50.x` / Dart `3.14`)** | **React Native / Expo (`SDK 58`)** |
|---|---|---|---|---|
| **Sensación táctil, resortes y Predictive Back** | **Excelente** — Material 3 Expressive (`1.5.0` estable) incluye `motionScheme` con física de resortes nativa, Predictive Back del SO y `VibrationEffect.Composition`. | Muy buena en Android, pero obliga a envolver/duplicar integraciones específicas del SO (`expect/actual`). | Buena (motor Impeller), pero renderiza su propia UI ajena a la física y gestos nativos de Android 15–17. | Regular — depende de librerías de terceros (Reanimated/Gesture Handler) para acercarse a 120 Hz. |
| **Voz tiempo real (PCM 16/24 kHz + Barge-in + AEC)** | **Directo al metal** — `AudioRecord` (`VOICE_COMMUNICATION` + AEC/NS por hardware) → frames binarios WS → `AudioTrack` (`PERFORMANCE_MODE_LOW_LATENCY`). | Requiere escribir exactamente el mismo código Kotlin Android en `androidMain`. | **Fricción alta** — exige *Platform Channels* en Kotlin para PCM binario de baja latencia, AEC y `AudioTrack`. | **Peor encaje** — mover buffers PCM de 20 ms y cortes *barge-in* entre JS/JSI y nativo añade complejidad y jitter. |
| **Widgets (`Glance`), Quick Settings Tile, Foreground Service** | **100% nativo** — `Glance` (`1.1.0`), `TileService`, FGS tipado (`microphone`/`dataSync`/`mediaPlayback`) en el mismo lenguaje y grafo DI. | Todo ese código es solo Android igualmente. | Todo debe escribirse aparte en Kotlin nativo (dos stacks que mantener). | Exige *bare workflow* / Expo Config Plugins nativos en Kotlin, perdiendo la simplicidad de Expo. |
| **Auth OAuth RFC 8252 (`127.0.0.1:<port>`) + Custom Tabs** | **Trivial** — `androidx.browser:browser` + `ServerSocket` en corrutina local. | Igual, pero requiere puente en `androidMain`. | Requiere plugin nativo o servidor loopback separado. | Requiere módulo nativo/linking custom para loopback literal IP. |
| **Push E2EE (AES-256-GCM) + Device Tools (Fase 2/3)** | **Directo** — Google Tink + Keystore/StrongBox + Health Connect / CalendarProvider en el mismo repo Kotlin. | Igual: solo aplica a Android (Health Connect, Keystore, FCM/UnifiedPush). | Doble mantenimiento (Dart + plugins Kotlin para Keystore, FCM background isolate y Health Connect). | Alto coste de mantenimiento en *headless background tasks* + módulos nativos. |
| **Desarrollo desde Linux headless** | **Óptimo** — `./gradlew assembleDebug` nativo en minutos; sin depender de macOS. | No puedes compilar ni probar iOS desde Linux (requiere macOS/Xcode). | Bueno en Linux, pero añade SDK de Flutter (~2 GB) + Android SDK encima. | Aunque existe Node/Bun en Linux, compilar los módulos nativos igual exige JDK + Android SDK + Gradle. |
| **Tamaño del APK Release (arm64-v8a)** | **~8–14 MB** (con R8/minify). | ~15–22 MB. | ~20–28 MB (engine + Dart VM). | ~25–38 MB (Hermes JS engine + libs nativas). |

### Veredicto arquitectónico

1. **Ganador indiscutible: Android Nativo con Kotlin + Jetpack Compose + Material 3 Expressive.**
   - En una app Android-first centrada en **voz walkie-talkie instantánea, háptica, animaciones adorables a 120 Hz, tarjetas gigantes de aprobación y ejecución en segundo plano confiable**, las soluciones cross-platform obligarían a escribir igualmente toda la capa crítica (audio PCM, Foreground Service, Keystore/Tink, Widgets, Quick Settings, Custom Tabs loopback, Health Connect) en Kotlin nativo, pagando además el peaje de un segundo lenguaje, puentes nativos y un APK más pesado.
2. **Estrategia inteligente ("Native UI, Pure-Kotlin Core")**:
   - Mantenemos `:core:model` y `:core:protocol` libres de imports de `android.*`. Así obtenemos lo mejor de ambos mundos: **velocidad y calidad 100% nativa en Android hoy**, y una librería cliente de Hermes `1.0.x` limpia, testeable en JVM y reutilizable si en el futuro se desea soportar Compose Multiplatform.

---

## 3. Versiones concretas del Stack (verificadas finales de 2026)

Pensado para `gradle/libs.versions.toml` (Version Catalog), limpio, moderno y listo para producción en Android 17 (API 37) con retrocompatibilidad hasta Android 8.0 (API 26, >97% de dispositivos activos):

```toml
[versions]
# Toolchain & SDK
agp = "9.5.3"                    # Built-in Kotlin + Gradle 9.x DSL (verificado en build local)
gradle = "9.6.0"                 # Requerido por AGP 9.4–9.5
jdk = "21"                       # Temurin JDK 21 LTS (portable en ~/.local/jdk-21; mínimo AGP 9.5 = JDK 17)
kotlin = "2.5.0"                 # Compilador K2 estable
compileSdk = "37.1"              # Android 17 (minorApiLevel = 1, platforms;android-37.1)
targetSdk = "37"
minSdk = "26"                    # Android 8.0+ (AudioTrack low-latency, NotificationChannels, Adaptive Icons)

# UI & Compose
composeBom = "2026.12.00"        # Incluye Compose 1.13.x + Material 3 1.5.x (M3 Expressive estable)
navigation3 = "1.3.0"            # Backstack declarativo en estado Compose
glance = "1.2.0"                 # Widgets nativos de pantalla de inicio
coil = "3.7.0"                   # Avatares de bots e imágenes adjuntas
markdownRenderer = "0.46.0"      # com.mikepenz:multiplatform-markdown-renderer-m3
rive = "11.16.3"                 # Opcional: packs de mascotas vectoriales interactivas

# Async, Red & Serialización (Hermes 1.0.x OpenRPC + Audio WS)
coroutines = "1.11.0"
serialization = "1.13.0"
ktor = "3.6.2"                   # HTTP + WebSockets (texto JSON-RPC y binario PCM) + SSE
okhttp = "5.5.1"                 # Motor subyacente de Ktor (HTTP/2, TLS, pooling)

# Persistencia & Seguridad
room = "2.8.5"                   # Caché offline de perfiles, sesiones, mensajes y watermarks
datastore = "1.3.0"              # Proto DataStore para preferencias y credenciales cifradas
tink = "1.24.0"                  # Google Tink + Android Keystore/StrongBox (sustituto de EncryptedSharedPreferences)

# DI, Audio, Cámara & Auth
koin = "4.2.2"                   # DI ligera con koin-compose-navigation3 (sin overhead KAPT)
media3 = "1.11.1"                # ExoPlayer para audios adjuntos y fallback HTTP TTS
camerax = "1.6.0"                # CameraXViewfinder nativo para Compose (escanear QR y fotos)
browser = "1.10.0"               # Chrome Custom Tabs para OAuth RFC 8252 (Nous / OIDC)
work = "2.11.2"                  # WorkManager para sincronización/device bridge en segundo plano
```

> **Nota sobre `EncryptedSharedPreferences`**: `androidx.security:security-crypto` fue deprecado oficialmente por Google debido a bloqueos síncronos en hilo principal y corrupción de keysets ante cierres abruptos. **Doomie** (`hermes-android`) utiliza desde el día 1 **Proto DataStore (`1.3.0`) + Google Tink (`1.24.0`)** respaldado por **Android Keystore / StrongBox** (cifrando el stream completo en un `Serializer<T>` asíncrono).

> **Nota sobre DI (Koin `4.2.2` vs Hilt `2.59+`)**: Recomendamos **Koin `4.2.2`** por su integración directa con Navigation 3 (`koin-compose-navigation3`), soporte nativo en módulos Kotlin puros (`:core:protocol`) y compilaciones significativamente más rápidas en CI/Linux headless al evitar procesadores pesados de anotaciones. Si el equipo prefiere validación de grafo 100% en tiempo de compilación, **Hilt** sigue siendo una alternativa viable solo para los módulos Android.

---

## 4. Arquitectura modular de Doomie (`hermes-android`)

La aplicación adopta **Clean Architecture pragmática + UDF (Unidirectional Data Flow / MVI ligero)** con separación estricta entre el protocolo de red de Hermes `1.0.x`, el estado offline en Room, el pipeline de audio en tiempo real y la capa visual expresiva.

### 4.1. Diagrama de arquitectura general

```mermaid
flowchart TB
    subgraph UI["Capa UI / Features (Jetpack Compose + Material 3 Expressive)"]
        Onboarding["feature:onboarding\nQR (CameraX+ZXing) / NSD / Tailscale / OAuth"]
        BotDeck["feature:botdeck\nHome de Bots (Profiles) + Pill de Estado"]
        Chat["feature:chat\nStreaming 30fps, Tool Pills, Tarjetas HITL 1-Tap"]
        Voice["feature:voice\nModo Walkie-Talkie + Mascota Reactiva 120Hz"]
        Widget["feature:widget & Tile\nGlance Widgets + Quick Settings Tile"]
        Design["core:designsystem\nTemas Crema/Noche, Mascot Canvas, Haptics"]
    end

    subgraph OS["Servicios del Sistema Android"]
        FGS["HermesSessionService (Foreground Service)\ndataSync / microphone / mediaPlayback"]
        Updater["core:updater\nGitHub Releases API + SHA-256 + PackageInstaller"]
        PushRx["feature:push (Fase 2)\nPushTransport (UnifiedPush/ntfy + FCM opt-in) + AES-256-GCM"]
        DevBridge["feature:device-bridge (Fase 3)\nCalendar / Health Connect / Alarms (Opt-in)"]
    end

    subgraph Domain["Capa de Dominio & Orquestación"]
        ConnMgr["ConnectionManager\nDiscovery, Auth RFC 8252, Tickets 30s, Backoff"]
        ChatOrch["ConversationOrchestrator\nEstado Bot, Watermarks, Open Requests, Control Lane"]
        VoiceOrch["VoiceSessionController\nLease Warmup, STT Híbrido, TTS Stream, Barge-in"]
    end

    subgraph Data["Capa de Datos & Protocolo (Hermes 1.0.x)"]
        Proto["core:protocol (Kotlin puro)\nKtor 3.6.2 + OkHttp 5.5.1\nOpenRPC /api/ws + /api/* + /api/audio/*"]
        AudioIO["core:audio\nAudioRecord (16kHz AEC) + AudioTrack (24kHz) + Media3"]
        DB["core:database\nRoom 2.8.5 (Profiles, Sessions, Messages, Seq)"]
        Sec["core:security\nProto DataStore + Google Tink (Keystore/StrongBox)"]
    end

    subgraph Server["Hermes Gateway v1.0.x (:9120 vía Tailscale / LAN / HTTPS)"]
        GW["/api/ws (JSON-RPC 2.0)\n/api/auth/* & /api/profiles\n/api/audio/transcribe-stream & speak-stream\n/api/plugins/hermes-mobile-app-connector/*"]
    end

    Onboarding & BotDeck & Chat & Voice --> Design
    Onboarding --> ConnMgr
    BotDeck & Chat --> ChatOrch
    Voice --> VoiceOrch
    Widget --> DB
    Widget --> VoiceOrch
    FGS --> ChatOrch & VoiceOrch

    ConnMgr --> Proto & Sec
    ChatOrch --> Proto & DB
    VoiceOrch --> Proto & AudioIO & ChatOrch
    PushRx --> Sec & DB & Proto
    DevBridge --> Proto

    Proto <-->|"HTTPS / WSS TLS\n(Tickets efímeros 30s)"| GW
```

### 4.2. Estructura de módulos Gradle

```text
hermes-android/
├── app/                          # Application, MainActivity, Nav3 NavDisplay, ForegroundService, TileService
├── core/
│   ├── model/                    # [Kotlin puro] Modelos de dominio: BotProfile, ChatMessage, ToolCall, ApprovalRequest, MascotMood
│   ├── protocol/                 # [Kotlin puro] Cliente Hermes 1.0.x (Ktor+OkHttp): OpenRPC WS, REST, Auth, Audio WS, Plugin API
│   ├── database/                 # [Android] Room 2.8.5: DAOs, tablas offline, tabla sync_watermarks por session_id
│   ├── security/                 # [Android] Proto DataStore + Google Tink (tokens, refresh_token rotado, preview_key E2EE)
│   ├── audio/                    # [Android] AudioRecord (16kHz PCM + AEC), AudioTrack (24kHz PCM low-latency), RMS meter, Media3
│   ├── updater/                  # [Android] Auto-actualizador GitHub Releases (ETag, SHA-256, PackageInstaller + FileProvider)
│   └── designsystem/             # [Android] Temas Crema/Noche, M3 Expressive motionScheme, HermesMascot Canvas, Haptics, Pills
├── feature/
│   ├── onboarding/               # Quick Connect: QR (CameraX+ZXing), mDNS/NSD LAN, Tailscale/URL, Login Token/Basic/OAuth PKCE
│   ├── botdeck/                  # Pantalla Home: tarjetas grandes por Profile, estado vivo, acceso 1-tap a Chat o Voz
│   ├── chat/                     # Burbujas Markdown, reasoning colapsable, tool pills animadas, tarjetas HITL (approval/clarify/sudo/secret)
│   ├── voice/                    # Pantalla completa Walkie-Talkie / Manos libres con subtítulos parciales y barge-in táctil
│   ├── widget/                   # Jetpack Glance Widgets (Bot favorito + acceso rápido a Voz)
│   └── push/                     # [Fase 2] Emparejamiento hermes-mobile-app-connector v2.0.3 + descifrado AES-256-GCM
└── gradle/
    └── libs.versions.toml        # Version catalog centralizado
```

---

## 5. Diseño detallado por subsistema (alineado con Hermes `1.0.x`)

### 5.1. Capa de Protocolo (`:core:protocol`) — OpenRPC JSON-RPC 2.0 sobre `/api/ws`

En lugar de inventar adaptadores frágiles sobre la API OpenAI (`:8642`), `:core:protocol` implementa el contrato nativo del Gateway `:9120`:

1. **Handshake obligatorio y recuperación sin pérdida**:
   - Al conectar `wss://<host>:9120/api/ws?ticket=<one_use_ticket>`, espera la notificación `gateway.ready` (captura `replay_epoch` y versión del servidor).
   - En conexión inicial envía `client.capabilities`:
     ```json
     {
       "server_requests": true,
       "client": { "name": "hermes-android", "version": "1.0.0", "kind": "android" }
     }
     ```
     *(Con `server_requests: true` garantizamos recibir solicitudes interactivas `approval`, `clarify`, `sudo` y `secret`; con `kind: "android"` Hermes y el plugin de push distinguen correctamente actividad móvil vs `desktop_active`).*
   - En reconexión (cambio Wi-Fi ↔ 5G o regreso de segundo plano), envía `client.hello` con `replay_epoch` y el mapa `watermarks: { session_id: last_seq }` leído de Room, o invoca `session.events.since` + `session.resume` para rehidratar `open_requests` pendientes sin duplicar mensajes ni perder aprobaciones.
2. **Doble carril de envío y resiliencia**:
   - **Heartbeat**: pings cada `15 s` (deadline `45 s`). Si falla, `ConnectivityManager.NetworkCallback` dispara reconexión inmediata al recuperar red (sin esperar backoff largo) y backoff exponencial con *jitter* (`1s → 2s → 4s → 8s → max 30s`) si el host está reiniciando.
   - **Control Lane prioritario**: `session.interrupt`, `session.steer`, `session.redirect` y `prompt.cancel` viajan en una cola prioritaria independiente del streaming para respuesta instantánea al pulsar *"Detener"*.
3. **Máquina de estados determinista del Bot (Fuente única para UI + Mascota)**:
   - Un `StateFlow<BotVisualState>` derivado directamente de los eventos reales del WS:
     - `IDLE` ← estado reposo / tras `message.complete` (brevemente `HAPPY` 1.5 s con micro-háptica suave).
     - `LISTENING` ← `transcribe-stream` abierto o grabación local activa (alimenta `micAmplitude: Float` al rostro de la mascota).
     - `THINKING` ← `message.start` / `reasoning.delta` / `thinking.delta`.
     - `USING_TOOL(name, preview, progress)` ← `tool.generating` / `tool.start` / `tool.progress` / `subagent.start`.
     - `WAITING_APPROVAL(request)` ← solicitud servidor→cliente `approval` / `clarify` / `sudo` / `secret` (desaparece automáticamente si llega `request.cancel` desde Desktop o timeout de 300 s).
     - `SPEAKING` ← `speak-stream` reproduciendo PCM en `AudioTrack` (muestra botón gigante de *barge-in*).
4. **Coalescing en UI**:
   - Hermes ya agrupa `message.delta` a ~30 fps; el `ConversationOrchestrator` aplica además escritura por lotes en Room (al cerrar el turno en `message.complete` o cada ~2 s en turnos largos) para mantener **0 jank** en la lista Compose y cuidar la batería.
5. **Adjuntos**:
   - Imágenes de cámara/galería se redimensionan/comprimen con Coil/Bitmap en hilo `Dispatchers.Default` y se envían vía RPC `image.attach_bytes`.
   - PDFs y archivos arbitrarios suben por streaming multipart (`POST /api/chat/file-upload?profile=<name>`) y se enlazan mediante `file.attach`.

### 5.2. Connection Manager: QR en 5 segundos, LAN/Tailscale y Auth RFC 8252

El `ConnectionManager` soporta múltiples hosts guardados (ej. "Casa", "Oficina") y elimina toda fricción de configuración:

1. **Descubrimiento y entrada (3 caminos)**:
   - **Camino A — Escanear QR (5 segundos)**: CameraX + ZXing lee un JSON compacto `{ "url": "https://your-hermes-host:9120", "auth": "token", "token": "<YOUR_SESSION_TOKEN>" }` (o solo `{ "url": "..." }` para flujo OAuth/Basic).
   - **Camino B — Autodetección LAN + Validación rápida**: `NsdManager` (mDNS/DNS-SD) busca servicios locales anunciados en Wi-Fi, y al pegar una URL de Tailscale o reverse proxy la app prueba de inmediato `GET /api/health` + `GET /api/auth/providers`.
   - **Camino C — Manual guiado**: autocompleta `https://` y `:9120` con feedback visual instantáneo del nombre/versión de Hermes (`v1.0.2`) antes de pedir credenciales.
2. **Soporte completo de los 4 modos de autenticación de Hermes `1.0.x`**:
   - **`session_token`**: guarda el token en DataStore+Tink; añade `Authorization: Bearer <token>` a REST.
   - **`basic`**: formulario limpio nativo → `POST /auth/password-login` → persiste credenciales de sesión cifradas.
   - **OAuth 2.0 Nativo + PKCE (RFC 8252 — `nous` Portal u `self_hosted` OIDC)**:
     - Genera `code_verifier` + `code_challenge` (S256) + `state`.
     - Levanta un `ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))` temporal en corrutina IO para obtener un puerto efímero real (`http://127.0.0.1:<port>/callback`), cumpliendo estrictamente la validación literal IP loopback de Hermes (sin usar `localhost` ni custom schemes).
     - Abre **Chrome Custom Tabs** (`androidx.browser:browser:1.10.0`) hacia `/auth/native/authorize?...`.
     - Al recibir el redirect, cierra el socket, intercambia el `code` en `POST /auth/native/token` y almacena atómicamente `access_token` + `refresh_token` en Tink/DataStore.
     - Un `Mutex` en el interceptor de Ktor coordina `POST /auth/native/refresh` y **persiste de forma atómica el `refresh_token` rotado** (crítico porque Nous Portal invalida tokens reutilizados).
   - **Tickets WebSocket efímeros (30 s)**: antes de abrir `/api/ws`, `/api/audio/transcribe-stream` o `/api/audio/speak-stream`, solicita un lote en `POST /api/webapp/socket-ticket` (con fallback a `POST /api/auth/ws-ticket`) para no exponer jamás tokens persistentes en URLs ni logs de proxy.

### 5.3. Pipeline de Voz Híbrido y de Ultra-Baja Latencia (`:core:audio` + `:feature:voice`)

Diseñado para que hablar con el bot se sienta como un walkie-talkie mágico, tanto con motores streaming cloud como con motores locales rapidísimos en el servidor (como **Parakeet STT** o `faster-whisper`):

```mermaid
sequenceDiagram
    actor User as Usuario
    participant UI as VoiceScreen (Mascota 120Hz)
    participant Audio as AudioRecord / AudioTrack
    participant GW as Hermes Gateway (:9120)

    User->>UI: Abre Modo Voz
    UI->>GW: POST /api/audio/stt-lease & tts-lease (warmup modelos)
    UI->>GW: POST /api/webapp/socket-ticket ["transcribe-stream", "speak-stream"]

    User->>UI: Toca/Mantiene botón gigante Mic (háptica Click)
    UI->>Audio: Inicia AudioRecord (16kHz PCM s16le + AEC + NS)
    UI->>GW: Abre WS /api/audio/transcribe-stream + {"sample_rate": 16000}

    alt Host soporta Live STT
        loop Cada ~40 ms mientras habla
            Audio-->>UI: RMS amplitude -> anima cara/ondas de la mascota
            Audio->>GW: Frame binario PCM s16le
            GW-->>UI: {"type": "partial", "text": "..."} (subtítulo vivo)
        end
        User->>UI: Suelta botón / silencio
        UI->>GW: {"eos": true}
        GW-->>UI: {"type": "final", "transcript": "..."}
    else Host responde "no live STT" (ej. Parakeet STT / faster-whisper batch)
        GW-->>UI: {"type": "error", "message": "no live STT..."}
        Note over Audio,UI: Fallback transparente sin interrumpir al usuario
        Audio->>Audio: Continúa buffer local PCM -> WAV/OGG (<25 MiB)
        User->>UI: Suelta botón
        UI->>GW: POST /api/audio/transcribe (audio grabado)
        GW-->>UI: {"transcript": "..."}
    end

    UI->>GW: WS /api/ws -> prompt.submit (voice_turn: true)
    UI->>GW: Abre WS /api/audio/speak-stream

    loop Streaming de respuesta
        GW-->>UI: /api/ws message.delta ("Hola...")
        UI->>GW: /api/audio/speak-stream {"text": "Hola..."}
        GW-->>Audio: {"type": "start", "sample_rate": 24000} + chunks PCM binarios
        Audio->>User: Reproduce al instante vía AudioTrack (LOW_LATENCY)
    end

    opt Usuario interrumpe (Barge-in 1 toque)
        User->>UI: Toca botón Mic / Interrumpir
        UI->>Audio: AudioTrack.pause() + flush() (silencio <20 ms)
        UI->>GW: speak-stream {"stop": true} + /api/ws session.interrupt
    end
```

- **Detalle clave de calidad de audio**: Configurar `AudioRecord` con `MediaRecorder.AudioSource.VOICE_COMMUNICATION`, adjuntar `AcousticEchoCanceler` y `NoiseSuppressor` cuando el hardware los reporte disponibles, y solicitar `AudioFocus` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) para pausar música/podcasts limpiamente.
- **Fallback HTTP TTS y WebRTC futuro**: Si el host no soporta `speak-stream`, se reproduce `POST /api/audio/speak` mediante **Media3 (`1.11.1`)**. La interfaz `VoiceTransport` deja listo el adaptador para WebRTC GPT-Live (`/api/audio/voice-live/session`) sin tocar la UI.

### 5.4. UI, Tema, Mascota y Superpoderes Android (`:core:designsystem`, `:feature:widget`, `FGS`)

1. **Material 3 Expressive (`1.5.0`)**:
   - Usar tokens de movimiento físico (`MaterialTheme.motionScheme.expressive()`) para burbujas que rebotan suavemente al aparecer, expansión elástica de píldoras de herramientas y botones de aprobación táctiles (`>= 56–64 dp`).
   - Háptica semántica por estado (`CONFIRM` al aprobar, `REJECT` al denegar, `GESTURE_START` al pulsar mic, pulso suave al recibir primera palabra).
2. **Motor de Mascota Híbrido (0 lag, 100% tierno)**:
   - **Por defecto**: Mascota vectorial dibujada en Jetpack Compose `Canvas` con `Animatable` + `Spring.DampingRatioMediumBouncy`. Parpadeo natural aleatorio, ojos que siguen la actividad, mejillas suaves, reacción continua a `micAmplitude` y transición fluida entre los 7 estados (`idle`, `listening`, `thinking`, `using_tool`, `waiting_approval`, `speaking`, `happy`).
   - **Personalización nativa de Hermes**: si un perfil expone `pet.info` (spritesheet oficial de Hermes) o `profiles.get_asset` (avatar), la app ofrece mostrar el avatar/mascota del propio bot dentro del marco expresivo.
   - **Opcional**: `rive-android:11.16.3` en módulo opcional si la comunidad aporta packs animados `.riv`.
3. **Foreground Service conforme a Android 15–17 (API 35–37)**:
   - `HermesSessionService` solo se promueve a Foreground cuando hay una **sesión de voz activa** (`FOREGROUND_SERVICE_TYPE_MICROPHONE | FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`) o un **turno largo en curso con la app minimizada** (`FOREGROUND_SERVICE_TYPE_DATA_SYNC`), mostrando una notificación rica con progreso del bot y acción rápida *"Detener"*. Al terminar el turno (`message.complete`), el servicio se detiene automáticamente para ahorrar batería.
4. **Widgets (`Glance 1.2.0`) y Quick Settings Tile**:
   - **Widget 2x2 / 4x2 (`DoomieTalkWidget`)**: muestra tu bot favorito con su mascota y 2 botones gigantes: *"Talk"* (lanza directo `VoiceScreen` en modo escucha) y *"Chat"*.
   - **Quick Settings `TileService` (`DoomieTalkTileService`)**: *"Talk · Doomie"* accesible desde la barra de estado incluso sobre otras apps.
5. **Notificaciones Push en distribución 100% GitHub-only (Fase 2) y Device Tools (Fase 3)**:
   - Al distribuir **exclusivamente vía GitHub Releases (sin Play Store)**, evitamos depender obligatoriamente de un proyecto propietario de Google Firebase (`google-services.json`) en el binario público:
     - **Nivel 1 (Día 1 — Cero infraestructura externa)**: WebSocket `/api/ws` directo + `HermesSessionService` (Foreground Service opcional *"Mantener conexión viva"* cuando esperas respuestas/aprobaciones o en sesiones de voz). Funciona 100% por Tailscale/LAN sin ningún servidor tercero.
     - **Nivel 2 (Fase 2 — Recomendado para GitHub-only FOSS)**: Integración con `hermes-mobile-app-connector` v2.0.3 mediante **`UnifiedPush`** (compatible con **ntfy** autoalojado o público, Sunup, etc.) manteniendo intacto el cifrado E2EE **AES-256-GCM**.
     - **Nivel 3 (Opcional / Opt-in)**: Sabor de build `fcm` opcional para usuarios o forks que deseen compilar con su propio `google-services.json` (o un relay comunitario opt-in).
   - En todos los transportes push, el receptor descifra `hermes.sealed` en memoria con **AES-256-GCM** usando `preview_key` (en Tink/Keystore) y `AAD = "hermes-preview-v1:" + install_id`, respetando `desktop_active` para silenciar vibración en alertas `reply` cuando estás en la PC (sin silenciar jamás `approval`, `clarify`, `sudo` ni `secret`).
   - En **Fase 3**, `:feature:device-bridge` expone los 16 permisos de forma estrictamente *opt-in* por categoría (Calendario, Health Connect, Contactos, Ubicación solo en primer plano, Alarmas) con auditoría visible dentro de la app.

---

## 6. Flujo de desarrollo en Linux Headless + Pipeline CI/CD

### 6.1. Instalación ligera en Linux headless (~1.3 GB, cero GUI / sin Android Studio)

El entorno actual cuenta con Linux x86_64, Node/Bun y Docker, pero aún no tiene JDK ni Android SDK. Instalar únicamente el toolchain CLI toma menos de 3 minutos:

```bash
# 1. Instalar OpenJDK 17 LTS (requisito mínimo oficial de AGP 9.5 / Gradle 9.6)
sudo apt-get update && sudo apt-get install -y openjdk-17-jdk-headless unzip curl

# 2. Descargar Android Command-Line Tools (solo ~150 MB)
mkdir -p "$HOME/android-sdk/cmdline-tools"
curl -fsSL -o /tmp/cmdline-tools.zip \
  "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-extract
mv /tmp/cmdline-extract/cmdline-tools "$HOME/android-sdk/cmdline-tools/latest"
rm -rf /tmp/cmdline-tools.zip /tmp/cmdline-extract

# 3. Exportar variables (añadir a ~/.bashrc o ~/.zshrc)
export JAVA_HOME="/usr/lib/jvm/java-17-openjdk-amd64"
export ANDROID_HOME="$HOME/android-sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

# 4. Aceptar licencias e instalar SOLO los 3 paquetes mínimos (~1.1 GB)
yes | sdkmanager --licenses
sdkmanager \
  "platform-tools" \
  "platforms;android-37" \
  "build-tools;37.0.0"

# 5. Verificación
java -version && adb version
```

#### Comandos diarios de desarrollo y despliegue rápido al teléfono

```bash
# Tests unitarios rápidos en JVM (protocolo, máquinas de estado, serialización — sin emulador)
./gradlew :core:protocol:test :core:model:test testDebugUnitTest

# Compilar APK Debug (con Gradle Configuration Cache activo)
./gradlew assembleDebug

# Instalar directamente en el teléfono por ADB inalámbrico (Android 11+ Wireless Debugging / Tailscale)
adb connect <phone-ip>:<adb-port>
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **Optimización en `gradle.properties`** para máquina headless con recursos controlados:
> ```properties
> org.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=1g
> org.gradle.caching=true
> org.gradle.configuration-cache=true
> org.gradle.parallel=true
> android.useAndroidX=true
> ```

### 6.2. Distribución 100% GitHub Releases y Auto-Actualizador In-App (`:core:updater`)

**Doomie** (`danielbolivar/hermes-android`) se distribuye **exclusivamente por GitHub Releases (sin Google Play Store)**. Esto elimina las restricciones de Play sobre `REQUEST_INSTALL_PACKAGES`, permite iterar sin revisiones externas y mantiene el proyecto 100% abierto y verificable.

```mermaid
sequenceDiagram
    actor User as Usuario
    participant App as Doomie (:core:updater)
    participant GH as GitHub Releases API
    participant PM as Android PackageInstaller

    Note over App: Al abrir app (máx. 1 vez cada 12h o manual)
    App->>GH: GET /repos/{owner}/{repo}/releases/latest (If-None-Match: ETag)
    alt 304 Not Modified o versión <= BuildConfig.VERSION_NAME
        GH-->>App: Sin cambios (0 cuota extra)
    else Nueva versión vX.Y.Z disponible
        GH-->>App: tag_name, body (changelog), assets [APK, SHA256SUMS.txt]
        App-->>User: Muestra píldora/sheet amigable "Nueva versión lista"
        User->>App: Toca "Actualizar ahora"
        App->>GH: Descarga APK + SHA256SUMS.txt en cacheDir/updates/ (con progreso)
        App->>App: Verifica SHA-256 local == SHA256SUMS.txt (aborta si no coincide)
        alt Falta permiso "Instalar apps desconocidas" (solo 1ª vez)
            App->>User: Abre Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
        end
        App->>PM: PackageInstaller.createSession() -> escribe APK -> commit()
        PM-->>User: Diálogo nativo de 1 toque "Actualizar"
        Note over PM: Misma firma estable -> conserva Room DB, tokens y perfiles intactos
    end
```

#### Decisiones clave de seguridad y confiabilidad del Auto-Actualizador

1. **Verificación de versión sin quemar rate-limit de GitHub**:
   - Consulta `GET https://api.github.com/repos/{owner}/{repo}/releases/latest` enviando `If-None-Match: <last_etag>` (guardado en DataStore) y respetando un intervalo mínimo de 12–24 h (más botón manual *"Buscar actualizaciones"* en Ajustes). Las respuestas `304 Not Modified` **no consumen** el límite de 60 req/h sin autenticación.
   - Compara SemVer (`v1.2.0 > BuildConfig.VERSION_NAME`) y selecciona automáticamente el asset adecuado según `Build.SUPPORTED_ABIS` (`arm64-v8a` o `universal`).
2. **Integridad criptográfica obligatoria (SHA-256)**:
   - Antes de invocar el instalador del sistema, `:core:updater` calcula el hash `MessageDigest("SHA-256")` del archivo descargado y lo contrasta con el archivo `SHA256SUMS.txt` (y/o el campo `digest` de GitHub Releases). Si hay cualquier discrepancia, borra el archivo temporal y aborta.
3. **Permiso e instalación moderna (`PackageInstaller` Session API + `FileProvider`)**:
   - Declara `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />` en `AndroidManifest.xml` (totalmente permitido en distribución fuera de Play Store).
   - Verifica `packageManager.canRequestPackageInstalls()`. Si aún no está concedido, muestra un paso amigable y abre `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` apuntando directamente al paquete de `hermes-android`.
   - Usa **`PackageInstaller` Session API** (`MODE_FULL_INSTALL`, `SessionParams`) escribiendo el APK verificado en el stream de sesión y haciendo `commit()` con un `BroadcastReceiver` que reporta éxito o error legible (`STATUS_PENDING_USER_ACTION`, `STATUS_SUCCESS`, `STATUS_FAILURE_CONFLICT`). Incluye fallback vía `FileProvider` (`content://`) + `Intent.ACTION_VIEW` (`application/vnd.android.package-archive`) para ROMs peculiares.
   - Limpia automáticamente `cacheDir/updates/*.apk` tras instalar o al iniciar la nueva versión.
4. **Firma estable en GitHub Secrets (crítico para actualizar sin desinstalar)**:
   - Android **exige** que la nueva versión esté firmada exactamente con la misma clave criptográfica para instalar encima sin borrar datos (Room DB, perfiles y secretos en Tink/Keystore).
   - Se genera **una única vez** un keystore PKCS#12 (`release.jks`), se respalda offline en lugar seguro y se guarda codificado en **GitHub Repository Secrets**:
     - `ANDROID_KEYSTORE_BASE64`
     - `KEYSTORE_PASSWORD`
     - `KEY_ALIAS`
     - `KEY_PASSWORD`
   - **Nunca** se commitea el keystore ni contraseñas al repositorio.
5. **Compatibilidad con Obtainium**:
   - Al mantener tags estándar `vX.Y.Z` y nombres deterministas de APK (`doomie-X.Y.Z-release.apk` / `doomie-X.Y.Z-unsigned.apk`, con soporte retrocompatible en el updater para `hermes-android-*.apk`), quienes prefieran gestionar sus apps open-source desde **Obtainium** pueden añadir la URL del repo `danielbolivar/hermes-android` y recibir actualizaciones automáticas sin configuración adicional.

### 6.3. Pipeline CI/CD en GitHub Actions

1. **`.github/workflows/ci.yml`** (en cada push a `main` y Pull Request):
   - Runner `ubuntu-latest` con JDK 21 Temurin + `platforms;android-37.1` y `build-tools;37.0.0` (`gradle/actions/setup-gradle@v4` cachea dependencias y build cache).
   - Ejecuta `./gradlew test lintDebug :app:assembleDebug --stacktrace` (tests unitarios de `:core:model`, `:core:protocol` con `Ktor MockEngine` y `:core:updater` con `SHA256SUMS.txt` + ETag 304).
   - Sube el APK debug como **Artifact del workflow** (`doomie-debug-apk`) para pruebas rápidas por sideloading.

2. **`.github/workflows/release.yml`** (al publicar un tag `v*.*.*`):
   - Decodifica el keystore desde GitHub Secrets en `$RUNNER_TEMP/release.jks` (borrado automáticamente al terminar el job).
   - Compila APKs release firmados con **R8/ProGuard**.
   - Genera `SHA256SUMS.txt` (`sha256sum doomie-*.apk > SHA256SUMS.txt`).
   - Crea la **GitHub Release** con notas de cambio automáticas y adjunta `doomie-*.apk` + `SHA256SUMS.txt` — alimentando de inmediato tanto al **Auto-Actualizador In-App** como a **Obtainium**.

---

## 7. Roadmap técnico de implementación por fases

| Fase | Entregables técnicos | Hito verificable |
|---|---|---|
| **Fase 0 — Esqueleto, CI y Auto-Updater** | Proyecto Gradle (`AGP 9.5`, `Kotlin 2.5`, `Compose BOM 2026.11.01`, `libs.versions.toml`), módulos `:core:*`, `:core:updater` (GitHub Releases + SHA-256 + `PackageInstaller`), workflows `android-ci.yml` y `release.yml` con firma estable en Secrets. | Primer APK firmado publicado en GitHub Releases con temas *Crema/Noche*, mascota animada y auto-actualización funcional. |
| **Fase 1 — MVP Chat + Voz Directo (`:9120`)** | `:core:protocol` (OpenRPC WS + reconnect con `watermarks` + tickets 30s), `ConnectionManager` (QR + Token/Basic/OAuth RFC 8252), Room offline, Bot Deck (`profiles.list`), Chat streaming 30fps + Tool Pills + Tarjetas HITL (`approval`/`clarify`/`sudo`/`secret`), Modo Voz híbrido (`transcribe-stream` + fallback `POST /api/audio/transcribe` + `speak-stream` `AudioTrack` + barge-in), Foreground Service. | Conversar por texto y voz con todos tus bots de Hermes `1.0.x` y aprobar comandos en 1 toque. |
| **Fase 2 — Widgets, Push E2EE (GitHub-only) y Pulido** | Widgets `Glance`, Quick Settings Tile, integración con `hermes-mobile-app-connector` v2.0.3 (`POST /pair`, AES-256-GCM `hermes.sealed`, `desktop_active`, transporte **UnifiedPush/ntfy** por defecto + módulo opt-in FCM), adjuntos de cámara/archivos. | Recibir alertas cifradas sin Play Store y abrir modo voz desde el widget o la barra rápida. |
| **Fase 3 — Multi-Bot, Device Bridge y Live** | Salas grupales (`groups.*`), 16 herramientas opt-in del teléfono (`CalendarProvider`, `Health Connect`, Contactos, Alarmas, Ubicación foreground), WebRTC GPT-Live (`/api/audio/voice-live/session`) y soporte opcional de máquinas Hermes Cloud. | Experiencia completa de asistente personal móvil conectado a tu ecosistema Hermes. |

---

## 8. Licencia Open-Source recomendada

**Sin ataduras de licencia (*zero license lock-in*)**: **Hermes Agent** (`NousResearch/hermes-agent`) está publicado bajo licencia **MIT**, y todo el stack Android elegido (Kotlin, Jetpack Compose, AndroidX, Ktor, OkHttp, Room, Google Tink, Koin, CameraX, ZXing, Coil, Media3) utiliza licencias permisivas **Apache-2.0** o **MIT**. Por lo tanto, `hermes-android` tiene libertad total para elegir su propia licencia:

| Licencia | Tipo | Ventajas para `hermes-android` | Contras / Consideraciones |
|---|---|---|---|
| **MIT** *(Recomendada por alineación con Hermes)* | Permisiva | Idéntica a `hermes-agent`; texto ultra-corto y simple; máxima facilidad para que contribuidores y la comunidad de Hermes reutilicen módulos (como `:core:protocol`). | No incluye cláusula explícita de patentes; permite forks cerrados. |
| **Apache-2.0** | Permisiva + Patentes | Estándar de facto del ecosistema Android/Kotlin/Jetpack; añade concesión y defensa explícita de patentes sobre MIT. | Un poco más extensa, pero igual de amigable para la comunidad. |
| **GPLv3** | Copyleft fuerte | Garantiza que cualquier fork o redistribución (por ejemplo, si alguien empaquetara la app para subirla a una tienda) deba permanecer 100% libre y open-source bajo GPLv3 para siempre. | Menos reutilizable en proyectos permisivos (ej. si algún día partes de `:core:protocol` se integraran en herramientas MIT). |

### Sugerencia práctica

- **Elige `MIT`** (o **`Apache-2.0`** si prefieres cláusula de patentes) si buscas **máxima simplicidad, adopción comunitaria y coherencia 1:1 con Hermes Agent**.
- **Elige `GPLv3`** si tu prioridad principal es **blindar la app contra forks propietarios o clones cerrados de pago**.
