# Investigación de Hermes Agent 1.0.x y Estrategia de Conectividad para **Doomie**

> **Documento técnico público (01)** — Análisis exhaustivo de la versión actual de Hermes Agent (`1.0.x`), todos sus protocolos de red, autenticación, capacidades en tiempo real y recomendación oficial de conectividad para una app Android nativa.

---

## 1. Versión de Hermes Agent y novedades de la serie `1.0.x`

### Estado de versiones (local y upstream)

- **Último release estable oficial en `NousResearch/hermes-agent`**: **`v1.0.2`** (tras `v1.0.0` "Olympus" y `v1.0.1`).
- **¿Existe `v1.0.3`?** **No.** A la fecha de esta investigación no existe ningún tag `v1.0.3` en el repositorio oficial `NousResearch/hermes-agent`; el desarrollo activo en `main` avanza desde `v1.0.2` (p. ej. builds `v1.0.2+<N>.g<hash>`).
  - *Nota de desambiguación*: el plugin oficial móvil **`hermes-mobile-app-connector`** sí tiene versión **`2.0.3`**, lo que en ocasiones genera confusión con una supuesta `1.0.3` del core.

### Qué cambió en Hermes `1.0.x` que impacta directamente a una app Android

1. **Listener unificado del Gateway (`webapp:` en puerto `9120` por defecto)**: El propio proceso `hermes gateway` sirve ahora la API REST (`/api/*`), el WebSocket JSON-RPC (`/api/ws`), los WebSockets de voz (`/api/audio/*`), los endpoints de plugins (`/api/plugins/*`) y la Webapp sobre un único puerto estable (`9120`), con soporte de multiplexación multi-perfil.
2. **Contrato formal OpenRPC (`gateway-contract.openrpc.json`)**: El protocolo `/api/ws` está tipado y generado desde una única fuente de verdad en `tui_gateway/contracts` (**268 métodos RPC**, **80 notificaciones**, **21 solicitudes servidor→cliente**). Desktop, Webapp, TUI y clientes móviles hablan exactamente este mismo contrato.
3. **Multiplexación de perfiles ("Bots")**: Un solo gateway puede servir el perfil `default` y múltiples perfiles secundarios (p. ej. `coder`, `researcher`, `planner`), cada uno con su propio `SOUL.md`, modelo, memoria, skills, avatar y sesiones, todos accesibles desde una sola conexión.
4. **Voz bidireccional de primera clase**: Streaming STT por WebSocket (`/api/audio/transcribe-stream`), streaming TTS por WebSocket (`/api/audio/speak-stream` en PCM s16le), endpoints HTTP de respaldo (`/api/audio/transcribe`, `/api/audio/speak`), modo directo cliente-proveedor (`/api/audio/voice-config`), WebRTC GPT-Live (`/api/audio/voice-live/session`), además de proveedores STT locales configurables por comando (`stt.providers.<name>` / `local_command`, compatible con motores rápidos como Parakeet STT o `faster-whisper`).
5. **Autenticación nativa RFC 8252 + Session Token + Basic Auth + OIDC**: Soporte de login OAuth 2.0 con PKCE para apps nativas (`/auth/native/authorize`, `/auth/native/token`, `/auth/native/refresh`), tickets WebSocket de un solo uso (`/api/auth/ws-ticket` y `/api/webapp/socket-ticket`), y autenticación simple mediante token de despliegue (`session-token`) o usuario/contraseña (`basic`).
6. **Plugin móvil unificado (`hermes-mobile-app-connector` v2.0.3)**: Reemplaza a los antiguos `hermes-mobile-push` y `hermes-mobile-device-access`, combinando notificaciones push cifradas extremo a extremo (AES-256-GCM), Live Activity opaca y 16 herramientas nativas de acceso al dispositivo (Calendario, Health Connect, Contactos, Ubicación, Alarmas/Temporizadores).

---

## 2. Mapa completo de opciones de conectividad desde Android

```mermaid
flowchart LR
    subgraph Android["App Nativa Android — Doomie"]
        UI["UI / Chat / Voz / Mascotas"]
        WS["Cliente JSON-RPC 2.0 (WSS)"]
        HTTP["Cliente REST (HTTPS)"]
        Audio["Streaming Audio WS (PCM)"]
        Push["Receptor FCM + AES-256-GCM"]
        Dev["Device Tools Bridge (Opcional)"]
    end

    subgraph Net["Red Segura (Recomendado)"]
        TS["Tailscale (HTTPS / Tailnet) o Túnel HTTPS / LAN"]
    end

    subgraph Host["Servidor Self-Hosted (Hermes Gateway :9120)"]
        Auth["Dashboard Auth Gate\n(Session Token / Basic / OAuth RFC 8252)"]
        GWS["/api/ws\nJSON-RPC 2.0 + Replay"]
        GREST["/api/*\nProfiles, Sessions, Uploads"]
        GAudio["/api/audio/*\nSTT/TTS Stream + Upload"]
        Plugin["/api/plugins/hermes-mobile-app-connector/*\nPush Pair + Device Queue"]
    end

    subgraph Relay["Push Relay (Opcional, solo alertas/wake)"]
        PR["HTTPS Push Relay -> FCM"]
    end

    WS & HTTP & Audio --> TS --> Auth
    Auth --> GWS & GREST & GAudio & Plugin
    Plugin -- "POST /notify, /activity, /wake\n(Cifrado E2EE)" --> PR
    PR -- "FCM Push / Data Wake" --> Push
    Dev --> TS
```

### Comparativa de las 5 vías de conexión existentes en Hermes 1.0.x

| Vía / Protocolo | Puerto / Ruta típica | Streaming & Tools | Aprobaciones & Clarify | Multi-Bot (Perfiles) | Voz (STT/TTS) | Push & Device Tools | Veredicto para Doomie |
|---|---|---|---|---|---|---|---|
| **1. Gateway Webapp API + JSON-RPC WS** *(Protocolo nativo de Desktop/Webapp)* | `:9120` (`/api/ws`, `/api/*`, `/api/audio/*`) | Completo (deltas ~30fps, reasoning, `tool.start/progress/complete`, subagentes, replay sin pérdida) | Completo bidireccional (`approval`, `clarify`, `sudo`, `secret`) | Nativo (`profiles.list`, avatares, `pet.info`, `groups.*`) | Nativo (WS live STT/TTS, HTTP fallback, WebRTC Live) | Nativo vía rutas del plugin `/api/plugins/...` | **GANADOR — Protocolo principal** |
| **2. Plugin `hermes-mobile-app-connector` (v2.0.3)** | Montado bajo `:9120/api/plugins/hermes-mobile-app-connector/*` | No transporta chat | Envía push de alerta cuando hay aprobación pendiente | Por perfil (`?profile=`) | No | Push E2EE + 16 tools del teléfono | **COMPLEMENTO OPCIONAL** sobre la vía 1 (nunca sustituto) |
| **3. OpenAI-Compatible API Server (`api_server.py`)** | `:8642` (`/v1/runs`, `/v1/chat/completions`, `/api/sessions`, `/p/<profile>/`) | SSE (`/v1/runs/{id}/events`, `/chat/stream`) | Parcial (`approval.request` + `POST /v1/runs/{id}/approval`, sin `clarify`/`sudo`/`secret`) | Manual vía prefijo `/p/<profile>/` (sin metadatos ricos ni avatares) | **No** (`audio_api: false`, `realtime_voice: false`) | No | **NO recomendado como principal** (solo fallback técnico) |
| **4. ACP Adapter (`hermes acp`)** | `stdio` (JSON-RPC local) | Pensado para IDEs | Permisos de editor | Sesión local | No | No | **Descartado** (no es protocolo de red móvil) |
| **5. Hermes Cloud / Nous Portal (`/api/cloud/*`)** | `portal.nousresearch.com` + máquinas Cloud | Solo para instancias alojadas en Hermes Cloud | Igual que vía 1 sobre la máquina Cloud | Igual que vía 1 | Igual que vía 1 | Igual que vía 1 | **Opcional futuro** si el usuario usa VMs de Hermes Cloud; **no** sirve como túnel para self-hosted |

---

## 3. ¿Existe "Cuenta Hermes" o Cloud Relay oficial?

Es fundamental aclarar una duda común de arquitectura:

1. **El modelo oficial para instalaciones propias es 100% self-hosted directo**: Hermes Agent se ejecuta en tu PC, Mac, mini-servidor o VPS y se accede por **LAN**, **Tailscale** (recomendado: HTTPS privado sin abrir puertos en el router) o un **reverse proxy / túnel HTTPS** configurado en `webapp.public_url`.
2. **Qué es realmente Hermes Cloud / Nous Portal**:
   - Una cuenta en **Nous Portal** (`portal.nousresearch.com`) permite dos cosas en Hermes 1.0.x:
     - Actuar como proveedor OAuth/PKCE (`plugins/dashboard_auth/nous`) para proteger el acceso remoto a tu gateway.
     - Descubrir, encender y conectar a máquinas **Hermes Cloud** gestionadas (`/api/cloud/machines`, `/api/cloud/agents/*`) usando pases de máquina (RFC 8693).
   - **No existe un túnel cloud gratuito de Nous que reenvíe tráfico de chat hacia un servidor doméstico detrás de NAT**.
3. **Qué es el Push Relay de `hermes-mobile-app-connector`**:
   - Es un servicio HTTPS liviano (propio o de terceros) al que el gateway hace `POST {relay}/notify`, `POST {relay}/activity` y `POST {relay}/devices/{id}/wake` para entregar notificaciones vía FCM/APNs cuando la app está cerrada o en segundo plano.
   - **Nunca transporta sesiones de chat ni texto plano legible**: los previews van cifrados con **AES-256-GCM** usando una `preview_key` de 32 bytes que solo poseen el servidor Hermes y los dispositivos emparejados.

---

## 4. Detalle técnico del protocolo recomendado (Gateway `:9120`)

### 4.1. Descubrimiento y salud del servidor

Endpoint público (no requiere autenticación):

```http
GET https://your-hermes-host:9120/api/health
```

Respuesta típica:

```json
{
  "ok": true,
  "version": "1.0.2",
  "displayVersion": "1.0.2+245",
  "commit": "<commit-sha>",
  "auth_required": true
}
```

Endpoint público de proveedores de autenticación disponibles:

```http
GET https://your-hermes-host:9120/api/auth/providers
```

```json
{
  "providers": [
    { "name": "nous", "display_name": "Nous Research", "supports_password": false },
    { "name": "basic", "display_name": "Password", "supports_password": true }
  ]
}
```

### 4.2. Modos de autenticación soportados por Android

El gateway soporta **4 mecanismos oficiales** cuando `auth_required: true` (siempre activo cuando `webapp.host` no es loopback puro o cuando `webapp.public_url` está definido):

1. **Session Token de despliegue (`session_token` provider)** — *El más sencillo para emparejamiento QR instantáneo en self-hosted*:
   - El servidor se inicia con `HERMES_DASHBOARD_SESSION_TOKEN` configurado (o archivo de secreto).
   - **REST**: `Authorization: Bearer <YOUR_SESSION_TOKEN>` (o `X-Hermes-Session-Token: <YOUR_SESSION_TOKEN>`).
   - **WebSocket (`/api/ws`, `/api/audio/*`)**: se puede abrir pasando `?token=<YOUR_SESSION_TOKEN>` o canjeando un ticket efímero de 30s.
   - **Ideal para UX de 5 segundos**: el usuario escanea un QR en su terminal/PC con `{ "url": "https://your-hermes-host:9120", "auth": "token", "token": "<YOUR_SESSION_TOKEN>" }` y queda conectado al instante.

2. **Usuario y contraseña (`basic` provider)**:
   - Login JSON sin navegador (`POST /auth/password-login`) o mediante el flujo nativo RFC 8252.
   - Emite sesiones firmadas por HMAC (sin IDP externo) con refresh soportado.

3. **OAuth 2.0 Nativo con PKCE — RFC 8252 (`nous` Portal o `self_hosted` OIDC como Authentik/Keycloak/Authelia)**:
   - La app Android genera par PKCE (`code_verifier`, `code_challenge` S256) y abre **Chrome Custom Tabs** apuntando a:
     `GET /auth/native/authorize?provider=<name>&code_challenge=<cc>&code_challenge_method=S256&redirect_uri=http://127.0.0.1:<ephemeral_port>/callback&state=<state>`
   - *Nota crítica de implementación Android*: El servidor valida estrictamente que `redirect_uri` sea un literal loopback IP (`http://127.0.0.1:<port>/...` o `http://[::1]:<port>/...`, **no** `localhost` ni esquemas custom). En Android esto funciona muy bien levantando un mini-servidor loopback temporal (`ServerSocket` en `127.0.0.1:0`) mientras dura el Custom Tab.
   - Al volver el `code`, la app hace `POST /auth/native/token` con `{ code, code_verifier }` y recibe `{ access_token, refresh_token, token_type: "Bearer", expires_at, provider, user_id }`.
   - Rotación automática: `POST /auth/native/refresh` con `{ refresh_token, provider }` (**obligatorio persistir el nuevo `refresh_token` rotado**, ya que Nous Portal detecta reuso).

4. **Tickets WebSocket de un solo uso (30s TTL)**:
   - Con cualquier sesión autenticada (Bearer o cookie):
     - `POST /api/auth/ws-ticket` → `{ "ticket": "<one-use>", "ttl_seconds": 30 }`
     - O `POST /api/webapp/socket-ticket?socket=gateway` (y soporta batch `{"sockets": ["gateway", "transcribe-stream", "speak-stream"]}` hasta 64 tickets).
   - El socket se conecta a `wss://your-hermes-host:9120/api/ws?ticket=<ticket>`. Esto evita filtrar tokens de larga duración en logs de proxies.

> **Nota sobre modo loopback (`127.0.0.1` sin proxy)**: Solo aplica en la propia máquina; para acceso desde un teléfono Android siempre habrá una interfaz de red (LAN/Tailscale/proxy), por lo que la app debe diseñarse asumiendo `auth_required: true` y TLS (`https://` / `wss://`).

---

### 4.3. Ciclo de vida del WebSocket JSON-RPC 2.0 (`/api/ws`)

El protocolo sobre `/api/ws` utiliza **JSON-RPC 2.0** bidireccional (frames JSON en texto UTF-8):

#### Paso 1: Handshake inicial y capacidades del cliente

1. Al aceptar la conexión, el servidor emite automáticamente la notificación `gateway.ready` (incluye `replay_epoch`, versión y capacidades).
2. La app envía inmediatamente `client.capabilities` (o `client.hello` para reconexión con watermarks):

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "method": "client.capabilities",
  "params": {
    "server_requests": true,
    "client": {
      "name": "hermes-android",
      "version": "1.0.0",
      "kind": "android"
    }
  }
}
```

- **`server_requests: true` es OBLIGATORIO** para recibir tarjetas interactivas de aprobación (`approval`), preguntas estructuradas (`clarify`), `sudo` y `secret`. Sin este flag, el servidor asume un cliente antiguo y no enviará solicitudes interactivas.
- Declarar `kind: "android"` permite que Hermes y `hermes-mobile-app-connector` sepan exactamente que el turno vino del teléfono (clave para lógica de notificaciones y `desktop_active`).
- **Heartbeat**: ping cada ~15 s (deadline 45 s).
- **Reconexión sin pérdida**: enviar `client.hello` con `replay_epoch` y `watermarks: { "<session_id>": <last_seq> }` (o invocar `session.events.since`) para recuperar eventos perdidos durante cortes de red móvil (4G/5G/Wi-Fi).

#### Paso 2: Entidades de primer nivel en Home — Agents (`profiles.*`), Group Chats (`groups.*`) y Projects (`projects.*`)

Hermes `1.0.x` modela las **3 entidades principales** de la pantalla Home como recursos nativos sobre `/api/ws` (con notificaciones push de cambio en tiempo real):

##### A. Agents / Bots (`profiles.*`)

Cada **"bot"** o **Agent** es un **Profile** con su propia identidad (`SOUL.md`), modelo, skills, memoria y sesiones:

- **RPC**: `profiles.list` (o REST `GET /api/profiles`) devuelve todos los perfiles en una sola llamada con vista previa:
  - `name` (ID técnico, p. ej. `default`, `coder`, `researcher`)
  - `display_name` (nombre visible amigable)
  - `description` (rol/personalidad corta)
  - `model`, `provider`
  - `skill_count`
  - `has_avatar` (descargable vía `profiles.get_asset` como data URL)
  - `last_session` (última conversación + preview para pintar la fila al instante)
  - `ui_meta` (metadatos visuales por perfil)
- **Mascotas animadas nativas**: `pet.info` devuelve si el agente tiene mascota activa, con `displayName`, spritesheet base64 y estados (`stateRows`).

##### B. Group Chats multi-agente (`groups.*`)

Salas persistentes alojadas por el gateway donde participan varios agentes con log replicado y aprobaciones por miembro:

- **Listar y observar salas**:
  - `groups.list` (`{ profile?, include_disbanded?, limit?, offset? }`) → devuelve `rooms[]` ordenadas por actividad reciente (`room_id`, `name`, `members[]`, `latest_seq`, `updated_at`, `authority_epoch`).
  - `groups.state` (`{ room_id, profile? }`) → estado de la sala, `driver_status` en vivo y `context` compartido.
  - `groups.log` (`{ room_id, since_seq?, limit? }`) → delta monotónico de eventos (`RoomEvent`: `seq`, `event_id`, `kind`, `actor`, `payload`, `created_at`) para sincronización incremental sin recargar todo el historial.
- **Interactuar y controlar**:
  - `groups.create` / `groups.rename` / `groups.members.update` / `groups.context` / `groups.disband`.
  - `groups.send` (`{ room_id, event_id?, payload }`) → envía un mensaje del usuario de forma idempotente y despierta el driver de la sala.
  - `groups.approve` (`{ room_id, member_id, task_id, execution_generation, choice, request_id }`) → resuelve aprobaciones pendientes de un agente concreto dentro del grupo.
  - `groups.stop` / `groups.continue` / `groups.retry` / `groups.discard` y adjuntos (`groups.attachment.upload` / `download`).
- **Notificación en tiempo real**: `groups.changed` (`{ room_ids, broadcast_id }`) indica qué salas cambiaron para refrescar el log delta (`groups.log`) y la vista previa en Home.

##### C. Projects (`projects.*`)

Workspaces multi-carpeta y repositorios git que agrupan sesiones por proyecto y rama/worktree (respaldados por `projects.db` por perfil y resueltos por el árbol autoritativo en `tui_gateway/project_tree.py`):

- **Vista general para Home — `projects.tree`** (ejecutado en su propio pool `_tree_pool` con coalescing de lecturas para no bloquear chats ni controles):
  - **Parámetros**: `{ profile?, preview_limit?, session_limit?, per_project_limit?, pinned_ids? }`.
  - **Respuesta**: `{ projects: ProjectTreeNode[], active_id, scoped_session_ids }`, donde cada nodo incluye `id`, `label`, `path`, `color`, `icon`, `isAuto` (repo detectado automáticamente), `isNoProject` (bucket sintético `__no_project__` para chats sin carpeta), `sessionCount`, `lastActive`, `totalTokens`, `totalCostUsd`, `previewSessions[]`, `repos[]` (con lanes de rama `<repoRoot>::branch::<branch>`, `<repoRoot>::kanban` y worktrees enlazados) y `hasMore` / `nextCursor`.
  - **REST equivalente multi-perfil**: `GET /api/profiles/projects/tree?profile=<name>` expone el árbol agregado por perfil.
- **Drill-in de sesiones de un proyecto — `projects.project_sessions`**:
  - **Parámetros**: `{ project_id, profile?, session_limit?, limit?, cursor?, pinned_ids? }`.
  - **Respuesta**: `{ project: ProjectTreeNode }` con todas las lanes y sesiones hidratadas (`id`, `title`, `preview`, `model`, `last_active`, `pinned`, `unread`, `cwd`, `git_branch`, `project_id`, `message_count`).
  - *Nota de diseño*: el árbol filtra automáticamente fuentes internas (`cron`, `kanban`, `oneshot` y plataformas de mensajería externa como Telegram/Slack) para mostrar únicamente conversaciones directas de workspace.
- **Gestión de proyectos y repos**:
  - `projects.list` / `projects.get` / `projects.create` / `projects.update` (`name`, `description`, `icon`, `color`, `board_slug`) / `projects.archive` (`restore: true` para restaurar) / `projects.delete` / `projects.set_active`.
  - Carpetas y repositorios: `projects.add_folder`, `projects.remove_folder`, `projects.set_primary`, `projects.for_cwd`, `projects.discover_repos` (escaneo server-side de `.git` para clientes remotos) y `project.facts`.
- **Estabilidad de IDs para pines locales**: los IDs emitidos (`p_<hex>` para proyectos explícitos, ruta raíz para proyectos auto-detectados, `__no_project__` para Home) están diseñados para ser estables byte-a-byte y servir como clave directa de **pinned items** en el cliente (`pinned_ids`).
- **Notificación en tiempo real**: `projects.changed` (`{ profiles, profile_seqs, full_refresh, broadcast_id }`) avisa a la app cuando cambia `projects.db` para invalidar y refrescar el árbol de proyectos afectados.

#### Paso 3: Sesiones y envío de mensajes

- **Listar chats de un bot**: `session.list` (`{ profile, limit, ... }`).
- **Crear conversación**: `session.create` (`{ profile, source: "android", title? }`) → devuelve `session_id`.
- **Reanudar conversación existente**: `session.resume` (`{ session_id, profile, lazy: true }`) → devuelve historial, `open_requests` pendientes (aprobaciones/preguntas sin responder) y reengancha eventos en vivo.
- **Enviar mensaje**: `prompt.submit`:

```json
{
  "jsonrpc": "2.0",
  "id": 42,
  "method": "prompt.submit",
  "params": {
    "session_id": "sess_abc123",
    "profile": "coder",
    "text": "Revisa el estado de los tests y avísame si falla algo",
    "voice_turn": false
  }
}
```

- **Controles en vivo mientras el bot piensa** (se despachan en un *control lane* prioritario, nunca bloqueados por tareas lentas):
  - `session.interrupt` — Detener el turno actual (y corta TTS streaming).
  - `session.steer` — Inyectar una indicación sin cancelar el turno en curso.
  - `session.redirect` — Redirigir el turno activo.
  - `prompt.cancel` — Cancelar prompts en cola.

#### Paso 4: Eventos de streaming en tiempo real (Servidor → Cliente)

Todas las notificaciones llegan con `{ session_id, seq, type, payload }`:

| Evento (`type`) | Uso en la UI Android |
|---|---|
| `message.start` | Inicia burbuja del bot; cambia estado visual de la mascota a *"respondiendo"* |
| `reasoning.delta` / `thinking.delta` | Indicador suave colapsable *"pensando..."* (nunca pared de texto por defecto) |
| `message.delta` | Tokens de texto en vivo (coalescidos ~30 fps por el servidor para fluidez y bajo consumo de batería) |
| `message.interim` | Comentario intermedio del bot entre llamadas a herramientas |
| `message.complete` | Cierra turno (`text`, `usage`, `status`, `error`, `persisted_turn`) |
| `tool.generating` / `tool.start` | Píldora animada compacta con `tool_id`, `name`, `preview`, `labels` (tocar para expandir) |
| `tool.progress` | Barra/porcentaje de progreso en vivo para herramientas largas (MCP, búsquedas) |
| `tool.complete` | Marca píldora completada con `duration_s`, `summary`, `inline_diff` o `image_path` |
| `tool.output_risk` | Badge de advertencia si la salida de una herramienta fue marcada con riesgo |
| `subagent.start` / `subagent.progress` / `subagent.complete` | Mini-indicador de ayudantes trabajando en segundo plano |
| `status.update` / `session.title` / `sessions.changed` | Actualiza título autogenerado y lista de conversaciones en tiempo real |
| `groups.changed` / `projects.changed` | Refresca en vivo salas grupales (`groups.log` / `groups.state`) y el árbol de proyectos (`projects.tree`) en Home |
| `request.cancel` | Retira automáticamente una tarjeta de aprobación/pregunta si expiró o se respondió desde Desktop |

#### Paso 5: Aprobaciones humanas (HITL) y preguntas (`clarify`)

Hermes 1.0.x utiliza **solicitudes JSON-RPC Servidor → Cliente** (con `id: "srq-<12hex>"`) y también proyecta eventos canónicos (`approval.request`, `clarify.request`):

1. **Aprobación de comando/acción (`approval`)**:
   - Llega con `request_id`, `command`, `description`, `tool_name`, `kind`, `risk`, `path`, `host`, y `choices` (subconjunto de `["once", "session", "always", "deny"]`).
   - La app muestra una **tarjeta grande de 1 toque** (Aprobar una vez / Esta sesión / Denegar) y responde con el frame JSON-RPC correspondiente al `id` (o mediante el RPC `approval.respond` con timeout recomendado de `300_000 ms`, igual al backend).
2. **Preguntas estructuradas (`clarify`)**:
   - Llega con `questions[]` (opción múltiple o texto libre).
   - En preguntas por lotes, soporta bloquear respuestas una a una con `clarify.lock` antes de enviar el conjunto completo.
3. **Prompts sensibles (`sudo`, `secret`)**:
   - Solicitan confirmación o credencial puntual con campo enmascarado; nunca se guardan en texto plano ni en replay.
4. **Recuperación tras reconexión**:
   - `session.resume` y `approval.pending` devuelven todas las solicitudes abiertas (`open_requests`) para que la tarjeta reaparezca si la app se cerró o perdió conexión.

---

### 4.4. Voz en tiempo real: STT, TTS y WebRTC Live

Hermes 1.0.x ofrece un pipeline de audio pensado explícitamente para clientes nativos remotos:

1. **Dictado / Voz en vivo (STT Streaming) — `WS /api/audio/transcribe-stream?profile=<name>&ticket=<t>`**:
   - Cliente envía JSON inicial: `{"sample_rate": 16000}` (acepta `8000–48000 Hz`, el servidor remuestrea a 16 kHz).
   - Cliente envía frames **binarios PCM s16le mono** directamente desde `AudioRecord` de Android mientras el usuario habla.
   - Servidor responde en vivo con `{"type": "partial", "text": "..."}` (subtítulos en tiempo real).
   - Al soltar el botón o detectar silencio, cliente envía `{"eos": true}` → servidor devuelve `{"type": "final", "transcript": "...", "provider": "..."}`.
   - **Fallback automático**: si el proveedor STT configurado en el host no soporta streaming (p. ej. motores batch locales como `faster-whisper` o un proveedor `local_command` como **Parakeet STT**), el socket responde `{"type": "error", "message": "no live STT for the configured provider"}` y la app graba/sube el audio a `POST /api/audio/transcribe` (`data:audio/ogg;base64,...` o `wav`/`m4a`, hasta **25 MiB**), que ejecuta exactamente el motor STT configurado en el servidor (incluyendo **Parakeet STT** si el host lo tiene configurado como proveedor de comando local).
   - **Precalentamiento de modelos locales**: `POST /api/audio/stt-lease` (`{"lease": "android-voice", "active": true}`) carga el modelo STT local en memoria apenas el usuario abre el modo voz, eliminando latencia en frío.

2. **Respuesta hablada en streaming (TTS Streaming) — `WS /api/audio/speak-stream?profile=<name>&ticket=<t>`**:
   - Mientras llegan los `message.delta` por `/api/ws`, la app reenvía los trozos de texto `{"text": "..."}` a `/api/audio/speak-stream` (y `{"done": true}` al finalizar).
   - El servidor corta oraciones (`SentenceChunker`), limpia Markdown y devuelve `{"type": "start", "sample_rate": 24000, "channels": 1}` seguido de **frames binarios PCM s16le mono** reproducibles al instante con `AudioTrack` (incluso para Edge TTS, que el servidor decodifica por oración a PCM).
   - **Barge-in instantáneo**: enviar `{"stop": true}` o cerrar el socket corta la voz al instante cuando el usuario interrumpe.
   - Fallback HTTP: `POST /api/audio/speak` devuelve `data_url` de audio sintetizado. Precalentamiento: `POST /api/audio/tts-lease`.

3. **Conversación ultrabaja latencia (WebRTC GPT-Live)**:
   - `GET /api/audio/voice-live/status` indica si el perfil usa modo `chained` (STT→LLM→TTS) o `gpt-live`.
   - `POST /api/audio/voice-live/session` intercambia un SDP offer WebRTC del cliente sin exponer ninguna API key al teléfono.

---

### 4.5. Adjuntos e imágenes

- **Imágenes rápidas (cámara/galería)**: RPC `image.attach_bytes` sobre `/api/ws` (base64, encolada para el próximo `prompt.submit`).
- **Archivos / PDFs / documentos**:
  1. `POST /api/chat/file-upload?profile=<name>` (multipart `file`, permisos `0600` en el servidor, sin exponer rutas internas).
  2. El servidor devuelve `{ ok, path, size, staged_upload }`, que la app vincula en el turno con `file.attach`.

---

### 4.6. Notificaciones Push E2EE y Herramientas del Dispositivo (`hermes-mobile-app-connector` v2.0.3)

Cuando el servidor tiene instalado el plugin oficial (`hermes plugins install hermes-mobile-app-connector`), la app puede activar dos módulos opcionales sobre la misma conexión autenticada al puerto `9120`:

1. **Emparejamiento Push en 1 llamada**:
   - `GET /api/plugins/hermes-mobile-app-connector/setup` → detecta versión de protocolo (`protocol_version: 2`) y perfiles activos.
   - `POST /api/plugins/hermes-mobile-app-connector/pair?profile=<name>` con `{"relay_url": "https://your-push-relay.example"}`.
   - El servidor devuelve `{ install_key, install_id, preview_key, relay_url, source, notifications_ready }`.
   - La app guarda `preview_key` en **Android Keystore / EncryptedSharedPreferences** y registra su token FCM en el push relay asociado a `install_id`.
   - Cuando llega un push FCM, el payload `hermes.sealed` se descifra localmente con **AES-256-GCM** usando `AAD = "hermes-preview-v1:" + install_id` (nonce de 12 bytes + ciphertext+tag), mostrando título, bot, texto y deep-link directo a la sesión o aprobación.
   - **Tipos de notificación nativos**: `reply`, `approval`, `clarify`, `input`, `sudo`, `secret`, `turn_error`, `credits`, `delivery` (cron/webhooks), `system`.
   - **Silencio inteligente si estás en la PC**: las alertas `reply` incluyen `desktop_active`, permitiendo omitir vibración cuando el usuario está activo en Desktop/Webapp (sin ocultar nunca aprobaciones ni preguntas).

2. **Capacidades del teléfono para el agente (16 tools, opt-in granular)**:
   - `PUT /api/plugins/hermes-mobile-app-connector/devices/{device_id}?profile=<name>` registra los permisos explícitos que el usuario decida conceder (por defecto ninguno): Calendario (`CalendarProvider`), Salud (`Health Connect`), Contactos, Ubicación (solo foreground), Alarmas/Temporizadores exactos.
   - Ante un FCM data wake (o mientras la app está abierta), reclama solicitudes pendientes (`POST .../devices/{id}/pending`, lease de 35s, header `X-Hermes-Mobile-Device-Token`) y devuelve resultados (`POST .../devices/{id}/results/{request_id}`).

---

## 5. Estrategia recomendada para Doomie

### Recomendación clara: **Directo al Gateway `:9120` (JSON-RPC WS + REST + Audio WS) + Plugin móvil opcional**

| Fase | Estrategia | Qué resuelve |
|---|---|---|
| **MVP (Fase 1)** | **Conexión directa HTTPS/WSS al Gateway (`:9120`)** vía Tailscale, LAN o URL pública (`webapp.public_url`). Auth por **QR (URL + Session Token)**, **Basic Auth** o **OAuth RFC 8252 (Nous / OIDC)**. | Chat ultra-fluido con todos los bots/perfiles, streaming de texto y reasoning, píldoras de tool calls, tarjetas de aprobación/clarify en 1 toque, voz walkie-talkie (STT/TTS streaming + fallback HTTP compatible con Parakeet STT), adjuntos de cámara/archivos. **Cero infraestructura cloud propia requerida.** |
| **Fase 2** | **Integración con `hermes-mobile-app-connector` (v2.0.3)** | Notificaciones push E2EE (FCM vía push relay open-source autoalojable o relay comunitario) para recibir alertas de respuestas, crons y aprobaciones con la app cerrada. |
| **Fase 3** | **Device Access Bridge + Multi-bot Rooms + Hermes Cloud** | Permitir que tus bots lean/creen eventos de Calendario, alarmas o métricas de Health Connect (opt-in), salas grupales (`groups.*`), y soporte opcional de máquinas Hermes Cloud (`/api/cloud/*`). |

### Por qué esta estrategia vence a las alternativas

1. **Vs. OpenAI API Server (`:8642`)**: El puerto `9120` (`/api/ws`) es el único protocolo con **voz nativa** (STT/TTS streaming + Parakeet/Whisper en host), **catálogo completo de bots/perfiles con avatares y mascotas**, **`clarify`/`sudo`/`secret` interactivos**, **reconexión con replay por secuencia**, y **rutas del plugin móvil**.
2. **Vs. crear un plugin propio de transporte o depender de una cuenta cloud**: No obliga al usuario a instalar hacks no oficiales ni a pasar sus conversaciones privadas por servidores de terceros. Funciona hoy mismo contra cualquier Hermes `1.0.x` estándar.
3. **Privacidad y seguridad por diseño**:
   - Tráfico 100% directo extremo-a-extremo sobre TLS (Tailscale HTTPS o reverse proxy TLS).
   - Emparejamiento en 5 segundos mediante QR (sin tipear URLs ni tokens largos en el celular), complementado con enlaces `hermes://` o URL manual (Tailscale/LAN/HTTPS) y validación instantánea contra `GET /api/health`.
   - Cero tokens en URLs persistentes cuando se usan tickets efímeros (`/api/auth/ws-ticket` o `/api/webapp/socket-ticket`).

---

## 6. Checklist de contrato para Arquitectura y UI/UX

Puntos clave que `@stack-architect` y `@ui-designer` deben contemplar desde el día 1:

- **Entidades de primer nivel en Home (`All · Agents · Groups · Projects`)**:
  - **Agents**: `profiles.list` (`name`, `display_name`, `description`, `model`, `has_avatar`, `last_session`, y opcionalmente `pet.info`).
  - **Groups**: `groups.list` + `groups.state` + `groups.log` + `groups.send` + `groups.approve` + evento `groups.changed`.
  - **Projects**: `projects.tree` (soporta `pinned_ids` y devuelve `ProjectTreeNode` con `sessionCount`, `previewSessions`, `repos`) + `projects.project_sessions` al abrir un proyecto + evento `projects.changed`.
- **Estados en tiempo real del Bot** (directamente derivados de los eventos WS):
  - `idle` (listo)
  - `listening` (micrófono abierto / `transcribe-stream` activo con `partial` en vivo)
  - `thinking` (`message.start` / `reasoning.delta` / `thinking.delta`)
  - `using_tool` (`tool.start` / `tool.progress` → píldora colapsable con nombre legible y progreso)
  - `waiting_approval` (`approval` / `clarify` / `sudo` / `secret` → tarjeta gigante de 1 toque; también soporta `request.cancel`)
  - `speaking` (`speak-stream` reproduciendo PCM, con botón grande de interrupción/barge-in)
- **Resiliencia móvil**: El cliente WS debe implementar heartbeat (15s), reconexión con backoff exponencial, `client.hello` con `watermarks` por `session_id` y recuperación de `open_requests` tras cambiar de Wi-Fi a 5G o volver del segundo plano.
- **Audio híbrido sin sorpresas (solo STT en Doomie)**: Intentar primero `WS /api/audio/transcribe-stream` (para subtítulos en vivo); si el servidor devuelve `no live STT`, caer de forma transparente a grabación local + `POST /api/audio/transcribe` (así funcionan motores locales rapidísimos como Parakeet STT o `faster-whisper` sin configuración extra en la app), o bien usar **Parakeet v3 on-device** en el teléfono. *(Nota: Doomie es estrictamente STT-only — no reproduce respuestas por TTS.)*
- **Onboarding de conexión**: Ofrecer caminos claros en la pantalla de Quick Connect: (1) **Escanear QR** (URL + método de auth, o desde imagen/portapapeles), (2) **Enlace `hermes://connect` o URL manual** (`https://your-hermes-host:9120` vía Tailscale/LAN/HTTPS) con historial de servidores guardados, (3) **Login interactivo** (detectando automáticamente `/api/auth/providers`: Token, Contraseña, Nous Portal u OIDC).
