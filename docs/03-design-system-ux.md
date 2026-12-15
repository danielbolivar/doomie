# Design System & UX Specification: **Doomie Tinta**

> **Canonical Design Document 03 · v2.0 “Doomie Tinta”**
> Single source of truth for visual design, motion, haptics, information architecture, and interaction patterns in **Doomie** (`danielbolivar/doomie`), the native Android companion for **Hermes Agent**.
> Supersedes v1.0 “Midnight Mint”. Protocol and stack references: [01 · Hermes connectivity](01-hermes-connectivity.md), [02 · Tech stack and architecture](02-tech-stack-architecture.md).

---

## 0. In Thirty Seconds

- **Doomie Tinta = Pure Monochrome Ink & Paper (Dark & Light).** Flat neutral canvases (`#09090B` dark / `#FFFFFF` light) with subtle tonal surface steps (`bg → surface → surfaceElevated → surface3`). **Zero borders on cards, blocks, dock, or stage selectors.** Zero glow, zero radial halos, zero heavy boxes.
- **Colour comes from the Buddies and meaning, never decoration.** The animated agent buddies (defaulting to a warm **Cream visor `#F4EFE6`** with crisp ink eyes/smile and rosy cheeks, globally customizable in Settings) carry warmth and personality. **Electric Sky Blue** (`#60A5FA` dark / `#2563EB` light) marks links, active brand emphasis, unread counts, and quote/search focus. **Matte status dots** (`7 dp`, no glow) communicate state only where needed (Routines, live connectivity). **Soft amber** is reserved strictly for human-in-the-loop warnings/risk.
- **Full-screen editorial views over modals.** Creating entities (`Agent`, `Group`, `Project`, `Routine`), `Manage group`, `Routine detail`, `Settings`, `Connect`, and text selection (`MessageSelectOverlay`) open as calm full-screen editorial pages — never cramped tall bottom sheets.
- **One unified Full-Bleed Horizontal Band selection language across Home, Routines & Chat.** Row spotlight (long-press), Quote Jump focus, Global Search focus, and active Session History rows all highlight as **edge-to-edge horizontal bands** (`surface` for Spotlight, translucent `accent` for focus/active — zero rounded capsules, zero borders, generous vertical breathing room, zero layout/padding jump) paired with finger-anchored flat popovers.
- **Offline-first & optimistic by default.** Messages appear immediately on tap, audio stays playable while `"Transcribing…"`, unread badges clear locally on exit, and Room-persisted outbox messages support tap-to-recover (`Retry / Edit / Cancel`).
- **Adaptive & localized.** Clean 2-pane Master-Detail layout on tablets, foldables, and wide landscape (`≥ 840 dp` or `≥ 600 dp` landscape), full EN + ES localization, and Share-to-Doomie / `Ask Doomie` (`ACTION_PROCESS_TEXT`) staging into composer drafts without ever auto-sending.

---

## 1. Core Principles & Guardrails

1. **Less is more — flat matte restraint.** Separation comes from tonal surface steps (`bg → surface → surfaceElevated → surface3`) and crisp `0.75 dp` hairlines. Never draw borders around cards, blocks, dock capsules, option rows, or spotlighted messages.
2. **Thumb-first & fluid.** Primary navigation lives in the bottom **D5-D Morph Dock**. Minimum touch target is **`44 dp`** (`48 dp` for icon buttons, `52 dp` for primary CTAs). Every screen transition, popover, overlay, and zoom gesture animates smoothly — zero hard snaps.
3. **Human-in-the-loop lives directly on the canvas.** Both `ApprovalCard` and `ClarifyCard` integrate into the conversation as calm editorial asks with zero heavy boxes.
4. **Pure English UI copy, sentence case everywhere.** No `ALL CAPS` section headers, no emoji in chrome, verb + object buttons (`Scan QR code`, `Run now`, `Update now`), tabular numerals (`tnum`) on all timers, counts, and percentages.
5. **Offline-first & faithful to Hermes.** Every screen maps directly to real Hermes RPCs/events (`profiles.*`, `groups.*`, `projects.*`, `session.*`, `cron.*`, `kanban.*`, `/api/audio/*`, `hermes-mobile-app-connector`).

---

## 2. How We Got Here (v1.0 → v2.0 Evolution)

| Era / Feedback | Standardized Decision in v2.0 “Doomie Tinta” |
|---|---|
| v1.0 “Midnight Mint” (`#0E1117` + green `#46DCA8`, dark-only) | Evolved to **Doomie Tinta**: pure monochrome Dark (`#09090B`) & Light (`#FFFFFF`) + **Electric Sky Blue** (`#60A5FA` / `#2563EB`) brand accent. Legacy green retired from chrome. |
| Top filter chips + heavy bottom-right Talk FAB | Replaced by centered **D5-D Morph Dock** (5 tabs: `All · Agents · Groups · Projects · Routines` + `+` **Speed-Dial Pills**) and Telegram/WhatsApp hold-to-record voice directly in Chat. |
| Heavy modal bottom sheets for creation, group management & routine details | Replaced with **full-screen editorial pages** (`New agent/group/project/routine`, `Manage group`, `Routine detail`, `Settings`, `Connect`, `Select overlay`). |
| Cluttered 3-dot message buttons & Material `DropdownMenu` floating out of context | Unified **Borderless Spotlight + Finger-Anchored `Popup`** across Home and Chat; snug `8 dp` attach `Popup` above `+`; custom Compose 1.13 `TextContextMenuProvider` (`Copy · Quote`). |
| Heavy amber `ApprovalCard` & `ClarifyCard` boxes | `ApprovalCard` → **Soft Chat Ask (sin caja)**. `ClarifyCard` → **Opción 1 · Editorial Radio** in pure monochrome contrast (white in Dark, black in Light, `0.75 dp` hairlines, zero boxes). |
| Routines & Project Kanban additions | **Routines** live in Dock tab 5 using **R1** flat list + `7 dp` matte left status dot → full-screen detail. **Kanban** lives inside `ProjectScreen` (`Chats \| Board` switcher) using **Column Pager + S3** flat borderless tonal stage selectors (`surface → surface3`). |
| Buddy visor & selectable app icons (v0.6.x) | **Cream (`#F4EFE6`)** adopted as the default global Buddy visor (with 6 curated global presets: `Cream · Paper · Obsidian · Slate · Midnight · Espresso`) and mirrored 1:1 across 6 selectable plush `MidnightMintBuddy` adaptive launcher icons. |

---

## 3. Visual Foundation

### 3.1. Colour Tokens (`TintaColors`)

All composables read from `Tinta.colors` (never hardcode hex values or dark-only constants inline).

| Token | Dark Tinta | Light Tinta | Semantic Role |
|---|---|---|---|
| `bg` | `#09090B` | `#FFFFFF` | Primary app canvas & reading background |
| `surface` | `#141418` | `#F3F3F6` | Flat tonal blocks, dock, composer pill, inactive pills, Kanban columns |
| `surfaceElevated` | `#202026` | `#E6E6EC` | Active dock tab, tonal buttons, popovers, table headers, code blocks |
| `surface3` | `#2B2B33` | `#D8D8E0` | Active S3 Kanban stage pill, nested elevated controls |
| `hairline` | `#FFFFFF` @ 7.5% | `#09090B` @ 7.5% | `0.75 dp` list & editorial option dividers |
| `hairlineStrong` | `#FFFFFF` @ 18% | `#09090B` @ 16% | Focused dividers, popover outer hairline, sheet handles |
| `primary` | `#FAFAFA` | `#09090B` | Primary CTA fill, monochrome active selection (ClarifyCard radio/check, segmented control) |
| `onPrimary` | `#09090B` | `#FFFFFF` | Text/icons on `primary` |
| `accent` | `#60A5FA` | `#2563EB` | Electric Sky Blue: links, unread badges, copy/quote highlight, active tool pulse, connected dot, update progress |
| `accentSoft` | `#60A5FA` @ 14% | `#2563EB` @ 10% | Subtle highlight wash (quote jump pulse, selected link tint) |
| `onAccent` | `#071324` | `#FFFFFF` | Text/icons on `accent` |
| `ink` | `#FAFAFA` | `#09090B` | Primary reading text & active icons |
| `inkSecondary` | `#C2C2C8` | `#4A4A52` | Secondary copy, speaker names, inactive labels |
| `inkMuted` | `#8E8E96` | `#63636B` | Timestamps, previews, helper text (WCAG AA ≥ 4.8:1 on `surface`) |
| `inkDim` | `#5A5A63` | `#71717A` | Paused status dot, placeholders, disabled glyphs (WCAG AA contrast on Paper) |
| `userBubble` | `#1E1E24` | `#111114` | User chat message & voice-note bubble |
| `onUserBubble` | `#FAFAFA` | `#FFFFFF` | Text & waveform inside user bubble |
| `amber` | `#E5AE58` | `#B86E0E` | Human-in-the-loop risk / warning / blocked state only |
| `danger` | `#E06C6C` | `#C63A3A` | Destructive actions (`Disconnect`, `Delete`), error states, recording dot |
| `scrim` | `#09090B` @ 60% | `#09090B` @ 40% | Scrim behind full-screen sheets/overlays |

**Matte Status Dots (Routines & Connectivity — `7 dp` circle, zero glow/halo):**
- **Active / Healthy:** Mint matte (`#7FE0B6` dark / `#169868` light)
- **Running / Live:** Electric Sky Blue (`accent`, gentle opacity pulse only while running)
- **Warning / Needs Attention:** Amber (`amber`)
- **Failed / Error:** Danger (`danger`)
- **Paused / Disabled:** Dim (`inkDim`)

### 3.2. Typography

- **UI Sans:** **Plus Jakarta Sans** — strict 3-step weight ladder: **`400` Regular**, **`500` Medium**, **`600` SemiBold** (no ExtraBold soup).
- **Monospace:** **JetBrains Mono** (`400`, `500`) — commands, URLs, git branch pills, SHA-256 hashes, code blocks, server addresses.
- **Tabular numerals (`tnum`):** enabled on `labelLarge`, `labelMedium`, `labelSmall`, and `bodySmall` so timers, counts, and download percentages never jitter horizontally.
- **Transcripts:** Voice-note transcripts render in **`FontStyle.Italic`** (`13 sp / 19 sp lineHeight`), with generous vertical padding so descenders (`p`, `g`, `q`, `y`) never clip.

| Token | Size / Line | Weight | Use |
|---|---|---|---|
| `displayMedium` | 26 / 32 sp | 600 | First-run onboarding hero title |
| `headlineSmall` | 20 / 26 sp | 600 | Full-screen editorial headers (`Settings`, `Manage group`, `Create`) |
| `titleLarge` | 20 / 25 sp | 600 | Top app bar title (`Doomie`, Chat/Project/Routine title) |
| `titleMedium` | 16 / 22 sp | 600 | Empty-state headings, section titles |
| `titleSmall` | 14 / 19 sp | 500 | List row titles, agent turn headers, settings row labels |
| `bodyLarge` | 16 / 24 sp | 400 | Agent & user chat prose, Clarify/Approval questions |
| `bodyMedium` | 14 / 20 sp | 400 | Composer input, popover items, form fields |
| `bodySmall` | 13 / 18 sp | 400 | Row previews, subtitles, italic voice transcripts (`19 sp` lineHeight) |
| `labelLarge` | 14 / 19 sp | 600 | Primary & tonal buttons (`tnum`) |
| `labelMedium` | 13 / 17 sp | 500 | Chips, badges, segmented controls (`tnum`) |
| `labelSmall` | 12 / 16 sp | 400 | Timestamps, counters, durations (`tnum`) |
| `HermesMonoStyle` | 13 / 19 sp | 400 | Commands, branches, code, detected URLs |

### 3.3. Shape, Spacing & Touch Floor

- **Radii (`MintShapes`):** `sm = 12.dp` (code, inputs, compact chips), `md = 16.dp` (settings blocks, popovers `14.dp`, task cards `14.dp`), `lg = 20.dp` (user bubbles, Kanban columns), `xl = 28.dp` (sheets), `CircleShape` (dock, segmented controls, pills, buttons).
- **Spacing scale:** `4, 8, 12, 16, 20, 24, 32 dp`. Screen horizontal margin: `16–20 dp`.
- **Touch targets (`MintTouch`):**
  - Minimum interactive floor: **`44.dp`** (chips, compact pills via touch padding, close icons, list actions).
  - App bar icons: `48.dp`.
  - Standard buttons & composer pill: `52.dp`.
  - Chat / Home / Routine list rows: `68–76.dp`.
- **Keyboard rule:** Every screen, overlay, or bottom sheet containing text inputs **must** apply `.imePadding()` and `.verticalScroll(...)`, plus `skipPartiallyExpanded = true` on `ModalBottomSheet`.

---

## 4. The Buddy & App Icons

- **Canonical Anatomy:** Plush rounded matte coloured body (`classic`, `circle`, `cat`, `diamond`, `cloud`, `hex`, `cube`, `triangle`) with clipped lower chin depth (`lerp(body, Black, 0.22)`), oval ears/antenna (`lerp(body, Black, 0.40)` + bright antenna tip), capsule visor defaulting to warm **Cream (`#F4EFE6`)** with a crisp `1.1` hairline border (`#1F09090B`), subtle rosy cheek blush (`#E11D48` @ 24–29% on light visors, `#FF8FA3` @ 45% on dark visors), and high-contrast pill eyes + smile (`#09090B` ink on light visors, `#F8FAFC` on dark visors).
- **Global Buddy Visor Presets:** Configured once for all buddies in **Settings → Appearance** across 6 curated swatches: `Cream` (`#F4EFE6`, default), `Paper` (`#FFFFFF`), `Obsidian` (`#09090B`), `Slate` (`#1E293B`), `Midnight` (`#172554`), and `Espresso` (`#271C19`).
- **No heavy disc on canvases:** On Home, Chat, Approvals, and Onboarding, buddies float cleanly (`showDisc = false`).
- **Hero Shared Element:** `sharedBuddyElement("buddy-<key>")` smoothly morphs the buddy from Home rows into both **ChatScreen** and **ProjectScreen** top bars.
- **Moods (mapped to live Hermes events):** `IDLE`, `LISTENING`, `THINKING`, `USING_TOOL`, `WAITING_APPROVAL`, `SPEAKING`, `HAPPY`, `SLEEPING`.
- **120 fps Performance Contract:**
  - Infinite animations run **only** for the buddy's active `mood` (idle list avatars never run unused tool/think/sleep animations).
  - Body & gear `Path` objects are cached per `(shape, size)` rather than allocated per frame.
  - Light-mode accessory highlights adapt luminance so antenna tips and thinking dots remain crisp on `#FFFFFF`.
  - Uploaded photo avatars (`AgentAvatar`) decode off the main thread into a shared LRU `ImageBitmap` cache with `inSampleSize`, preserving subtle mood indicators (e.g. amber ring on `WAITING_APPROVAL`).

### 4.1. Selectable Launcher App Icons (`DoomieAppIcon`)

<p align="center">
  <img src="../assets/app-icons.svg" alt="Doomie selectable launcher icons: Paper, Obsidian, Cobalt, Mint, Amber, Violet" />
</p>

All 6 selectable launcher icons (`<activity-alias>` entries in `AndroidManifest.xml`, selectable under **Settings → Appearance → App icon**) share the **exact `120 × 120` `MidnightMintBuddy` geometry** mapped into Android's `108 × 108 dp` adaptive safe zone (`scale = 0.62`, `translate = (16.8, 18.04)`), including `<clip-path>` chin depth, `#F4EFE6` Cream visor with subtle border, rosy cheek blush, and `#09090B` pill eyes + smile — keeping Settings previews and actual home-screen icons **1:1 identical** (plus a matching plush monochrome silhouette in `ic_launcher_monochrome.xml` for Android Themed Icons).

| Variant | Background | Body | Chin Depth | Ears / Stem | Antenna Tip | Visor & Features |
|---|---|---|---|---|---|---|
| **Paper** *(default)* | `#F7F7F5` | `#09090B` | `#000000` | `#27272A` | `#09090B` | Cream `#F4EFE6` · `#09090B` ink |
| **Obsidian** | `#0B0B0E` | `#F4F4F5` | `#BEBEBF` | `#929293` | `#FCFCFC` | Cream `#F4EFE6` · `#09090B` ink |
| **Cobalt** | `#0B1324` | `#60A5FA` | `#4B81C3` | `#3A6396` | `#D2E6FE` | Cream `#F4EFE6` · `#09090B` ink |
| **Mint** | `#0A1D17` | `#34D399` | `#29A577` | `#1F7F5C` | `#C6F3E2` | Cream `#F4EFE6` · `#09090B` ink |
| **Amber** | `#1A140C` | `#F59E0B` | `#BF7B09` | `#935F07` | `#FCE4BB` | Cream `#F4EFE6` · `#09090B` ink |
| **Violet** | `#141024` | `#A78BFA` | `#826CC3` | `#645396` | `#E6DFFE` | Cream `#F4EFE6` · `#09090B` ink |

---

## 5. Information Architecture & Core Patterns

```mermaid
flowchart TD
    Launch["Open Doomie"] --> Saved{"Server configured?"}
    Saved -- "No" --> Connect["Connect (Onboarding)"]
    Saved -- "Yes" --> Home["Home · D5-D Morph Dock (All · Agents · Groups · Projects · Routines)"]
    Home -- "Pull down / Search icon" --> Search["Focused Search Overlay (Home stays mounted)"]
    Home -- "+ Speed-Dial" --> Create["Full-Screen Create (Agent · Group · Project · Routine)"]
    Home -- "Tap Agent / Group" --> Chat["Chat Screen"]
    Home -- "Tap Project" --> Project["Project Screen (Chats | Board S3)"]
    Home -- "Tap Routine (R1)" --> Routine["Full-Screen Routine Detail"]
    Home -- "Settings icon" --> Settings["Settings (Full-Screen)"]
    Project -- "Tap session / New chat" --> Chat
    Chat -- "Tap Group header" --> ManageGroup["Manage Group (Full-Screen)"]
    Chat -- "Tap Agent header" --> AgentProfile["Agent Profile Sheet"]
    Chat -- "Long-press → Select" --> Select["Editorial Select Overlay (Copy · Quote)"]
    Settings -- "Manage" --> Connect
```

### 5.1. Home & D5-D Morph Dock (`HomeScreen`)
- **Top bar:** `"Doomie"` title left; Search & Settings icons right.
- **D5-D Morph Dock (centered, borderless `surface` capsule, zero bottom scrim):**
  - 5 tabs: **`All` · `Agents` · `Groups` · `Projects` · `Routines`**. Only the active tab expands its label on `surfaceElevated`; inactive tabs show icons only.
  - **Active-tab tap:** scrolls smoothly to top; if already at top, jumps to the next unread conversation.
  - **`+` button:** rotates smoothly `0° → 45°` and reveals **Speed-Dial Pills** (`New agent`, `New group`, `New project`, `New routine`) aligned directly above the `+` button, each opening a **full-screen** create view.
- **Pull-to-Refresh (elastic Tinta gesture):** Pulling down from the top of any Home tab (All, Agents, Groups, Projects, Routines) crosses a tactile threshold (`MintHaptics.thresholdPop`), reveals a borderless zero-shadow refresh pill, and resyncs conversations, agents, groups, projects, and routines from the gateway. Universal search remains accessible via the top search button (`home_search_button`).
- **Chronological recency ordering (`All` & tabs):** Pinned items stay on top (ordered by most recent), and all other conversations across agents, groups, and projects sort strictly by **most recent activity first** (`lastActivityEpochMillis`) — never bucketed by entity type.

### 5.2. Unified Full-Bleed Horizontal Band Spotlight + Finger-Anchored Popover (Home, Routines & Chat)
- Long-pressing a conversation row in Home, a routine row in Routines, **or** a message in Chat triggers the exact same calm visual choreography:
  1. Sibling items gently dim (`alpha = 0.34`).
  2. The targeted row/message lights up with an **edge-to-edge full-width horizontal band** (`colors.surface`, `+10 dp` vertical bleed in Chat via `drawBehind`, **zero border, zero rounded capsule, zero horizontal padding shift**).
  3. Our custom `TintaContextPopover` (`Popup` + `PopupPositionProvider`, never Material `DropdownMenu`) springs in directly above/below the touch coordinates, clamped inside screen margins, and fades/scales smoothly out on dismiss.
  - **Home actions:** `Pin / Unpin`, `Mute / Unmute`, `Add to Home screen`, `Mark as read`.
  - **Chat actions:** Blue monospace detected URL (if present, no header/divider), `Copy`, `Select`, `Quote`, `Share`.
- **Where NOT to use full-bleed bands:** Morph Dock, user bubbles, Settings tonal blocks, and Kanban cards remain rounded tonal surfaces to preserve clear hierarchy.

### 5.3. Chat & Reading Experience (`ChatScreen` & `RichMarkdown`)
- **Top bar:** Back, Hero Buddy (`sharedBuddyElement`) with subtle **Electric Sky Blue pulse during `USING_TOOL`**, title + live status (`Thinking…`, `Using <tool>…`, `Needs your OK`), History, New chat. In **Group chats**, tapping the duo-buddy/title opens **full-screen Manage Group** (freeing top-bar space), with no redundant horizontal member-chip strip below the header (`@` handles mentions cleanly).
- **Messages & Markdown:**
  - Agent replies write directly on `bg`; user messages sit in tucked `userBubble`.
  - Inline links use **Electric Sky Blue** (`colors.accent`) + underline.
  - Inline Markdown images are **tappable** and open the animated fullscreen pinch-to-zoom viewer (animated double-tap zoom + rubber-band spring-back on swipe-down).
  - Code blocks and column-aligned tables display a subtle right-edge fade when horizontally scrollable, and never collide with swipe-right-to-quote.
  - **Quoted replies & single-motion smooth jump:** Quoted replies render with a sleek Electric Sky Blue left bar and subtle `↗` cue inside the bubble (and are also tappable from the composer reply bar). Tapping glides directly in **one uninterrupted motion** to the original message (~28% from top of viewport), illuminates it with a **full-bleed horizontal `accent` band** (`13%` dark / `10%` light, `+10 dp` vertical breathing cushion, zero border), and offers a floating **`Return to quote ↓`** pill to glide right back.
  - **Global Search → Clean Chat Focus:** Opening a message hit or matched conversation from Home's global search lands directly on the matched message (zero extra search bar chrome) with the same **full-bleed horizontal `accent` band** and subtle translucent inline text highlighting across user bubbles, agent Markdown, and voice transcripts.
  - **Session History active band:** Inside the agent session history sheet, sessions render as flat edge-to-edge rows separated by `0.75 dp` hairlines with the active session marked by a full-bleed translucent `accent` band.
  - **Synthetic internal events (`Option A`) & Inter-Agent Handoffs (`Option 4`):** Machine-authored callbacks (`[ASYNC DELEGATION ...]`, `[IMPORTANT: Background ...]`, `[CONTEXT COMPACTION ...]`, etc.) and inter-agent relays (`Message from 🤖 Chief of Staff (@hermes): [no reply needed] ...`) **never** render as user bubbles. Both collapse into quiet 1-line rows (`Used memory ›` family); inter-agent handoffs display the sender's mini plush Buddy, strip raw wire prefixes, and expand 1 flat level with a `2 dp` sender-accent left rail and full `RichMarkdown`. Silent acknowledgements (`Acknowledged silently` / `X · silent`) are hidden by default (toggleable in **Settings → Appearance → Show silent replies**) and never bump Home recency timestamps.
  - **Sticky Date Pill:** Appears discreetly at top-center while scrolling long chats (`Today`, `Yesterday`, `Dec 11`) and fades out 800 ms after scroll settles.
  - **Jump-to-bottom (`↓`) & auto-scroll:** `LazyColumn` carries `28 dp` bottom padding with zero bottom fade/scrim so message timestamps and scrolling lists stay at full contrast all the way to the viewport edge. `stickToBottom` tracks streaming chunks, tool steps, keyboard viewport shrink, and final completion frame (`withFrameNanos`) without ever fighting manual upward scrolling.
- **Human-in-the-Loop (Sin caja):**
  - **`ApprovalCard`:** Borderless conversational ask directly on `bg`, tonal command line with expandable details, 1-tap `Yes, this once` / `No` (high-risk guardrail hides `This session` / `Always`).
  - **`ClarifyCard` (Opción 1 · Editorial Radio, Monochrome):** Borderless question directly on `bg`, clean text rows separated by `0.75 dp` hairlines, monochrome contrast indicators (`primary`: white in Dark, black in Light) for radio dot / multi-select check, inline `"Other…"` bottom-hairline field, and slim monochrome `Send` pill.
- **Selection & Copy Feedback:**
  - `MessageSelectOverlay` enters/exits smoothly (`fade + scale`) and uses Compose 1.13's `LocalTextContextMenuToolbarProvider` + `LocalTextContextMenuDropdownProvider` to show our flat Tinta **`Copy · Quote`** floating popup (100% replacing Android's native toolbar).
  - Copying displays a brief floating **`Copied`** confirmation pill at top-center.
- **Composer & Voice:**
  - Single unified pill: `+` opens a snug `Popup` `8 dp` above `+` (`Camera · Photos · Files`); mic supports tap-to-dictate **and** hold-to-record (slide left to cancel clipped cleanly away from timer, slide up to lock). Voice notes remain playable inline with italic unclipped transcripts (`"Transcribing…"` → italic transcript).
  - **Call-Aware voice capture:** When an active VoIP/phone call is in progress (`MODE_IN_COMMUNICATION`, `MODE_IN_CALL`, or `MODE_CALL_SCREENING`), Doomie never requests exclusive audio focus or mutates call routing/Bluetooth SCO, falling back to passive `VOICE_RECOGNITION` capture and aborting cleanly if Android silences the microphone for the call.
- **Reply delivery mode (`Complete Reply` default vs `Stream replies live`):**
  - By default (`streamRepliesLive = false`), Doomie behaves like a calm normal chat app: while the agent is working (`isStreaming = true`), partial streaming prose stays hidden behind the inline `Thinking…` wave shimmer and tool activity lines. When complete, `Thinking…` dissolves cleanly (`180 ms`) and the finished reply settles in with **Option 5 · Blur-to-Crisp Ink Settle** (`360 ms`, `7 dp → 0 dp` blur on API 31+, `0.985 → 1.0` top-left scale, `4 dp → 0 dp` upward settle, and gently trailing timestamp fade; instant under Reduced Motion).
  - Users who prefer live token-by-token streaming can opt in via **Settings → Appearance → Stream replies live**.

### 5.4. Routines (`Dock 5 + R1`)
- **List (5th tab in Home Dock):** Edge-to-edge flat rows with `0.75 dp` hairlines, zero card borders, zero colourful badges/caps. Left edge carries a **`7 dp` matte status dot** (mint = active, blue = running, amber = warning, danger = error, dim = paused), title + schedule/summary line + next/last run timestamp (`tnum`).
- **Detail (Full-Screen, no modal):** Pushed screen with Back, title, status line, primary `Run now` + tonal `Pause / Resume` pills, flat `surface` blocks for schedule/target, prompt/instructions, and recent run history.

### 5.5. Project Screen & Kanban (`Column Pager + S3`)
- **Top bar:** Back, Hero `ProjectBuddyBadge` (`sharedBuddyElement`), project title + singular/plural chat count (`1 chat · Project` / `3 chats · Project`), direct **New chat (`EditNote`)** action, and **Edit project** action.
- **Switcher:** Flat borderless `Chats | Board` capsule (`surface` track, `surfaceElevated` active pill).
- **Chats view:** Session rows with cleanly truncated mono git branch pill (`widthIn(max = 156.dp)`, `Ellipsis`) and compact Electric Sky Blue unread count badge.
- **Board view (Kanban Option 1 + Selector S3):**
  - **S3 Soft Tonal Stage Selector:** Horizontal borderless pills (`Running · Blocked · Ready · Todo · Done`) — inactive on `surface` (`inkMuted`), active on **`surface3`** (`ink`, SemiBold) for ultra-calm hierarchy without stark white pop.
  - **Column Pager:** Horizontal snap pager (`86%` column width on `surface`, `20 dp` radius); task cards sit in flat `bg` (`14 dp` radius, zero border) showing title, concise status line (amber only when blocked), assigned buddy, and mono branch chip.

### 5.6. Onboarding, Settings, QR & Updater
- **Connect (`ConnectScreen`):** Connected state opens a dedicated **Manage** screen (host, live status in `accent`, copy URL with `"Copied"` feedback, test connection, switch/scan new QR, and confirmed `Disconnect`). First-run setup supports QR scan and manual URL/auth (Tailscale, HTTPS proxy, or LAN) with `ImeAction`, password visibility toggle, token **Paste** chip, and `"Try again"` recovery.
- **Settings (`SettingsConnectScreen`) & Full-Screen Changelog (`ChangelogScreen`):** Grouped flat `surface` blocks (zero borders, `0.75 dp` inner hairlines), full-row switch taps, `>=44 dp` touch targets, `Manage` server link (no redundant bottom Disconnect), notification scope (`All · Default · Custom`), speech-to-text (`Server · Phone` + Parakeet v3 with confirmation before removal), and version footer where tapping **Doomie vX.Y.Z** pushes a **full-screen editorial Changelog** (GitHub release history with `RichMarkdown`, never a modal) while **Check** stays dedicated to checking updates.
- **QR Scanner (`QrScannerScreen`):** Full-bleed camera with `dp`-scaled viewfinder, `ALSO_INVERTED` dark-QR decoding, tap-to-focus metering + visual ring, debounced auto-resetting warnings, torch cleanup on dispose, and `"Open Settings"` recovery on permanent permission denial.
- **Updater (`UpdateSheet`):** Dynamic buddy mood synced to download/verify/error state, tonal progress track (`surfaceElevated`) + smooth Electric Sky Blue fill + `RollingCounterText` (crisp in both Dark & Light), mono SHA-256 display, and `"Download again"` fallback.

### 5.7. Home Screen Widgets (`Glance · Flat Tinta`)
All five Android home screen widgets share a single flat `SurfaceCard` (`#141416` dark / `#FFFFFF` light, `24 dp` rounded corners or full capsule for Quick Talk, zero borders, zero nested cards) and render authentic plush `MidnightMintBuddy` bitmaps respecting the user's global visor colour (default Cream `#F4EFE6`):
1. **Doomie Spotlight (`4×2`, `DoomieTalkWidget`):** Plush Buddy + default agent name, smart timestamp, amber `Needs OK` or Electric Sky Blue unread badge, clean 2-line preview (stripping synthetic callbacks), and `New chat` + `Open chat` pills.
2. **Doomie Quick Talk (`4×1`, `DoomieQuickTalkWidget`):** Minimalist full-pill bar with plush Buddy, `Ask <Agent>…` prompt tap target, and one-tap primary mic circle for instant dictation.
3. **Doomie Agent Dock (`4×1`, `DoomieAgentDockWidget`):** Horizontal 1-tap dock of up to 4 pinned/active agents & groups with plush Buddies and corner unread/approval status dots.
4. **Doomie Inbox & Approvals (`4×2`, `DoomieInboxWidget`):** Quiet command center listing up to 3 priority threads (pending approvals first, then unread, then most recent) separated by `0.75 dp` hairlines.
5. **Doomie Routines (`4×2`, `DoomieRoutinesWidget`):** Flat `R1` editorial list of up to 3 scheduled routines with `7 dp` matte status dots (`Running`, `Error`, `Active`, `Paused`) and next-run/live labels.

---

## 6. Motion & Haptics Contract

| Interaction | Animation | Haptic (`MintHaptics`) |
|---|---|---|
| Tactile press (buttons/rows) | `scale 1 → 0.96–0.92` (`StiffnessHigh`, subtle alpha fallback when Reduced Motion is on) | `tap()` (`KEYBOARD_TAP`) |
| Switch toggle | Smooth thumb + colour tween (`160 ms`) | `toggle(checked)` (`TOGGLE_ON` / `TOGGLE_OFF` on API 34+, fallback `CLOCK_TICK`) |
| Segmented control / Dock / S3 stage | Physics-driven sliding spring thumb (`dampingRatio = 0.80f`, `StiffnessMediumLow`, or 1:1 pager-synced in `Chats \| Board`) + `AnimatedContent` description crossfade | `segmentTick()` (`SEGMENT_TICK` on API 34+, fallback `CLOCK_TICK`) |
| Long-press Spotlight + Popover | Borderless `18 dp` elevated surface, spring `0.91 → 1.0` enter & `120 ms` fade/scale exit (never abrupt unmount) | `longPress()` (`LONG_PRESS`) |
| Pull-to-Refresh / Swipe-to-Quote threshold | Rubber-band drag + spring snap back | `thresholdPop()` (`GESTURE_THRESHOLD_ACTIVATE`) |
| Select overlay & Fullscreen image viewer | `fadeIn + scaleIn(0.96)` / `fadeOut + scaleOut(0.97)`; animated double-tap zoom & swipe-down spring-back | `tap()` / `confirm()` on Copy |
| Predictive Back cancel | Spring recovery back to `translationX = 0f, scale = 1f` | none |
| Chevrons & expandable sections | Smooth `rotationZ` (`0° → 90°/180°`) + top-anchored `AnimatedVisibility` (`expandFrom = Alignment.Top`, `shrinkTowards = Alignment.Top`) so closing text never drops downward | `tick()` (`CLOCK_TICK`) |
| Unified Composer (`P1b`, `K1`, `A3`) | Single expanding flat `surface` capsule: borderless `@mention` (`P1b`), monochrome `/kanban` (`K1`) → full-screen searchable/filterable `KanbanPickerScreen`, Option 1 numbered `48 dp` shelf, `A3` `15 dp` inline micro-thumbnails with long-press lift (`1.16×`) & live blue drop caret drag repositioning | `longPress()` lift · `tick()` caret move · `confirm()` drop |
| Buddy `HAPPY` celebration | Animated joyful bounce, upbeat sway, ear bounce & breathing for **3.5 s** on real visible replies, then auto-decays to `IDLE` (never persisted to Room or triggered by silent/relay acks) | none |
| Chat turn complete / Copy / QR scan | Smooth final bottom scroll (`withFrameNanos`) | `tick()` on reply done · `confirm()` on Copy/QR |
| Destructive / invalid QR / error | Brief shake or error state | `reject()` (`REJECT`) |

---

## 7. Quick Pre-Merge Checklist (For Any Contributor or Agent)

Before shipping any new UI screen or component in Doomie, verify:
- [ ] **Zero borders & zero grey row dividers** on lists, menus, cards, blocks, dock, stage selectors, and spotlighted rows?
- [ ] **Settings Connection (`C1`)** uses a single flat clickable row (`[●] Connection   Connected ›`) without raw URL or version clutter, and **Home previews (Option 3)** skip inter-agent relays/silences in favor of the latest real direct message or the agent's short role description?
- [ ] Works cleanly in **both Dark Tinta (`#09090B`) and Light Tinta (`#FFFFFF`)** using `Tinta.colors` (no hardcoded `#60A5FA`, `#EF4444`, or black-on-black progress bars)?
- [ ] **Full-screen editorial view** used for complex flows (no tall `ModalBottomSheet`)?
- [ ] Every input surface has `.imePadding()` + `.verticalScroll(...)` + proper `ImeAction`?
- [ ] Every interactive control meets the **`44 dp` minimum touch target**?
- [ ] No Material3 `DropdownMenu` used for contextual or bottom-anchored popovers (use `Popup` + `PopupPositionProvider`)?
- [ ] Every state/overlay transition animates cleanly (cached state inside `AnimatedVisibility` so exit never flashes empty)?
- [ ] Buddy respects `LocalGlobalBuddyVisorColor` (default **Cream `#F4EFE6`**), and no unused infinite animations run in `IDLE`?
- [ ] All user-visible copy is plain **English**, **sentence case**, zero emoji, and `tnum` on dynamic numbers?
