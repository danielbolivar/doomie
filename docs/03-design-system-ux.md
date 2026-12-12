# Sistema de diseño y experiencia de usuario: `hermes-android`

> **Documento de diseño público (03) · v0.2 «Arcilla y papel»**
> Identidad visual, personaje (Hermito), flujos, microcopy, movimiento y háptica de la app nativa de Android para hablar con tus bots de **Hermes Agent 1.0.x**.
> Esta versión es la segunda pasada de dirección de arte sobre el primer borrador, hecha con [`taste-skill`](https://github.com/Leonxlnx/taste-skill) (la sección 2 explica qué cambió y por qué).
> Prototipo navegable: [`docs/prototype/index.html`](prototype/index.html).

---

## 0. En treinta segundos

- **Un compañero de bolsillo, no un panel de control.** Abres la app, ves a tus bots como personajes en tarjetas grandes, tocas uno y hablas.
- **Arcilla y papel.** Fondos de papel cálido, tinta marrón casi negra y **un solo acento terracota**. El color vivo lo ponen los Hermitos, no la interfaz.
- **Botones grandes y tiernos.** Nada interactivo mide menos de `48 dp`; las acciones frecuentes miden `56–64 dp` y el botón de voz `88 dp`.
- **El personaje cuenta el estado.** El Hermito cambia de cara según los eventos reales de Hermes (`reasoning.delta`, `tool.start`, `approval`, `speak-stream`…). Leer texto de estado es opcional.
- **Fiel a Hermes 1.0.x.** Cada pantalla se apoya en RPC y endpoints reales del Gateway `:9120` (ver [01](01-hermes-connectivity.md) y [02](02-tech-stack-architecture.md)). No hay funciones inventadas.

---

## 1. Visión y principios

Hablar con tus agentes de Hermes desde el teléfono no debería parecerse a abrir una terminal en una pantalla de seis pulgadas ni a escribir `/comandos` en un chat lleno de ruido. Nos inspiran la inmediatez de **Openbot**, **MausBot**, **Grok** y **Muse** (presencia con carácter, voz a un toque, cero menús que intimiden), pero `hermes-android` tiene su propia identidad: **inspirado no es copiado**.

1. **Estúpidamente sencillo.** Abrir → tocar a tu bot → hablar o escribir. Sin menús anidados, sin comandos que memorizar, sin JSON a la vista.
2. **Pulgar primero.** Lo frecuente vive en el tercio inferior. Áreas táctiles de `56 dp` como norma, `64 dp` en acciones clave y `88 dp` en el botón de voz. Se usa caminando y con una mano.
3. **Tierno por el personaje, sobrio por el sistema.** La ternura la pone el Hermito (su cara, sus alitas, su forma de reaccionar). La interfaz se queda tranquila: papel, tinta, un acento. Así la ternura no se vuelve ruido.
4. **Detalle técnico a un toque, nunca por defecto.** Razonamiento (`reasoning.delta`), herramientas (`tool.*`) y comandos de aprobación aparecen como una línea discreta que se despliega si la tocas.
5. **Nada inventado.** Cada elemento visual corresponde a un evento o RPC real del Gateway (`/api/ws`, `/api/audio/*`) o del plugin opcional `hermes-mobile-app-connector` v2.0.3.

---

## 2. Cómo nos informó `taste-skill` (dirección de arte y renuncias)

`taste-skill` (tasteskill 2.5) es un skill «anti-slop» pensado para webs de empresa. No todo aplica a una app nativa, pero su núcleo sí: **un solo sistema, un acento, contraste por jerarquía y no por color, copy llano con voz propia, movimiento con propósito y una lista explícita de señales que delatan diseño hecho por inercia**. Lo usamos como auditoría del primer borrador y como regla de contención.

### 2.1. Reglas que adoptamos

| Regla de `taste-skill` | Qué significa en `hermes-android` |
|---|---|
| *La interfaz se queda 90–95 % neutra; el color viene del producto.* | Papel + tinta + terracota. El color vivo vive en los Hermitos (cada bot tiene su tinte de arcilla). Ningún estado pinta la pantalla de colores. |
| *Un acento como máximo, y solo el botón principal va relleno de acento.* | Terracota `#A3472B` (Crema) / `#E58A66` (Noche) solo para la acción principal de cada vista, el foco y el estado de voz. Todo lo demás es tinta o tonal. |
| *Nunca violeta ni lavanda.* | Eliminados el «Ciruela noche» `#16131E`, el «Lavanda tenue» y el `state.thinking` lavanda del borrador. «Pensando» ya no es un color: es una cara del Hermito. |
| *Un sistema: un par de botones, una familia de radios, un estilo de tarjeta, un set de iconos.* | Botón primario (relleno terracota) y secundario (tonal), en tres alturas: `48 / 56 / 64 dp`. Radios `12 / 18 / 24 / 32`. Una tarjeta: superficie + filete de `1 dp`, sin sombra en reposo. Un set de iconos de línea dibujado para la app. |
| *Contraste de texto: lo que se lee, 7:1 en tinta; el gris, solo para etiquetas (4.5:1+).* | Texto de lectura en `ink` (13.6:1 Crema, 15.5:1 Noche). `muted` solo para metadatos y etiquetas. Nada por debajo de `13 sp`. |
| *Resaltar por contraste, nunca por color; mayúscula inicial; sin versalitas.* | Sin etiquetas en MAYÚSCULAS, sin píldoras de colores para resaltar, sin barras de color al lado de las tarjetas. |
| *Copy: botones con verbo + objeto, cero muletillas, cero emojis como viñetas, pocas exclamaciones.* | «Escanear código QR», «Actualizar ahora», «Hablar con Hermes». Fuera los «✨», «🎉», «💭» de la interfaz y los signos de exclamación del microcopy. |
| *Movimiento solo en tres sitios y siempre con motivo; nada parpadea al azar.* | Se mueve lo que comunica estado (el Hermito, el nivel del micrófono, el progreso). Sin brillos, sin pulsos decorativos, sin auras de neón. |
| *Sin rebote ni overshoot en la interfaz.* | Controles con muelles críticamente amortiguados (`dampingRatio = 1f`). El rebote se reserva al personaje (ver 2.3). |
| *Dos niveles de caja como máximo.* | Tarjeta → contenido. El comando de una aprobación es un bloque dentro de la tarjeta, no una tarjeta dentro de una tarjeta dentro de un panel. |
| *Todo control con nombre accesible; foco visible al instante.* | Cada botón de solo icono lleva `contentDescription` en español; anillo de foco de `2 dp` en el color de acción, sin animación. |

### 2.2. Qué quitamos del primer borrador

| Señal de inercia (primer borrador) | Cambio |
|---|---|
| Lavanda/violeta para «pensando» y herramientas, fondo oscuro ciruela. | Fuera. Noche es un marrón tostado casi negro `#17130F`; pensar se expresa con la cara del Hermito. |
| Coral `#FF7857` con texto blanco en el botón principal (**2.6:1**, no pasa AA). | Terracota `#A3472B` con blanco (**6.0:1**); en Noche `#E58A66` con tinta oscura (**7.1:1**). |
| Cinco colores de estado (menta, fresa, miel, lavanda, coral) compitiendo en pantalla. | Un acento + verde pino para «conectado/verificado» + ocre solo para «te pide permiso». «Denegar» es el botón secundario, no un rojo de alarma. |
| Emojis como iconos de interfaz (`✨ 💭 🎉 ☀️ 🌙`). | Un set propio de iconos de línea (rejilla 24, trazo 1.9, puntas redondas). |
| Píldoras por todas partes (estado, herramientas, salas, actualización). | Las píldoras se quedan para botones. Pasos de herramientas y razonamiento son líneas discretas con icono; la actualización es una fila de tarjeta. |
| Burbujas del bot en tarjeta + burbujas del usuario en acento. | El bot escribe sobre el papel, sin burbuja (como un buen chat moderno); el usuario va en burbuja de tinta. El acento queda libre para la acción principal. |
| Tipos de letra genéricos (Plus Jakarta / Nunito / Inter). | Bricolage Grotesque (titulares, con eje óptico) + Figtree (texto) + DM Mono (comandos). Todas OFL, se empaquetan en la app. |
| Copy con muletillas: «Nueva versión lista ✨», «¡Ya tienes lo nuevo! 🎉», «Descargando mejora…». | «Versión 1.2.0 lista», «Ya tienes la versión 1.2.0», «Descargando · 64 %». |
| Anillos pulsantes y «aura radial» decorativa en voz. | Un disco mate del color del bot que crece solo con el nivel real del micrófono; el anillo del botón principal también es el nivel, no un pulso de adorno. |

### 2.3. Dónde nos apartamos de `taste-skill` a propósito

`taste-skill` está escrito para webs. En una app táctil hay tres desvíos deliberados:

1. **El personaje sí rebota.** La regla «sin overshoot» se cumple en toda la interfaz. El Hermito es un personaje, no un control: su salto de alegría usa un muelle con `dampingRatio = 0.5f`. Es el único elemento con rebote.
2. **Presión visible bajo el pulgar.** Para una web, `taste-skill` pide pulsar a `scale .985`. Bajo un pulgar eso no se nota, así que usamos `0.97` en botones y `0.93–0.94` en botones redondos, sin rebote al soltar.
3. **Tema oscuro.** `taste-skill` reserva lo oscuro a productos técnicos; un cliente de agentes de IA lo es, y además se usa de noche. Noche no es un negro OLED ni un violeta: es arcilla tostada.

---

## 3. Por qué supera a Hermes Mobile Web y a Telegram

| Experiencia | Hermes Mobile Web | Bot de Telegram | **`hermes-android`** |
|---|---|---|---|
| **Primer emparejamiento** | URL larga, cookies, teclado que tapa campos. | BotFather, token, chat ID, comandos. | **Un QR** o tocar un servidor detectado en Tailscale/LAN (`GET /api/health` + `GET /api/auth/providers`). |
| **Cambiar de bot (perfil)** | Menú lateral o recargas. | Chats mezclados con familia y grupos. | **Tus bots en portada**: una tarjeta grande por perfil (`profiles.list`) con su Hermito y su estado en vivo. |
| **Ergonomía a una mano** | Botones de escritorio de `32–40 px`. | Botones inline diminutos. | **`56–88 dp`** en la zona del pulgar, con háptica distinta por acción. |
| **Herramientas y razonamiento** | Bloques enormes que empujan la respuesta. | Mensajes editados con texto técnico. | **Una línea discreta** («Ejecutó las pruebas · 2,6 s») que se despliega si la tocas. |
| **Aprobaciones (HITL)** | Modales pequeños. | Botones apretados; sin `clarify`/`sudo`/`secret`. | **Tarjeta de un toque**: frase humana, comando plegado, «Sí, esta vez» / «No» de `64 dp`, y solo las opciones de `choices` que mande el servidor. Se pliega sola con `request.cancel`. |
| **Voz** | Permisos frágiles, se corta al bloquear. | Notas de voz asíncronas. | **Voz a pantalla completa**: subtítulos en vivo (`transcribe-stream`, con caída automática a `POST /api/audio/transcribe`), respuesta hablada (`speak-stream`) y **interrupción de un toque**. |
| **Corregir el rumbo** | Difícil mientras hace scroll. | Escribir `/stop`. | «Detener» (`session.interrupt`) y «Guiar» (`session.steer`) a un toque, sin perder el turno. |
| **Avisos y privacidad** | Sin push fiable. | Todo pasa por Telegram. | **Conexión directa a tu servidor** y avisos opcionales **cifrados de extremo a extremo** (AES-256-GCM), silenciados si estás en el ordenador (`desktop_active`). |
| **Cortes de red** | Se pierde el stream. | Se pierde el estado de herramientas. | **Reconexión silenciosa** con `client.hello` + `watermarks` y recuperación de `open_requests`. |

---

## 4. Identidad visual: «Arcilla y papel»

La referencia física es un compañero de bolsillo hecho a mano: papel de algodón, arcilla mate, tinta marrón. Superficies sin brillo, sin cristal, sin degradados, sin sombras en reposo.

### 4.1. Color

Base derivada de la paleta *Flour and terracotta* de la biblioteca de `taste-skill` (`library/palettes.json`), ajustada para pantalla y para un tema oscuro propio.

| Token | Uso | **Crema** | **Noche** | Contraste |
|---|---|---|---|---|
| `bg` | Lienzo | `#F6F1E7` | `#17130F` | |
| `surface` | Tarjetas, hojas, campo de texto | `#FFFCF6` | `#221C17` | |
| `surface2` | Botón secundario (tonal), bloques de código, pistas | `#ECE4D6` | `#2E2720` | |
| `ink` | Texto de lectura, iconos, burbuja del usuario | `#2B241E` | `#F2EADF` | 13.6 / 15.5 : 1 |
| `ink2` | Texto secundario de lectura (rol del bot, cuerpo de pasos) | `#4B4139` | `#D5CABC` | 8.8 / 11.4 : 1 |
| `muted` | Solo etiquetas, horas, metadatos | `#6A5F54` | `#A99C8D` | 5.5 / 6.9 : 1 |
| `line` | Filetes de `1 dp` | tinta al 12 % | tinta al 11 % | |
| `accent` | **Solo** el botón principal, foco, estado de voz | `#A3472B` | `#E58A66` | 5.3 / 7.2 : 1 sobre `bg` |
| `onAccent` | Texto sobre el acento | `#FFFFFF` | `#1C120C` | 6.0 / 7.1 : 1 |
| `ok` | Conectado, verificado, aprobado | `#2E6B4E` | `#88C3A1` | 5.6 / 9.1 : 1 |
| `warn` + `warnSoft` | Solo «te pide permiso» (texto + fondo de la tarjeta) | `#7A5512` / `#F4E7C9` | `#E3B55C` / `#2F2617` | 5.5 / 7.8 : 1 |

**Reglas**

- Una vista tiene **un** botón relleno de acento como mucho. Si hay dos acciones, la otra es tonal.
- `warn` aparece solo cuando un bot espera tu permiso. Por eso, cuando aparece, se ve.
- No hay rojo de error para «No» ni para «Detener»: son decisiones normales, no alarmas. Un error real del servidor (`turn_error`) usa tinta y la cara del Hermito, con el texto del error.

**Tintes de arcilla de los Hermitos** (`ui_meta` del perfil, o derivado del nombre cuando no hay):

| Tinte | Hex | | Tinte | Hex |
|---|---|---|---|---|
| Melocotón | `#EBA98A` | | Cielo | `#A9C6DD` |
| Salvia | `#A9C6A4` | | Mantequilla | `#EDCB82` |
| Rosa arcilla | `#E3A6A1` | | Piedra | `#C9BBA8` |

Los tintes nunca llevan texto encima; siempre van contorneados en tinta `#2B241E`, así se leen igual en Crema y en Noche. En Noche, el Hermito gana además un **borde troquelado de papel crema** (`#E9DFD0`, ~2 dp, mate, sin brillo) por fuera del contorno, como una pegatina sobre papel tostado; sin él, la tinta se fundía con `surface`.

### 4.2. Tipografía

Pareja *bricolage* de `library/type.json` («consumer products and brands with character»): una grotesca con carácter y eje óptico para titulares, y una sans redonda y muy legible para leer respuestas largas.

- **Titulares y nombres de bot**: `Bricolage Grotesque` (OFL), peso 600, tracking `-0.02` a `-0.035 em`, `opsz` alto en tamaños grandes.
- **Texto, botones y chat**: `Figtree` (OFL), 400/500/600.
- **Comandos y rutas**: `DM Mono` (OFL), solo dentro de bloques de comando y salidas.
- En Android se empaquetan en `res/font` (sin depender de Google Fonts en tiempo de ejecución). El prototipo las carga de Google Fonts y, sin red, cae a `ui-rounded`/`system-ui` sin romperse.

| Estilo | Tamaño / interlínea | Peso | Uso |
|---|---|---|---|
| `display` | `36 / 38 sp` | 600 Bricolage | «¿Con quién hablamos?» |
| `title` | `25–30 / 30–32 sp` | 600 Bricolage | Títulos de hoja y de Conectar, subtítulos de voz (`25 sp`, 500) |
| `cardTitle` | `21 / 24 sp` | 600 Bricolage | Nombre del bot en su tarjeta, título de aprobación (`19 sp`) |
| `body` | `17 / 27 sp` | 400 Figtree | Respuestas del bot |
| `bodySmall` | `16 / 24 sp` | 400 Figtree | Burbuja del usuario, rol del bot, cuerpo de pasos |
| `button` | `17–18 sp` | 600 Figtree | Botones |
| `label` | `13–15 sp` | 500 Figtree | Estado, metadatos, pistas bajo los botones de voz |
| `mono` | `13.5–15 sp` | 400/500 DM Mono | Comandos y salidas |

Reglas: mayúscula solo inicial; nunca versalitas ni mayúsculas espaciadas; nada por debajo de `13 sp`; números con su unidad separados por espacio fino irrompible (`2,6 s`, `64 %`, `18 ms`) y coma decimal.

### 4.3. Forma, espacio y tacto

- **Radios (una familia)**: `12` controles pequeños y bloques de código · `18` cuerpos desplegados · `24` tarjetas y filas · `32` hojas inferiores · cápsula completa solo para botones.
- **Escala de espacio**: `4, 8, 12, 16, 20, 24, 32, 48`. Márgenes laterales de `20 dp`; `12 dp` entre tarjetas; `16 dp` entre elementos del chat.
- **Superficies**: tarjeta = `surface` + filete de `1 dp` (`line`). Sin sombra en reposo. Las hojas inferiores tampoco llevan sombra: el velo (`scrim`) basta.
- **Áreas táctiles**:

| Control | Tamaño |
|---|---|
| Iconos de cabecera, volver, nuevo chat | `48 dp` |
| Botón secundario pequeño, «Detener», opciones extra de aprobación | `48 dp` de alto |
| Botón estándar, adjuntar, enviar/micro del chat | `56 dp` |
| Acción principal de cada vista, «Sí, esta vez» / «No», «Hablar con…» | `64 dp` de alto |
| Botón de voz de cada tarjeta de bot | `60 dp` |
| Botones laterales del modo voz | `64 dp` |
| **Botón central del modo voz** | **`88 dp`** |
| Interruptor | `56 × 34 dp` visibles, `48 dp` de área real |

### 4.4. Botones

Un par y nada más:

- **Primario**: relleno `accent`, texto `onAccent`. Uno por vista.
- **Secundario**: relleno tonal `surface2`, texto `ink`.
- Tres alturas (`48 / 56 / 64 dp`), cápsula completa, etiqueta de `16–18 sp` / 600, icono de `22 dp` a la izquierda cuando ayuda a reconocerlo.
- Nunca degradados, sombras, contornos fantasma ni un tercer estilo.
- El botón de enviar se transforma: **micro** (campo vacío) → **flecha** (hay texto) → **«Guiar»** con icono (hay texto mientras el bot responde, `session.steer`). Cambia de ancho con un muelle sin rebote.

### 4.5. Iconos

Un set de línea propio, dibujado para la app: rejilla de `24`, trazo `1.9`, puntas y uniones redondas, sin rellenos (salvo el cuadrado de «Detener»). Toman el color del texto. Lista actual: micro, enviar, más, volver, abajo, derecha, check, cerrar, detener, mano (interrumpir), altavoz, altavoz apagado, chat, onda (voz), nuevo, QR, servidor, wifi, candado, actualizar, terminal, archivo, buscar, bombilla (pensó), cámara, ajustes, llave, usuario, globo, campana, guiar, lápiz. Se exportan como `ImageVector` en `:core:designsystem`.

Logotipos de terceros (GitHub, Tailscale, Nous) solo cuando hagan falta y con su marca real, nunca redibujados.

---

## 5. Hermito: el personaje

### 5.1. Quién es

Un mensajero pequeño y voluntarioso. Cuerpo de canto rodado de arcilla mate, un brotecito arriba, dos alitas de tres plumas a los lados (el guiño a Hermes y sus sandalias aladas), ojos ovalados de tinta con un brillo, mejillas sonrojadas. Se toma su trabajo muy en serio y se le nota en la cara: saca la lengua cuando se concentra, levanta un ala cuando te pide permiso y da un saltito cuando termina.

**Construcción** (igual en Compose `Canvas` y en el prototipo SVG, `viewBox 120`):

- Contorno de tinta `#2B241E` de `2.4–2.6`; relleno plano del tinte del bot; sombra mate inferior (tinte + 20 % de tinta) recortada al cuerpo; un único reflejo suave arriba a la izquierda. Sin brillos de plástico ni 3D.
- Las alitas usan el tinte aclarado al 50 %. Giran desde su punto de unión.
- Ojos a media altura del cuerpo (más abajo que arriba): es lo que lo hace tierno.
- Tamaños: `28` (autor de turno en el chat), `44–52` (cabecera, aprobación), `76` (tarjeta de bot), `96–132` (hojas y vacíos), `200–208` (modo voz).

**Prioridad de imagen**: mascota nativa del perfil (`pet.info`, spritesheet) → avatar propio (`has_avatar` → `profiles.get_asset`) → Hermito generado con el tinte de `ui_meta` o derivado del nombre del perfil.

### 5.2. Caras y eventos de Hermes 1.0.x

| Cara | Evento real | Ojos y boca | Cuerpo y alas |
|---|---|---|---|
| **Disponible** (`idle`) | Conectado, sin turno activo | Ovalados con brillo, sonrisa pequeña, parpadeo cada `~5 s` | Respira despacio (`3.6 s`) |
| **Escuchando** (`listening`) | `WS /api/audio/transcribe-stream` abierto o grabando | Ojos grandes y atentos | Alitas hacia delante; el cuerpo crece con el **nivel real del micro** |
| **Pensando** (`thinking`) | `message.start`, `reasoning.delta`, `thinking.delta` | Mira arriba a un lado, boca de «mmm» | Balanceo suave `±3°`; dos burbujitas de pensamiento quietas |
| **Trabajando** (`using_tool`) | `tool.generating`, `tool.start`, `tool.progress`, `subagent.*` | Párpados de concentración y **la lengua fuera** | Saltito rítmico, alitas batiendo; un engranaje gira a su lado |
| **Te pide permiso** (`waiting_approval`) | Petición `approval`, `clarify`, `sudo`, `secret` | Cejas arriba, ojos grandes, boquita en «o» | **Levanta un ala** como quien levanta la mano, y la mueve despacio |
| **Hablando** (`speaking`) | `WS /api/audio/speak-stream` reproduciendo PCM | Boca abierta que sigue el **volumen del audio** | Respira más rápido, alitas relajadas |
| **Terminado** (`happy`) | `message.complete` sin error, aprobación resuelta | Ojos en arco `^ ^`, sonrisa grande, mejillas más rojas | Un salto con muelle (`dampingRatio 0.5f`), vuelve a Disponible en `~1.5 s` |
| **Sin conexión** (`sleep`) | WebSocket cerrado, reconectando | Ojos cerrados, boca pequeña, una «z» | Respira muy lento, alitas caídas |

Cada cara expone `contentDescription` («Chispa te pide permiso para ejecutar un comando») y se anuncia con `LiveRegion.Polite` solo cuando cambia a «Te pide permiso».

---

## 6. Arquitectura de información y flujos

Cuatro pantallas y hojas inferiores. Sin barra de pestañas ni menú hamburguesa.

```mermaid
flowchart TD
    Launch["Abrir hermes-android"] --> HasHost{"¿Servidor guardado y accesible?"}
    HasHost -- "No" --> Connect["Conectar: QR, Tailscale/LAN o dirección"]
    Connect -- "GET /api/health + auth + client.capabilities" --> Home
    HasHost -- "Sí, reconexión silenciosa" --> Home["Tus bots: tarjetas de profiles.list"]
    Home -- "Tocar tarjeta" --> Chat["Chat: pasos plegables + tarjeta de aprobación"]
    Home -- "Tocar micro de la tarjeta o Hablar con…" --> Voice["Voz a pantalla completa"]
    Home -- "Tocar el chip del servidor" --> Connect
    Home -- "Fila Versión X lista" --> Update["Hoja de actualización (GitHub Releases)"]
    Chat -- "Botón de voz" --> Voice
    Voice -- "Ver chat" --> Chat
    Chat -- "approval / clarify (server request)" --> Hitl["Tarjeta de aprobación en el hilo"]
    Voice -- "approval durante la voz" --> HitlSheet["Hoja de aprobación sobre la voz"]
```

### 6.1. Tus bots (portada)

- **Arriba**: chip del servidor (punto verde, «Servidor de casa», `18 ms`) que abre Conectar, y botón de Ajustes (tema, servidor, avisos, versión).
- **Saludo**: «Buenas tardes» en gris y, debajo, en grande, **«¿Con quién hablamos?»**.
- **Fila de actualización** (solo si hay release nuevo): icono en su baldosa, «Versión 1.2.0 lista», «Mira qué trae y actualiza en un toque». Nunca interrumpe un chat ni un turno de voz.
- **Tarjetas de bot** (`profiles.list`), una por fila, `≥ 108 dp`:
  - Hermito de `76 dp` con su cara en vivo.
  - Nombre (`display_name`), rol en una línea (`description`) y una línea de estado: la última conversación (`last_session`), un **«Te pide permiso»** en ocre si hay `open_requests`, o un spinner pequeño con lo que está haciendo («Buscando en la web») si tiene un turno en curso.
  - Botón redondo de **voz de `60 dp`**: entra directo al modo voz con ese bot.
  - Tocar el resto de la tarjeta abre el chat.
- **Abajo, en la zona del pulgar**: un único botón primario de `64 dp`, **«Hablar con Hermes»** (cambia al último bot que usaste; el primer día, el perfil por defecto). No hay barra de pestañas: Conectar ya está en el chip del servidor y en Ajustes.
- **Fase 2**: si existen salas (`groups.list`), una fila de tarjetas «Salas» aparece encima de los bots. Si no, no ocupa sitio.

### 6.2. Chat

- **Cabecera (`68 dp`)**: volver (`48`), Hermito en vivo (`46`), nombre y estado en palabras («Disponible», «Pensando», «Usando la terminal», «Te pide permiso»), conversación nueva (`session.create`) y voz.
- **Hilo**:
  - Usuario: burbuja de tinta (`ink` sobre papel), esquina inferior derecha recogida.
  - Bot: texto directamente sobre el papel, Markdown limpio, `17 sp`. El primer elemento de cada turno es un mini Hermito con el nombre del bot. Streaming de `message.delta` (~30 fps) sin saltos de scroll.
  - **Pasos plegables** (línea con icono en círculo tonal, `44 dp`):
    - Razonamiento: «Pensando» con spinner → «Pensó · 2 s». Al tocar, el texto de `reasoning.delta`.
    - Herramientas: «Ejecutando las pruebas · 1 s, 2 s…» → «Ejecutó las pruebas · 2,6 s». Al tocar, el resumen de `tool.complete` (`summary`, `inline_diff`, `image_path`). Si llega `tool.output_risk`, la línea añade «Revisa la salida» en ocre.
    - Subagentes (`subagent.*`): una sola línea «2 ayudantes trabajando», nunca un turno por ayudante.
- **Tarjeta de aprobación** (`approval`): fondo `warnSoft` y filete ocre, radio `24`.
  - Hermito levantando el ala + **«Chispa quiere ejecutar las pruebas»** + por qué, en una línea.
  - Comando plegado en mono (`npm test`) con «Ver detalle» → carpeta (`path`), herramienta (`tool_name`), riesgo según Hermes (`risk`).
  - **«Sí, esta vez»** (primario, `64 dp`, ancho 1.35) y **«No»** (secundario, `64 dp`).
  - Debajo, solo las opciones que traiga `choices`: «En esta sesión» (`session`), «Siempre» (`always`), en secundario de `48 dp`.
  - **Salvaguarda de riesgo**: si Hermes marca `risk` alto (borrar, sobrescribir, red, `sudo`), la tarjeta añade una línea ocre con candado («Riesgo alto: borra archivos. Solo se puede aprobar esta vez.») y **la app oculta «Siempre» y «En esta sesión» aunque vengan en `choices`**: un pulgar con prisa nunca deja aprobado un `rm` para siempre.
  - Al decidir, la tarjeta se convierte en una línea: «Aprobado una vez · `npm test`». Si se resolvió en otro dispositivo o expiró (`request.cancel`): «Resuelto en otro dispositivo».
  - **`clarify`**: misma tarjeta con una opción por botón de `56 dp` (y `clarify.lock` en lote) + «Escribir otra respuesta».
  - **`sudo` / `secret`**: hoja inferior con candado, campo enmascarado (sin autocompletar, sin portapapeles) y «Enviar» de `64 dp`.
- **Mientras responde**: aparece **«Detener»** (`session.interrupt`) encima del campo. Si escribes, el botón de enviar se convierte en **«Guiar»** (`session.steer`) y tu mensaje se marca como «Guía» sin cortar la respuesta.
- **Barra inferior**: adjuntar (`56`), campo «Escribe a Chispa» (`56`, crece hasta 4 líneas) y micro/enviar (`56`). Adjuntar abre una hoja con dos baldosas grandes: **Foto o cámara** (`image.attach_bytes`) y **Archivo o PDF** (`POST /api/chat/file-upload` + `file.attach`). Mantener el micro dicta directo al campo.
- **Vacío**: Hermito grande, el nombre del bot y «Escríbele o toca el micro para hablar en voz alta».

### 6.3. Voz a pantalla completa

- **Al entrar**: `POST /api/audio/stt-lease` y `tts-lease` para que el motor local (Parakeet, `faster-whisper`) esté caliente antes de hablar.
- **Centro**: Hermito de `208 dp` sobre un disco mate del color del bot. El disco y el anillo del botón central crecen con el **nivel real** del micrófono; nada más se mueve.
- **Subtítulos** (`25 sp`, Bricolage 500) con quién habla encima («Tú», «Chispa»):
  - Con `transcribe-stream`: las palabras aparecen en gris (`partial`) y pasan a tinta (`final`).
  - Con STT por lotes (`POST /api/audio/transcribe`): barras de nivel mientras hablas, «Transcribiendo…» breve, y el texto final. La app elige sola, el usuario no ve errores.
  - Respuesta (`speak-stream`): la frase que se está diciendo.
- **Controles**:
  - Izquierda (`64`): **voz activada / solo texto** (si quieres leer en vez de oír).
  - Centro (`88`, primario): **Toca para hablar** → **Toca para enviar** → (pensando) **Toca para detener** → (hablando) **Toca para interrumpir**: corta el audio al instante (`{"stop": true}` en `speak-stream` + `session.interrupt`) y vuelve a escucharte. Bajo cada estado, su etiqueta en palabras.
  - Derecha (`64`): **Ver chat**, con todo el historial sincronizado.
- **Aprobación durante la voz**: hoja inferior con la misma tarjeta y los mismos dos botones de `64 dp`; la llamada sigue abierta.

### 6.4. Conectar (primera vez o cambiar de servidor)

- Hermito **dormido** + **«Conecta tu servidor Hermes»** + «Escanea el código QR de tu servidor. Solo hace falta la primera vez.»
- **«Escanear código QR»** (primario, `64 dp`): visor con esquinas redondeadas y una línea de barrido; al encontrarlo, esquinas en verde, check y vibración corta. El QR trae la URL del gateway y el método de entrada.
- **En tu red**: servidores detectados por mDNS/NSD o recientes de tu tailnet, con nombre, dirección en mono (`your-hermes-host:9120 · Tailscale`) y un toque para conectar.
- **«Escribir la dirección»** (secundario): hoja con campo etiquetado y `https://your-hermes-host:9120` de ejemplo.
- **Elegir cómo entrar**: la app consulta `GET /api/auth/providers` y muestra **solo** lo que el servidor tiene activado: token de sesión, usuario y contraseña (`basic`), Nous Portal u OIDC (OAuth 2.0 PKCE, RFC 8252, con Custom Tabs).
- **Conectando** (hoja): tres pasos que se marcan uno a uno (el servidor responde → sesión iniciada → 4 bots encontrados), el Hermito se despierta y salta, y **«Ver mis bots»**.
- **Avisos privados** (si existe `GET /api/plugins/hermes-mobile-app-connector/setup`): un interruptor, «Te avisa con la app cerrada. Cifrado de extremo a extremo». Ejecuta `POST .../pair` y guarda `preview_key` en el Keystore.

### 6.5. Actualizar dentro de la app (GitHub Releases)

`hermes-android` se distribuye solo por GitHub Releases. Actualizar tiene que ser tan tranquilo como hablar con un bot.

1. **Aviso sin interrumpir**: la comprobación va en segundo plano (`If-None-Match`/ETag). Si hay versión nueva, aparece la fila «Versión 1.2.0 lista» en la portada. Nada de diálogos.
2. **Hoja de novedades**: Hermito contento, «Versión 1.2.0 lista», «14 MB · desde GitHub Releases», y **tres frases humanas** sacadas del changelog (nada de hashes ni jerga de commits). «Actualizar ahora» (primario) y «Ahora no» (oculta la fila hasta el siguiente release o el día siguiente).
3. **Permiso, una sola vez**: si Android aún no permite instalar desde la app (`REQUEST_INSTALL_PACKAGES`), una fila ocre explica en una frase por qué hace falta, y el botón pasa a **«Abrir el permiso»**.
4. **Descarga en el propio botón**: el relleno avanza dentro de la cápsula («Descargando · 64 %»), luego «Comprobando el paquete» (SHA-256 contra `SHA256SUMS.txt` del release, con la línea técnica en pequeño debajo), «Paquete verificado» con check, «Instalando» (`PackageInstaller`).
5. **Al volver**: aviso breve «Ya tienes la versión 1.2.0». Si la verificación falla, no se instala nada: «El paquete no coincide con el publicado. No se ha instalado nada.» y un botón «Reintentar».

---

## 7. Voz y tono

**Registro**: tuteo cercano, frases cortas, como hablaría una persona amable que sabe lo que hace. La gracia la pone el Hermito, no las palabras.

- **Botones = verbo + objeto**: «Escanear código QR», «Actualizar ahora», «Hablar con Hermes», «Ver mis bots», «Abrir el permiso». Nunca «Más información», «Explorar» ni «Haz clic».
- **Decisiones cortas y claras**: «Sí, esta vez» / «No». Las variantes dicen el alcance: «En esta sesión», «Siempre».
- **El estado en palabras de persona**: «Pensando», «Usando la terminal», «Te pide permiso», «Escuchándote». No «Procesando solicitud…».
- **Sin emojis en la interfaz, sin signos de exclamación**, sin «¡Genial!», sin «mágico», «potente», «sin esfuerzo» ni «revolucionario». Si una palabra no dice un hecho, sobra.
- **Números con su unidad**: `2,6 s`, `14 MB`, `64 %`.
- **Errores que dicen qué pasó y qué hacer**: «No encuentro el servidor. Comprueba que Hermes está en marcha y que estás en la misma red o en Tailscale.»

| Momento | Texto |
|---|---|
| Portada | «¿Con quién hablamos?» |
| Bot con petición abierta | «Te pide permiso» |
| Tarjeta de aprobación | «Chispa quiere ejecutar las pruebas» · «Para comprobar si el cambio rompe algo.» |
| Aprobación resuelta | «Aprobado una vez · `npm test`» / «No lo permitiste · `npm test`» / «Resuelto en otro dispositivo» |
| Paso de razonamiento | «Pensando» → «Pensó · 2 s» |
| Paso de herramienta | «Ejecutando las pruebas» → «Ejecutó las pruebas · 2,6 s» |
| Guía enviada | «Tu guía llegó sin cortar la respuesta» |
| Voz, reposo | «Toca el botón y habla con Chispa.» |
| Voz, interrumpida | «Te escucho…» |
| Conectar | «Conecta tu servidor Hermes» |
| Actualización | «Versión 1.2.0 lista» → «Ya tienes la versión 1.2.0» |
| Vacío del chat | «Escríbele o toca el micro para hablar en voz alta.» |

---

## 8. Movimiento y háptica

Se mueve lo que cuenta algo: el personaje, el nivel de la voz, el progreso y la llegada de una hoja. Nada brilla ni parpadea por adorno. Con «Quitar animaciones» activado, todo queda en su estado final y los cambios son fundidos de `150 ms`.

| Interacción | Animación (Compose) | Física | Háptica (`HapticFeedbackConstants`) |
|---|---|---|---|
| Pulsar botón o tarjeta | `scale 1 → 0.97` (redondos `0.94`) | `spring(dampingRatio = 1f, stiffness = Spring.StiffnessHigh)`, sin rebote | `KEYBOARD_TAP` |
| Desplegar un paso o un comando | Aparece con fundido + `8 dp` de subida | `tween(240, EaseOutCubic)`; el hueco con `animateContentSize(spring(1f, StiffnessMediumLow))` | `CLOCK_TICK` |
| Llega una aprobación | La tarjeta sube `8 dp` y aparece; el Hermito levanta el ala | `tween(360, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` | `GESTURE_START` |
| «Sí, esta vez» | La tarjeta se convierte en línea; el Hermito salta | Interfaz: `dampingRatio 1f`. **Hermito: `dampingRatio 0.5f, stiffness 380f`** | `CONFIRM` |
| «No» o «Detener» | La tarjeta se convierte en línea, cara neutra | `tween(200)` | `REJECT` |
| Micro ↔ enviar ↔ «Guiar» | Cambio de icono y de ancho | `spring(1f, StiffnessMedium)` | `CLOCK_TICK` |
| Escuchando | Disco, anillo y cuerpo siguen el RMS del micro | Muestreo a 60 Hz, suavizado exponencial (`α ≈ 0.35`) | `LONG_PRESS` al abrir, `GESTURE_END` al enviar |
| Interrumpir (barge-in) | El audio se corta en `< 20 ms`; el Hermito pasa a escuchar | Inmediato | `CONTEXT_CLICK` |
| Hoja inferior | Sube desde abajo con velo | `tween(360, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))`; *Predictive Back* la arrastra | — |
| Cambio Crema ↔ Noche | Fundido de tokens | `tween(280)` | `CLOCK_TICK` |
| Descarga de actualización | Relleno dentro del botón, luego check | Progreso lineal; check `dampingRatio 1f` | `CONFIRM` al verificar |

**Bucles permitidos** (solo mientras el estado dura): respiración del Hermito (`3.6 s`), parpadeo (`~5 s`), engranaje (`2.4 s`), spinner (`1 s`), línea del visor QR. Nada más da vueltas.

---

## 9. Accesibilidad

- **Texto dinámico hasta 200 %** sin recortar: con `fontScale ≥ 1.4`, «Sí, esta vez» y «No» pasan a columna; las tarjetas de bot crecen en alto.
- **Contraste**: todos los pares de la sección 4.1 pasan WCAG AA; el texto de lectura pasa AAA.
- **TalkBack**: cada botón de icono tiene nombre («Hablar con Chispa», «Adjuntar foto o archivo»); el Hermito describe su cara; el estado del bot es región viva educada; las hojas atrapan el foco y se cierran con atrás.
- **Movimiento reducido**: sin bucles; el Hermito cambia de cara sin moverse.
- **Sin depender del color**: «Te pide permiso» lleva texto, y el Hermito cambia de cara, además del ocre.
- **Una mano**: todas las acciones principales caben en el tercio inferior de un teléfono de 6,7″.

---

## 10. Tokens para Compose (`:core:designsystem`)

```kotlin
object HermesColors {
    val Crema = lightColorScheme(
        background = Color(0xFFF6F1E7), surface = Color(0xFFFFFCF6),
        surfaceContainerHigh = Color(0xFFECE4D6),
        onBackground = Color(0xFF2B241E), onSurface = Color(0xFF2B241E),
        onSurfaceVariant = Color(0xFF6A5F54), outlineVariant = Color(0x1F2B241E),
        primary = Color(0xFFA3472B), onPrimary = Color(0xFFFFFFFF),
        tertiary = Color(0xFF2E6B4E), // ok
    )
    val Noche = darkColorScheme(
        background = Color(0xFF17130F), surface = Color(0xFF221C17),
        surfaceContainerHigh = Color(0xFF2E2720),
        onBackground = Color(0xFFF2EADF), onSurface = Color(0xFFF2EADF),
        onSurfaceVariant = Color(0xFFA99C8D), outlineVariant = Color(0x1CF2EADF),
        primary = Color(0xFFE58A66), onPrimary = Color(0xFF1C120C),
        tertiary = Color(0xFF88C3A1),
    )
    // warn / warnSoft viven en un CompositionLocal propio: solo los usa la aprobación.
}

object HermesShapes { val sm = 12.dp; val md = 18.dp; val lg = 24.dp; val xl = 32.dp }
object HermesTouch { val icon = 48.dp; val std = 56.dp; val key = 64.dp; val voice = 88.dp }

val UiSpring = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)      // controles
val HermitoHop = spring<Float>(dampingRatio = 0.5f, stiffness = 380f)                    // solo el personaje
```

Se desactiva el color dinámico (Material You) por defecto: la identidad es la arcilla. Queda como opción en Ajustes para quien la prefiera.

---

## 11. Prototipo interactivo

[`docs/prototype/index.html`](prototype/index.html): un único archivo HTML/CSS/JS, sin dependencias ni compilación. Las fuentes se cargan de Google Fonts y, sin conexión, cae a fuentes redondeadas del sistema sin romper nada.

- **Vista Teléfono**: un teléfono vivo con las cuatro pantallas y sus hojas.
- **Vista Galería**: cuatro teléfonos independientes, cada uno empezando en una pantalla, todos interactivos.
- **Crema / Noche**, desde el panel o desde Ajustes dentro de la app.
- **Transcripción del servidor: en vivo / por lotes**, para ver los dos caminos de STT.
- **Caras del Hermito**: las ocho caras con el evento de Hermes que las dispara.
- Recorridos completos: actualización (permiso → descarga → verificación → instalación), aprobación en el chat (una vez / sesión / siempre / no), «Guiar» y «Detener» mientras responde, adjuntar, voz con interrupción y aprobación dentro de la llamada, escaneo de QR, elección del método de entrada, dirección a mano y avisos privados.

Todos los datos del prototipo son de ejemplo: bots ficticios y direcciones de marcador (`your-hermes-host`, `hermes.local`). No contiene hosts, IPs, tokens ni datos personales reales.
