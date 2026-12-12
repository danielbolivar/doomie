# Design system and UX spec: **Doomie** (`hermes-android`)

> **Public design document 03 · v1.0 “Midnight Mint”**
> The canonical visual and interaction spec for **Doomie — the Android companion for Hermes Agent** (`danielbolivar/hermes-android`), talking to your **Hermes Agent 1.0.x** bots.
> Interactive prototype: [`docs/prototype/index.html`](prototype/index.html). The three directions we compared before choosing are archived in [`docs/prototype/directions.html`](prototype/directions.html).
> Protocol and stack references: [01 · Hermes connectivity](01-hermes-connectivity.md), [02 · Tech stack and architecture](02-tech-stack-architecture.md).

---

## 0. In thirty seconds

- **A messenger you already know how to use.** Home is a plain chat list, like WhatsApp or Telegram: Agents, Groups and Projects in one list, filters on top, one big **Talk** button bottom right.
- **Midnight Mint.** Obsidian `#0E1117`, solid slate `#171B24`, one mint accent `#46DCA8`. Dark first, flat and matte. **Zero glow, zero blur, zero gradients behind things.**
- **Less is more.** Every row shows an avatar, a name, one preview line, a time, and a badge only when you need to act. Nothing else.
- **The buddies carry the charm.** Each agent is a small matte buddy whose face changes with what the agent is really doing on your server (thinking, using a tool, waiting for your OK, speaking).
- **Pin what matters.** Long-press any agent, group or project to pin it to the top. Long-press **Talk** to choose who answers by default.
- **Faithful to Hermes 1.0.x.** Every element maps to a real RPC, event or endpoint of the Gateway on `:9120`. Nothing is invented.

---

## 1. Principles

1. **Stupidly simple.** Open the app, tap a chat or tap Talk. Everything stays on the surface in plain English.
2. **Thumb first.** Frequent actions live in the bottom third. Touch targets are `48 dp` minimum, `56–64 dp` for main actions, `88 dp` for the voice button.
3. **Less is more.** Minimal chrome, generous spacing, one accent. Detail appears only when it helps you decide something.
4. **Cute through character, calm through the system.** The buddies are expressive; the interface stays quiet and neutral so the buddies stand out.
5. **Technical detail is one tap away, never in the way.** Reasoning (`reasoning.delta`), tools (`tool.*`) and approval commands are collapsed lines you can open.
6. **Nothing invented.** Every UI element corresponds to Hermes 1.0.x: `profiles.*`, `groups.*`, `projects.*`, `session.*`, `/api/audio/*`, and the optional `hermes-mobile-app-connector` plugin.

---

## 2. How we got here

### 2.1. What the user asked for

The direction was shaped by the user's own feedback across three review rounds:

| Feedback | Decision |
|---|---|
| Dark mode felt better than the warm light clay-and-paper draft (v0.2). | Dark first. The light draft is retired. |
| The quirky display font did not land. | **Plus Jakarta Sans** for everything (friendly geometric, no ink traps) + **JetBrains Mono** for commands. |
| Chat, Voice and Connect were good; Home was not. | Chat, Voice and Connect kept their structure. Home was rebuilt. |
| “Make Home simple, like Telegram or WhatsApp.” | Home is a plain chat list: rows, filters and one Talk button. |
| Remove the server pill at the top left. | Gone. The server lives in Settings; an offline banner appears only when the server is unreachable. |
| “I don't like glowy effects.” | Flat surfaces and crisp 1 dp hairlines only. Radial glows, blurred halos, glass, LED bloom and glowing shadows were all removed. |
| Groups, projects and agents should all be first-class. | One list with `All · Agents · Groups · Projects` filters, mapped to `profiles.*`, `groups.*` and `projects.*`. |
| “Less is more: minimalist, with just enough detail.” | Rows carry only the essentials. One FAB. One slim update row. |
| Everything in English. | 100% English UI copy. |
| Choose who Talk calls; pin things. | Default Talk agent and Pin / Unpin are first-class features (sections 6.1 and 6.6). |

Three dark directions were prototyped side by side (Midnight Mint, Pocket Toy, Nordic Ink). The user chose **Midnight Mint**.

### 2.2. How `taste-skill` informed the restraint

We used [`taste-skill`](https://github.com/Leonxlnx/taste-skill) (an anti-slop design skill) as an audit of the first drafts:

| `taste-skill` rule | How it shows up here |
|---|---|
| Keep the interface 90–95% neutral; colour comes from the product. | Neutral slate surfaces; colour comes from the buddies. |
| One accent; only the main action is filled with it. | Mint is reserved for the main action of each view, the active filter, unread badges and focus. |
| Never violet or lavender. | Violet appears nowhere. “Thinking” is shown by a buddy face. |
| One system: one button pair, one radius family, one icon set. | Primary (mint) + secondary (tonal) buttons; radii `12 / 16 / 20 / 28`; one hand-drawn line icon set. |
| Contrast comes from hierarchy; nothing under 13 sp. | Ink for reading, muted only for meta. Every pair passes WCAG AA (section 3.1). |
| Copy: verb + object buttons, plain sentences, full stops. | “Scan QR code”, “Update now”, “Yes, this once”. The UI uses icons, never emoji. |
| Motion only with a purpose; nothing blinks at random. | Movement means state: the buddy's mood, the mic level, progress. |
| No overshoot in UI motion. | Controls use critically damped springs. Only the buddy hops. |

Deliberate deviations: the buddy, being a character, is the only thing allowed to bounce; button press scale is `0.97` so it is visible under a thumb; the app is dark first because the user prefers it.

---

## 3. Visual foundation

### 3.1. Colour (Midnight Mint)

| Token | Use | Hex | Contrast |
|---|---|---|---|
| `bg` | App background | `#0E1117` | |
| `surface` | Sheets, cards, input field | `#171B24` | |
| `surface2` | Secondary (tonal) buttons, chips, code | `#222835` | |
| `ink` | Reading text, icons | `#E8EAEE` | 15.7 : 1 on `bg` |
| `ink2` | Secondary reading text | `#C5CDD8` | 11.8 : 1 on `bg` |
| `muted` | Meta only: times, labels, previews | `#8E97A6` | 6.4 : 1 on `bg`, 5.0 : 1 on `surface2` |
| `line` | 1 dp hairlines | white at 8% | |
| `accent` | Main action, active filter, unread badge, focus | `#46DCA8` | 10.9 : 1 on `bg` |
| `onAccent` | Text on mint | `#06180F` | 10.5 : 1 |
| `warn` | Only “needs your OK” and risk | `#F0B45A` | 10.2 : 1 on `bg` |
| `onWarn` | Text on amber badge | `#2A1C00` | 9.0 : 1 |
| `bubble` | User message bubble | `#253041` | ink 11.1 : 1 |

Rules:

- One filled mint element per view at most (the FAB on Home, the primary button in sheets).
- Amber appears only when an agent is waiting for you, so it always means something.
- “No” and “Stop” are tonal secondary buttons; red is omitted.
- **Zero glow:** no `radial-gradient` auras, no blurred shadows, no `backdrop-filter`, no drop-shadow bloom on eyes or icons. Separation comes from flat surface steps and 1 dp hairlines.

**Buddy tints** (from the profile's `ui_meta`, or derived from its name): Peach `#F2A88A`, Mint `#7FE0B6`, Sky `#8EC3FF`, Butter `#FFD27A`, Rose `#F2A6B3`, Stone `#C9C2B8`. On Home each buddy sits on a **solid disc** of its tint mixed 24% into `bg`.

### 3.2. Typography

- **Plus Jakarta Sans** (OFL) for all UI text. Headings 800, body 400–600, tight tracking on large sizes.
- **JetBrains Mono** (OFL) only for commands, paths and tool output.
- Both are bundled in `res/font` (no runtime download). The prototype loads them from Google Fonts and falls back to system fonts offline.

| Style | Size / line | Weight | Use |
|---|---|---|---|
| `display` | 28 / 32 sp | 800 | “Doomie” app bar, Connect title |
| `title` | 24 / 28 sp | 800 | Sheet titles, voice captions (24 sp, 700) |
| `rowName` | 17 / 22 sp | 700 | Chat row name, chat header name (18 sp) |
| `body` | 17 / 27 sp | 400 | Bot replies |
| `bodySmall` | 15–16 / 22 sp | 400–600 | Row preview, user bubble, step bodies |
| `label` | 13 sp | 600–700 | Times, filter counts, captions under voice buttons |
| `mono` | 13.5–15 sp | 400–500 | Commands and output |

Sentence case everywhere. Nothing under 13 sp. Numbers keep their unit with a non-breaking space (`2.6 s`, `14 MB`).

### 3.3. Shape, spacing and touch

- **Radii:** `12` small controls and code, `16` command blocks and fields inside cards, `20` cards and rows in sheets, `28` approval cards and sheets. Buttons and chips are full pills.
- **Spacing scale:** `4, 8, 12, 16, 20, 24, 32, 48`. Screen side margin `20 dp`.
- **Elevation:** none. Surfaces step in flat colour; sheets sit on a black 55% scrim.

| Control | Size |
|---|---|
| App bar icons (Search, Settings, Back) | 48 dp |
| Filter chips | 44 dp tall |
| Chat list rows | 80 dp tall, 58 dp avatar |
| Standard buttons, composer field, attach, send | 56 dp |
| Main actions (“Yes, this once”, “Scan QR code”, “Update now”) | 64 dp |
| **Talk FAB** | 64 dp tall pill |
| Voice side buttons | 64 dp |
| **Voice main button** | **88 dp** |

### 3.4. Icons

One line set drawn for the app: 24 grid, 1.9 stroke, round caps and joins, no fills (except the stop square). Icons take the text colour. Set: mic, send, plus, back, down, right, check, close, stop, hand (interrupt), speaker, speaker off, chat, wave, new chat, update, terminal, file, folder, search, bulb (thought), camera, settings, steer, lock, wifi, wifi off, pin, unpin, QR, server, bell, key, user, globe, pen. Shipped as `ImageVector`s in `:core:designsystem`.

---

## 4. The buddy

### 4.1. Anatomy

A soft rounded body in the agent's tint with a flat matte bottom shade (same tint, darker, clipped to the body), two small ears, an antenna with a round tip, and a **dark face plate** with bright eyes and a small mouth — completely flat and matte.

- Built procedurally in Compose `Canvas` (and as SVG in the prototype, `viewBox 120`).
- Sizes: 28 (turn author in chat), 46 (chat header), 58–70 (list rows), 96–132 (sheets and empty states), 208 (voice).
- **Groups:** a duo avatar of two member buddies, overlapping.
- **Projects:** a folder tile with the active agent as a small badge in the corner.
- **Image precedence:** native pet (`pet.info` spritesheet) → profile avatar (`has_avatar` → `profiles.get_asset`) → generated buddy.

### 4.2. Moods mapped to real Hermes events

| Mood | Hermes 1.0.x signal | Face | Body |
|---|---|---|---|
| **Ready** (`idle`) | Connected, no active turn | Rounded eyes, small smile, blinks every ~5 s | Slow breathing (3.6 s) |
| **Listening** | `WS /api/audio/transcribe-stream` open or recording | Bigger eyes | Ears forward; body scales with the **real mic level** |
| **Thinking** | `message.start`, `reasoning.delta`, `thinking.delta` | Looks up to one side, flat mouth | Gentle ±3° sway; two small thought dots |
| **Using a tool** | `tool.generating`, `tool.start`, `tool.progress`, `subagent.*` | Focused narrow eyes | Small rhythmic bob; a gear turns beside it |
| **Needs your OK** (`waiting_approval`) | Server request `approval`, `clarify`, `sudo`, `secret` | Raised brows, wide eyes, small “o” | **One ear raised like a hand**; antenna tip turns amber |
| **Speaking** | `WS /api/audio/speak-stream` playing PCM | Mouth follows the **audio level** | Faster breathing |
| **Done** (`happy`) | `message.complete` without error, approval resolved | `^ ^` eyes, big smile | One spring hop (`dampingRatio 0.5f`), back to Ready after ~1.5 s |
| **Offline** (`sleep`) | WebSocket closed, reconnecting | Closed eyes, a small “z” | Very slow breathing, ears down |

Every mood has a spoken description for TalkBack (“Spark needs your OK to run a command”). Only the change to “Needs your OK” is announced (`LiveRegion.Polite`).

---

## 5. Information architecture

Five places, reached in one or two taps, keeping navigation shallow without a tab bar or drawer.

```mermaid
flowchart TD
    Launch["Open Doomie"] --> Saved{"Saved server reachable?"}
    Saved -- "No" --> Connect["Connect: QR, Tailscale/LAN or address"]
    Connect -- "GET /api/health + auth + client.capabilities" --> Home
    Saved -- "Yes, silent reconnect" --> Home["Home: chat list (Agents, Groups, Projects)"]
    Home -- "Tap agent or group" --> Chat["Chat"]
    Home -- "Tap project" --> Project["Project: its sessions"]
    Project -- "Tap session" --> Chat
    Home -- "Tap Talk FAB" --> Voice["Voice (default Talk agent)"]
    Home -- "Long-press row" --> Ctx["Pin / Unpin · Make default Talk agent · Mark as read"]
    Home -- "Long-press Talk" --> Picker["Default Talk agent picker"]
    Home -- "Settings" --> Settings["Settings: default Talk agent, server, notifications, version"]
    Chat -- "Voice button" --> Voice
    Voice -- "Open chat" --> Chat
    Voice -- "Tap agent name" --> Switch["Switch agent"]
```

---

## 6. Screens

### 6.1. Home: the chat list

**App bar** (64 dp): “Doomie” on the left; **Search** and **Settings** on the right. Nothing else.

**Filters** (one row of 44 dp chips): `All · Agents · Groups · Projects`. The active chip is a soft mint tint with mint text.

**Update row** (only when a new GitHub release exists, only in All): one slim 52 dp row, “Version 1.2.0 is ready · Update”. It opens the update sheet (6.7).

**Offline banner** (only when the server is unreachable): “Can't reach your server. Retrying…” in amber; all buddies switch to Offline.

**Rows** (80 dp, edge to edge, 1 dp hairline starting after the avatar):

| Part | Content |
|---|---|
| Left | 58 dp buddy on its tinted disc (agent), duo avatar (group), or folder + agent badge (project) |
| Middle | Name (17 sp, bold) and **one** preview line (15 sp, muted) |
| Right | Time on top (`now`, `2m`, `12:41`, `Mon`); below it, only when actionable, an unread count in mint or an amber **OK** badge; a small pin glyph before the time on pinned rows |

Preview line states:

- Waiting for approval: “Wants to run npm test” in amber + amber **OK** badge.
- Working: spinner + “Searching the web…” in mint (like “typing…” in a messenger).
- Otherwise: the last message (groups prefix the speaker: “Spark: Build passed, ready to ship?”; projects show “3 chats · Kotlin setup & UI specs”).

**Entities and their Hermes sources:**

| Row type | Source | Tap opens |
|---|---|---|
| Agent | `profiles.list` (`display_name`, `description`, `last_session`, `ui_meta`) + live events | Its chat (`session.resume`) |
| Group | `groups.list`, `groups.state`, `groups.send` | Multi-agent chat, one avatar per speaker |
| Project | `projects.tree`, `projects.project_sessions`, `projects.changed` | Project screen (6.2) |

**Order:** pinned rows first (most recently pinned on top), then everything else by most recent activity. Opening a chat clears its unread count.

**Search** (magnifier): a 48 dp field slides in under the app bar and filters rows by name as you type.

**Talk FAB** (bottom right, 64 dp pill, mint): shows the **default Talk agent's buddy** and the word “Talk”. Tap starts Voice with that agent. **Long-press** opens the Default Talk agent picker. Its accessible name says both: “Talk with Doomie. Long-press to choose your default Talk agent.”

**Long-press a row** (also right-click or Shift+F10 / Menu key): a small sheet with the item's avatar and name, then:

- **Pin to top** / **Unpin**
- **Make default Talk agent** (agents only; shows “Default Talk agent” when it already is)
- **Mark as read** (only enabled with unread messages)

Pins and the default Talk agent are stored locally (Proto DataStore) per server; pinned IDs are passed as `pinned_ids` to `projects.tree` and `projects.project_sessions`.

### 6.2. Project

App bar with Back, the project name and “3 chats · Hermes project”. Below, the project's sessions as rows (agent buddy, session title, “Agent: last line”, time). Tap a session to open its chat; the chat starts with a quiet header line “hermes-android · Kotlin setup” and Back returns to the project. The Talk FAB stays.

### 6.3. Chat

- **Header** (68 dp): Back, buddy (or duo avatar), name and a one-word live status (“Ready”, “Thinking”, “Using the terminal”, “Needs your OK” in amber), New conversation (`session.create`), Voice.
- **Thread:**
  - Your messages: `bubble` pill, bottom-right corner tucked.
  - The agent writes directly on the background, no bubble; each turn starts with a 28 dp buddy and the agent's name. Streaming `message.delta` (~30 fps) without scroll jumps.
  - **Steps** are 44 dp lines with an icon in a tonal circle: “Thinking” → “Thought · 2 s”; “Running the tests · 1 s, 2 s…” → “Ran the tests · 2.6 s”. Tap to expand the reasoning or the `tool.complete` summary, diff or output. `tool.output_risk` adds “Check the output” in amber. Sub-agents collapse into one line (“2 helpers working”).
  - In groups, every turn shows the speaking agent's buddy and name.
- **Approval card** (`approval`), amber tint, 28 dp radius:
  - Raised-ear buddy + “Spark wants to run the tests” + one line of why.
  - Command collapsed in mono (`npm test`) with **Details** (folder `path`, `tool_name`, risk according to Hermes).
  - **Yes, this once** (primary, 64 dp) and **No** (secondary, 64 dp).
  - Below, only what `choices` allows: **This session** and **Always** (48 dp, secondary).
  - **High-risk guardrail:** when Hermes marks `risk` high (deletes, overwrites, network, `sudo`), the card adds an amber lock line “High risk: deletes files. Can only be approved this once.” and **the app hides “This session” and “Always” even if they arrive in `choices`**.
  - After a decision the card collapses into a line: “Approved once · `npm test`”, “You said no · `npm test`”, or “Resolved on another device” (`request.cancel`).
  - **`clarify`:** one 56 dp button per option (+ `clarify.lock` for batches) and “Write another answer”.
  - **`sudo` / `secret`:** a sheet with a lock, a masked field (autofill and clipboard history off) and **Send** (64 dp).
- **While the agent replies:** **Stop** (`session.interrupt`) appears above the composer. Typing turns the send button into **Steer** (`session.steer`); your message is tagged “Steer” and the reply continues.
- **Composer:** Attach (56 dp), field “Message Spark” (56 dp, grows to 4 lines), mic/send (56 dp). Attach opens two large tiles: **Photo or camera** (`image.attach_bytes`) and **File or PDF** (`POST /api/chat/file-upload` + `file.attach`). Long-press the mic to dictate into the field.
- **Empty state:** large buddy, the agent's name, “Write something, or tap the mic to talk out loud.”

### 6.4. Voice

- **On entry:** `POST /api/audio/stt-lease` and `tts-lease` warm the local engines (Parakeet, `faster-whisper`).
- **Header:** close (down chevron) and the **agent name as a button with a chevron**: one tap opens “Talk to” to switch agents without leaving voice (the default agent is labelled).
- **Centre:** 208 dp buddy on a flat tinted disc. Only the real mic level and the buddy move.
- **Captions** (24 sp, 700) with the speaker above (“You”, “Spark”):
  - Live STT (`transcribe-stream`): words appear muted (partial) and turn ink (final).
  - Batch STT (`POST /api/audio/transcribe`, automatic fallback): level bars while you speak, a brief “Transcribing…”, then the final text.
  - Reply (`speak-stream`): the sentence being spoken.
- **Controls:**
  - Left (64 dp): **Voice on / Text only**.
  - Centre (88 dp, mint): **Tap to talk** → **Tap to send** → (thinking) **Tap to stop** → (speaking) **Tap to interrupt**, which cuts audio instantly (`{"stop": true}` on `speak-stream` + `session.interrupt`) and listens again. The level is a crisp outline ring that moves outward, not a glow.
  - Right (64 dp): **Open chat**, with the history in sync.
- **Approval during voice:** a sheet with the same card and the same two 64 dp buttons; the call stays open. The high-risk guardrail applies.

### 6.5. Connect

- Sleeping buddy, “Connect your Hermes server”, “Scan the QR code from your server. You only do this once.”
- **Scan QR code** (primary, 64 dp): viewfinder with rounded corners and a scan line; on success the corners turn mint and a check appears. The QR carries the gateway URL and sign-in method.
- **On your network:** servers found via mDNS/NSD or your tailnet, name + mono address (`your-hermes-host:9120 · Tailscale`), one tap to connect.
- **Enter address** (secondary): a sheet with a labelled field (`https://your-hermes-host:9120`).
- **Choose how to sign in:** the app calls `GET /api/auth/providers` and shows **only** what the server has turned on: session token, username and password (`basic`), Nous Portal or OIDC (OAuth 2.0 PKCE, RFC 8252, Custom Tabs).
- **Connecting** sheet: steps tick one by one (Server responds → Signed in → “4 agents, 1 group, 2 projects”), the buddy wakes up and hops, then **See my chats**.
- **Private notifications** (when `GET /api/plugins/hermes-mobile-app-connector/setup` exists): one switch, “Alerts with the app closed. End-to-end encrypted.” It calls `POST …/pair` and keeps `preview_key` in the Keystore.

### 6.6. Settings

A sheet, one row each:

- **Default Talk agent** · “Answers when you tap Talk” → the picker (radio list of agents with their buddies).
- **Server** · “Home server · Hermes 1.0.2” → Connect.
- **Private notifications** · switch.
- **App version** · “Updates from GitHub Releases” · `Doomie v1.1.0`.

### 6.7. In-app updates (GitHub Releases)

1. Background check with `If-None-Match`/ETag; when a release exists, the slim update row appears on Home. Never a dialog.
2. **Update sheet:** happy buddy, “Version 1.2.0 is ready”, “14 MB · from GitHub Releases”, three plain-language notes from the changelog, **Update now** and **Not now**.
3. **Permission once:** if Android does not yet allow installs from the app (`REQUEST_INSTALL_PACKAGES`), an amber row explains why in one sentence and the button becomes **Open permission**.
4. **Inside the button:** “Downloading · 64%” fills the pill, then “Checking the package” (SHA-256 against the release's `SHA256SUMS.txt`, shown in small text), “Package verified”, “Installing” (`PackageInstaller`).
5. **After:** “You're on version 1.2.0”. If verification fails, nothing is installed: “The package doesn't match the published one. Nothing was installed.” with **Try again**.

---

## 7. Copy and voice

Friendly, short and plain; the charm comes from the buddies, and the copy stays factual.

- **Buttons are a verb and an object:** “Scan QR code”, “Update now”, “See my chats”, “Open permission”. Never “Learn more”.
- **Decisions are short:** “Yes, this once” / “No”; scope options say their scope: “This session”, “Always”.
- **Status in human words:** “Thinking”, “Using the terminal”, “Needs your OK”, “Listening”.
- **Full stops and icons:** sentences end with a full stop, and icons do the job emoji would. Adjectives that state no fact are cut.
- **Errors say what happened and what to do:** “Can't reach your server. Check that Hermes is running and that you're on the same network or on Tailscale.”

| Moment | Copy |
|---|---|
| App bar | “Doomie” |
| Pending approval preview | “Wants to run npm test” + **OK** |
| Approval card | “Spark wants to run the tests” · “To check whether the change breaks anything.” |
| Resolved | “Approved once · `npm test`” / “You said no · `npm test`” / “Resolved on another device” |
| Steps | “Thinking” → “Thought · 2 s”; “Running the tests” → “Ran the tests · 2.6 s” |
| Steer sent | “Your steer landed without stopping the reply” |
| Pin | “Pin to top” / “Unpin” → toast “Pinned Crumb” |
| Default Talk agent | “Who answers when you tap Talk.” → toast “Talk now goes to Compass” |
| Voice idle | “Tap the button and talk to Spark.” |
| Voice interrupted | “I'm listening…” |
| Connect | “Connect your Hermes server” |
| Update | “Version 1.2.0 is ready” → “You're on version 1.2.0” |
| Offline | “Can't reach your server. Retrying…” |

---

## 8. Motion and haptics

Movement means state. With “Remove animations” on, everything rests in its final state and changes fade in 150 ms.

| Interaction | Animation (Compose) | Physics | Haptic (`HapticFeedbackConstants`) |
|---|---|---|---|
| Press a button or row | `scale 1 → 0.97` (round buttons `0.94`) | `spring(dampingRatio = 1f, stiffness = Spring.StiffnessHigh)` | `KEYBOARD_TAP` |
| Long-press a row or Talk | Context sheet rises | After 480 ms hold; `tween(360, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` | `LONG_PRESS` |
| Pin / Unpin | Row moves to its new place | `animateItem(spring(1f, StiffnessMediumLow))` | `CLOCK_TICK` |
| Expand a step or command | Fades in with an 8 dp rise | `tween(240, EaseOutCubic)` | `CLOCK_TICK` |
| Approval arrives | Card rises 8 dp; buddy raises an ear | `tween(360, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` | `GESTURE_START` |
| “Yes, this once” | Card collapses into a line; buddy hops | UI `dampingRatio 1f`; **buddy `dampingRatio 0.5f, stiffness 380f`** | `CONFIRM` |
| “No” or “Stop” | Card collapses, neutral face | `tween(200)` | `REJECT` |
| Mic ↔ send ↔ Steer | Icon and width morph | `spring(1f, StiffnessMedium)` | `CLOCK_TICK` |
| Listening | Disc ring and buddy follow mic RMS | 60 Hz sampling, exponential smoothing (`α ≈ 0.35`) | `LONG_PRESS` on open, `GESTURE_END` on send |
| Barge-in | Audio cut in < 20 ms; buddy listens | Immediate | `CONTEXT_CLICK` |
| Sheets | Rise with scrim; Predictive Back drags them | `tween(360, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` | none |
| Update download | Fill inside the button, then a check | Linear progress; check `dampingRatio 1f` | `CONFIRM` on verification |

Loops allowed only while their state lasts: buddy breathing (3.6 s), blink (~5 s), gear (2.4 s), spinner (1 s), QR scan line.

---

## 9. Accessibility

- **Dynamic type to 200%** without clipping; with `fontScale ≥ 1.4` “Yes, this once” and “No” stack vertically and rows grow taller.
- **Contrast:** every pair in 3.1 passes WCAG AA; reading text passes AAA.
- **TalkBack:** rows read as one sentence (“Pinned. Spark. Needs your OK: wants to run npm test. now”); icon buttons have names; long-press actions are also exposed as custom accessibility actions (Pin, Unpin, Make default Talk agent, Mark as read); sheets trap focus and close with Back.
- **Not colour alone:** “Needs your OK” has text and a face change as well as amber.
- **Reduced motion:** no loops; moods change without movement.
- **One hand:** every main action fits in the bottom third of a 6.7″ phone.

---

## 10. Compose tokens for `:core:designsystem`

```kotlin
object MintColors {
    val Bg = Color(0xFF0E1117)
    val Surface = Color(0xFF171B24)
    val Surface2 = Color(0xFF222835)
    val Ink = Color(0xFFE8EAEE)
    val Ink2 = Color(0xFFC5CDD8)
    val Muted = Color(0xFF8E97A6)
    val Line = Color(0x14FFFFFF)        // white at 8%
    val Accent = Color(0xFF46DCA8)
    val OnAccent = Color(0xFF06180F)
    val Warn = Color(0xFFF0B45A)        // approvals and risk only
    val OnWarn = Color(0xFF2A1C00)
    val Bubble = Color(0xFF253041)
}

val MidnightMint = darkColorScheme(
    background = MintColors.Bg, surface = MintColors.Surface,
    surfaceContainerHigh = MintColors.Surface2,
    onBackground = MintColors.Ink, onSurface = MintColors.Ink,
    onSurfaceVariant = MintColors.Muted, outlineVariant = MintColors.Line,
    primary = MintColors.Accent, onPrimary = MintColors.OnAccent,
    tertiary = MintColors.Warn, onTertiary = MintColors.OnWarn,
)

object MintShapes { val sm = 12.dp; val md = 16.dp; val lg = 20.dp; val xl = 28.dp }
object MintTouch { val icon = 48.dp; val chip = 44.dp; val row = 80.dp; val std = 56.dp; val key = 64.dp; val voice = 88.dp }

val UiSpring = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)   // controls
val BuddyHop = spring<Float>(dampingRatio = 0.5f, stiffness = 380f)                  // the buddy only
```

Dynamic colour (Material You) is off by default so the identity stays consistent; it can be offered later as an option.

---

## 11. Prototype files

- **[`docs/prototype/index.html`](prototype/index.html): the canonical Midnight Mint prototype.** One live phone with Chats, Chat, Voice and Connect; `All · Agents · Groups · Projects` filters and search; long-press or right-click to Pin / Unpin; long-press Talk (or Settings) to pick the default Talk agent; agent switcher in the voice header; approvals with the high-risk guardrail; live and batch STT; GitHub update flow; Online / Offline; and the eight buddy moods. Self-contained HTML/CSS/JS, no build step.
- [`docs/prototype/directions.html`](prototype/directions.html): the three dark directions we compared (archive).

All prototype data is sample data: fictional agents and placeholder addresses (`your-hermes-host`, `hermes.local`). No real hosts, IPs, tokens or personal data.
