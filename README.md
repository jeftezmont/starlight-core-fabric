# Starlight Core

[![GitHub stars](https://img.shields.io/github/stars/jeftezmont/starlight-core-fabric?style=social)](https://github.com/jeftezmont/starlight-core-fabric)

Mod de **solo servidor** para Minecraft Java 26.4. Los clientes vanilla entran sin instalar nada: el mod no añade bloques, objetos ni registros sincronizados, y `fabric.mod.json` declara `"environment": "server"`.

> ¿Tu servidor sigue en Minecraft 26.3? Usa [Starlight Core 1.1.0](https://github.com/jeftezmont/starlight-core-fabric/releases/tag/v1.1.0). La 1.2.1 es solo para 26.4.

Cada jugador tiene un nivel de prank (inspirado en EliteCraft 4) y puede acumular medallas. El orden, en el chat, en la lista y en el nametag, es: prefijo del equipo, nombre, un espacio, icono del nivel y medallas. La cabeza solo va en el chat, delante de todo. El prefijo y el sufijo del equipo vanilla se conservan. Quien está en **Sin pranks** no hace ni recibe daño de otros jugadores.

Autor: **Jefté Montenegro / ISNOM**. Código: [github.com/jeftezmont/starlight-core-fabric](https://github.com/jeftezmont/starlight-core-fabric).

Se usa en los servidores de Minecraft de ISNOM, **Starlight** y **Redstorm**, y es libre para quien quiera usarlo (MIT). Donaciones: https://paypal.me/isnom

Si te sirve, dale una ⭐ al repo: nos ayuda mucho.

## Requisitos

| Pieza | Versión |
| --- | --- |
| Minecraft Java | 26.4 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.2+26.4 |
| Loom | 1.20.1 |

Versiones tomadas de [fabricmc.net/develop](https://fabricmc.net/develop) para 26.4. Yarn no publica mappings de 26.4: el juego ya viene sin ofuscar y el proyecto usa los nombres de Mojang. No hay línea `mappings` en Gradle.

## Instalación

1. Monta un servidor dedicado de Fabric 26.4 con Loader 0.20.1.
2. Coloca en `mods/` el jar de Fabric API `0.169.2+26.4` y `starlight_core-1.2.1.jar`.
3. No hace falta ningún mod en el cliente.
4. Arranca el servidor. La primera vez se crea `config/starlight_core.json`.
5. Los datos de cada UUID se guardan en el mundo (`data/`, estado persistente) y sobreviven a un reinicio.

El nivel por defecto es **Sin pranks**. Hasta que alguien con permiso lo cambie, ese jugador no participa en el PvP entre jugadores.

## Compilar

```bash
./gradlew build
```

El jar queda en `build/libs/starlight_core-1.2.1.jar`.

Para abrir un servidor de desarrollo:

```bash
./gradlew runServer
```

Acepta la EULA en `run/eula.txt` la primera vez. `STARLIGHT_TEST=1 ./gradlew runServer` arranca el servidor, ejecuta los comandos de prueba y se apaga.

## Comandos

`/prank` sin argumentos lo puede usar cualquier jugador y muestra su nivel, si tiene `+` y cuándo puede cambiarlo. El resto de comandos de administración pide nivel de operador 2 (gamemasters) o el permiso de Fabric correspondiente.

| Comando | Permiso | Qué hace |
| --- | --- | --- |
| `/prank` | cualquiera | Muestra tu nivel. |
| `/prank nivel <nivel>` | cualquiera | Cambia tu nivel. El primero es libre; luego hay un bloqueo de 7 días. |
| `/prank pvp on\|off` | cualquiera | Activa o quita tu `+`. Sin pranks no puede. Respeta la espera y el combate. |
| `/prank pvp <jugador> on\|off` | `starlight_core:command/prank_pvp_others` (op 2) | Igual, para otro jugador, sin esperas. |
| `/prank set <jugador> <nivel> [reiniciar]` | `starlight_core:command/prank_set` (op 2) | Asigna el nivel. No toca el bloqueo salvo con `reiniciar`. |
| `/prank unlock <jugador>` | `starlight_core:command/prank_unlock` (op 2) | Quita el bloqueo de autocambio. |
| `/prank get <jugador>` | `starlight_core:command/prank_get` (op 2) | Consulta nivel, `+` y medallas. |
| `/prank list` | `starlight_core:command/prank_list` (op 2) | Lista los niveles conocidos. |
| `/medalla dar <jugador> <medalla> [duración]` | `starlight_core:command/medalla` (op 2) | Entrega una medalla. Sin duración, es permanente. |
| `/medalla quitar <jugador> <medalla>` | el mismo | La retira. |
| `/medalla lista` | el mismo | Lista las medallas definidas en la config. |
| `/medalla lista <jugador>` | el mismo | Lista las medallas de ese jugador. |

Niveles: `sin_pranks`, `basicas`, `intermedias`, `elite`, `extremas`. El tabulador los sugiere, igual que los ids de medalla.

Duración opcional: `7d`, `12h`, `30m`, `45s` o una combinación como `1d12h`. Al cumplirse, la medalla desaparece sola.

La medalla `configurador` se entrega así, y no caduca:

```text
/medalla dar <jugador> configurador
```

El jugador tiene que haber entrado al menos una vez (o estar conectado) para que el servidor conozca su UUID.

## Niveles

El icono es siempre ☠. El color y el texto salen al pasar el cursor.

| Id | Nombre | Color |
| --- | --- | --- |
| `sin_pranks` | Sin pranks | `#FFFFFF` |
| `basicas` | Pranks básicas | `#FFFF55` |
| `intermedias` | Pranks intermedias | `#FFAA00` |
| `elite` | Pranks de élite | `#FF5555` |
| `extremas` | Pranks extremas | `#CC33CC` |

El daño entre jugadores (golpes, proyectiles, tridentes y otras fuentes cuyo causante es un jugador) solo pasa si **los dos** tienen el modificador `+`. Si no, se bloquea y quien pega ve un mensaje en la actionbar. El daño de criaturas y el daño propio siguen igual. **Sin pranks** no puede llevar `+`.

`/prank pvp on|off` lo usa cada jugador. Hay una espera de 60 segundos entre cambios (`pvpToggleCooldownSeconds`) y no se puede quitar el `+` hasta 15 segundos después de hacer o recibir daño de un jugador (`pvpCombatTagSeconds`). Un operador puede saltarse esas esperas con `/prank pvp <jugador> on|off`.

Los datos van por UUID, el de la caché de perfiles del servidor, no por un nombre parecido. `/prank set`, `/rango set` y `/medalla` se niegan si ese nombre no ha entrado nunca. En `/prank list`, dos nombres que en la fuente de Minecraft se confunden (`1` y `l`, `0` y `O`) se marcan. `/prank migrar <de> <a>` pasa nivel, medallas y rango al UUID de destino y borra el registro viejo. `/prank borrar <jugador>` elimina un registro huérfano. Al entrar, un registro legado con el mismo nombre (u otro que se parece y que no es una cuenta conocida) se fusiona en el UUID real.

`/prank nivel <nivel>` cambia el nivel propio. El primer cambio es inmediato; después el nivel queda bloqueado 7 días (`levelLockDays`). `/prank` sin argumentos muestra el nivel, si el `+` está activo y cuándo se puede volver a cambiar. `/prank set` de un operador no toca ese bloqueo; `/prank set <jugador> <nivel> reiniciar` lo empieza de nuevo y `/prank unlock <jugador>` lo quita.

## Medallas

Un jugador puede llevar varias. Por defecto se dibujan después del icono de prank, en el orden en que se concedieron, hasta `maxVisibleMedals` (3). El jugador elige cuáles se ven y en qué orden; el resto sigue siendo suyo, pero no sale en el chat, el tab ni el nametag. También puede ocultarlas todas. Son datos de `config/starlight_core.json`: icono, color, nombre, descripción y, si hace falta, `"bold": true` para pintar el icono en negrita.

| Id | Icono | Color | Negrita | Duración |
| --- | --- | --- | --- | --- |
| `serendipia` | ✪ | `#FFAA00` | no | la que indiques al darla |
| `configurador` | `{ }` | `#55FFFF` | sí | permanente |
| `filantropia` | ❤ | `#AA0000` | no | permanente |
| `leyenda` | ★ | `#FFAA00` | sí | permanente |
| `dragon` | 🔶 | `#D4A5F5` | no | permanente |

`filantropia` es un ❤ rojo, sin negrita y permanente. Al pasar el cursor: «Otorgado a quienes hayan donado su tiempo para cumplir un encargo.» `leyenda` es una ★ dorada, en negrita y permanente. Al pasar el cursor: «Jugador legendario de Starlight y Redstorm. Su historia ya forma parte del mapa.» `dragon` es un 🔶 lila (`#D4A5F5`, RGB 212, 165, 245), sin negrita y permanente. Al pasar el cursor: «Participó en la batalla contra el dragón. Estuvo allí cuando cayó.» Ese carácter no está en la lámina de Mojangles de Java 26.4: lo dibuja el Unifont de reserva, a 16 px, y el lila sí lo tiñe. Un ◆ de la fuente principal saldría al tamaño de la ★.

Para añadir otra medalla basta con una entrada nueva en `medals` y reiniciar (o volver a generar la clave si faltaba: al arrancar se rellenan las medallas por defecto que no estén).

Cada jugador decide qué medallas se ven:

```text
/medallas
/medallas mostrar <medalla> [posición]
/medallas ocultar <medalla>
/medallas orden <m1> [m2] [m3]
/medallas ocultar-todas
/medallas mostrar-todas
```

`/medallas` lista las propias, con la posición de las visibles. Una medalla nueva se muestra sola si aún hay hueco (menos de 3 visibles y no está activo «ocultar todas»). Si ya hay 3, el comando responde que hay que ocultar una antes. `mostrar-todas` vuelve a enseñar hasta 3, en el orden en que se concedieron. Ocultarlas no las quita: `/medalla quitar` sí.

El mismo ajuste está en el Medallero de `/perfil`. Arriba se ve cómo quedas (cabeza, rango, nombre y medallas visibles) y «Visibles: N/3». Cada medalla es una fila de tres botones: ✔ para mostrarla (en su color y con su puesto) o ✖ para ocultarla (en gris); ▲ y ▼ cambian el orden. Si ya hay 3 visibles, el clic responde en rojo «Máximo 3 visibles». Abajo: «Ocultar todas», «Mostrar todas» y «Listo». Las visibles van primero, en su orden; las ocultas, por nombre.

## Rangos

Todos van en negrita. Se configuran en `ranks` de `config/starlight_core.json`.

| Id | Etiqueta | Color |
| --- | --- | --- |
| `admin` | `[Admin]` | `#AA0000` |
| `mod` | `[MOD]` | `#00AA00` |
| `miembro` | `[Miembro]` | `#55FF55` |
| `invitado` | `[Invitado+]` | `#FFFF55` |

`invitado` es solo la etiqueta: no quita ni añade permisos. Quien no tiene rango guardado es **Miembro**. Un operador (nivel de permiso ≥ `ranks.opLevel`, por defecto 2) es **Admin** solo mientras nadie le haya asignado otro rango. Esa asignación se guarda y gana al automático.

```text
/rango ver [jugador]
/rango set <jugador> <admin|mod|miembro|invitado>
/rango quitar <jugador>
```

`set` y `quitar` los usa un operador o quien tenga el rango Admin. El rango MOD no da ese permiso. `quitar` devuelve el automático (Miembro, o Admin si sigue siendo operador).

## Dónde se ven

```mermaid
flowchart LR
  cabeza[Cabeza, solo chat] --> orden
  rango["[Rango] en negrita"] --> orden
  nombre[Nombre] --> orden
  insignias["Espacio + ☠+ y medallas visibles"] --> orden
  orden[Orden visible] --> chat[Chat]
  orden --> tab[Lista TAB]
  orden --> tag[Nametag]
```

Ejemplo de chat: `<cabeza [Admin] jeftezmont ☠+ ✪ ❤ { }>`. En la lista y en el nametag es igual, sin la cabeza: `[Admin] jeftezmont ☠+ ✪ ❤ { }`. El nametag es una sola línea. El `+` va pegado a la calavera y usa su color. Si está activo, el texto al pasar el cursor añade «+ PvP activado: puede matarse con otros miembros que tengan +.».

El chat siempre lleva cabeza (si `chatHead` está activo), rango, nombre y medallas visibles. La lista TAB usa ese mismo texto, sin cabeza, como nombre de la lista: no depende de un equipo. El nametag sale de un equipo real del scoreboard, uno por cada combinación de rango y sufijo (`starlight_` más un hash corto). El prefijo del equipo es el rango y un espacio; el sufijo es un espacio, la calavera y las medallas visibles. El color del equipo se queda en el blanco de vanilla, salvo que `ranks.teamColor` diga otra cosa (`red`, `blue`, …). Esos equipos permiten el fuego amigo, para no tapar el PvP del `+`. Cuando se quedan vacíos se borran. Al salir, el jugador sale del equipo `starlight_`.

Si alguien ya está en un equipo que no creó este mod (`/team` u otro mod), no se le mueve. El rango y las medallas siguen en el chat y en el TAB, y la consola avisa una vez. `ranks.useTeams` en `false` no crea equipos: todo queda solo en chat y TAB. `existingTeam` en un rango, si ese equipo ya existe, lo usa en lugar de crear uno `starlight_` (el prefijo y el sufijo pasan a ser los de Starlight y los comparten quienes estén en ese equipo).

```text
/starlight equipos limpiar
/starlight equipos limpiar todos
/starlight equipos limpiar todos confirmar
```

`limpiar` borra los equipos `starlight_` (y los viejos `slc.`) y los rehace para quien está conectado. `limpiar todos` borra **todos** los equipos del servidor; hay que confirmarlo en 30 segundos. Solo un operador puede usarlos.

- **Chat.** La cabeza (componente `object` / `player`, el de 1.21.9+) va la primera. Después el rango, el nombre, un espacio, el icono del nivel y solo las medallas visibles, en el orden elegido. Se cambia el nombre decorativo del tipo de chat, no el cuerpo firmado, así que el chat seguro sigue siendo válido.
- **TAB.** El nombre de la lista es `[Rango] nombre ☠+ medallas`, enviado como nombre de la lista. No hace falta un equipo.
- **Nametag.** Lo pinta el equipo real `starlight_…`: prefijo `[Rango] `, nombre, sufijo ` ☠+ medallas`. Si el jugador ya tiene otro equipo, el nametag de ese equipo se queda como está.
- Al pasar el cursor por un icono se ve el nombre en su color y, debajo, la descripción.

## Marca en F3

Por defecto el cliente muestra **Starlight Core (ISNOM) 26.4** en dorado y negrita. La config guarda `&6&lStarlight Core (ISNOM) 26.4&r`; al enviarla, cada `&` seguido de un código de formato se convierte en `§`, que es lo que pinta la pantalla F3. También se pueden escribir los `§` directamente.

## Cuentas premium, offline, EasyAuth y skins

El servidor puede quedarse en `online-mode=true`. [EasyAuth](https://github.com/NikitaCartes/EasyAuth) deja entrar a quien no tiene cuenta premium y conserva el UUID real de Mojang para quien sí la tiene. Starlight Core no mira la opción `online-mode`. Cada dato se guarda con el UUID que ya trae el `GameProfile` del servidor. Nunca se recalcula un UUID offline a partir del nombre.

`/prank` y `/medalla` buscan el nombre así, sin llamar a Mojang: primero quien está conectado, luego los datos guardados y la caché local de nombres del servidor, sin distinguir mayúsculas.

EasyAuth y [FabricTailor](https://github.com/samolego/FabricTailor) son dependencias opcionales (`suggests`), no obligatorias. Si EasyAuth está instalado, las insignias del tab y del nametag esperan a `easyAuth$isAuthenticated` (el jugador ya hizo `/login`, o entró como premium con auto-login). Si el mod no está, o su API no responde, las insignias se muestran igual. No se duplica el prefijo del equipo: se sustituye el equipo de presentación entero.

La cabeza del chat se arma en el momento del mensaje, con el `GameProfile` vivo:

1. Si ese perfil ya tiene la propiedad `textures` (FabricTailor la escribe al entrar y al usar `/skin set`, y luego refresca al jugador), se usa esa textura tal cual.
2. Si no hay texturas y el UUID es de Mojang (no es el UUID offline de ese nombre), se pide la skin en segundo plano, con tiempo de espera corto, en el orden de `skinFetch.providers`: el session server de Mojang (`sessionserver.mojang.com/session/minecraft/profile/<uuid>?unsigned=false`), luego MineTools (`api.minetools.eu/profile/<uuid>`, propiedades en `raw`) y Ashcon (`api.ashcon.app/mojang/v2/user/<uuid>`, propiedades en `textures.raw`). El resultado se guarda en memoria y en `config/starlight_core_skins.json` durante `ttlHours`. Si todas las APIs fallan, se reutiliza la última skin conocida.
3. Si no hay texturas y el UUID es offline, la cabeza es la skin por defecto. Nunca se busca una skin por nombre, para no mostrar la cuenta premium de otra persona.

La cabeza se puede apagar con `"chatHead": false`. En el chat solo se decora el nombre del tipo de mensaje, no el cuerpo firmado: un jugador premium con sesión firmada sigue validando la firma, y uno sin sesión (mensaje sin firmar) también ve la cabeza y las insignias.

## Configuración

`config/starlight_core.json`:

- `brand`: marca del servidor. Acepta códigos `&` (`&6` dorado, `&l` negrita, `&r` restablecer).
- `chatHead`: si se antepone la cabeza en el chat.
- `skinFetch`: `timeoutMillis`, `ttlHours` y `providers`. En las URLs, `{uuid}` es el UUID sin guiones y `{uuid-dashed}` lo lleva con guiones.
- `pvpBlockedMessage`: texto de la actionbar cuando se bloquea un golpe.
- `pvpToggleCooldownSeconds`: espera entre cambios propios del `+` (60).
- `pvpCombatTagSeconds`: tiempo tras un golpe de jugador en el que no se puede quitar el `+` (15).
- `levelLockDays`: días de bloqueo tras un autocambio de nivel (7).
- `maxVisibleMedals`: cuántas medallas se dibujan a la vez (3).
- `profileNotesMaxLength`: máximo de caracteres de las notas del perfil (256).
- `ranks`: `useTeams`, `teamColor`, `opLevel`, `defaultRank`, `opRank` y `entries` (`label`, `color`, `bold`, `existingTeam`).
- `tab.showHealth`: corazones de vida en la lista TAB (true). Crea el objetivo `starlight_vida` (criterio `health`, dibujo de corazones) y lo pone en el slot `list` al arrancar. Si ese slot ya tiene otro objetivo, no lo pisa y avisa en consola, salvo `tab.forceHealth` en true. Si `showHealth` es false, quita el slot solo cuando el objetivo mostrado es `starlight_vida`.
- `levels`: nombre, icono, color `#RRGGBB` y descripción de cada nivel. Los cinco ids son fijos porque el PvP pacífico depende de `sin_pranks`.
- `medals`: medallas. Campos: `name`, `icon`, `color`, `bold`, `description`.

## Perfil

`/perfil` abre un diálogo de vanilla (los de 1.21.6+, sin mod en el cliente) titulado **Editando tu perfil**, en amarillo. Arriba, solo lectura: Base, Portal y el Nivel de Pranks (☠ o ☠+ con su color y el texto al pasar el cursor). Debajo: Notas (varias líneas, máximo `profileNotesMaxLength`), Cumpleaños (día/mes, por ejemplo `03/11`) y la casilla «Compartir ubicación», marcada por defecto.

Los botones: Marcar base (bloque y dimensión actuales), Eliminar base, Marcar portal, Eliminar portal, Cambiar nivel de pranks, Medallero, Hecho y Cancelar. Hecho y el resto de acciones envían las casillas al servidor con un click personalizado (`starlight_core:perfil`). El texto se limpia: se quitan `§` y los caracteres de control, salvo el salto de línea. Un cumpleaños que no sea `dd/mm` no se guarda y el diálogo avisa. Cancelar cierra sin guardar.

Cambiar nivel abre otro diálogo con los niveles y las mismas reglas que `/prank nivel`, incluido el mensaje de los 7 días. Ahí también está el `+`, con la espera y el combate de `/prank pvp`. El Medallero muestra la vista previa y, en tres columnas, cada medalla con mostrar/ocultar y las flechas de orden.

`/perfil ver` y `/perfil ver <nick>` abren **Perfil de &lt;nick&gt;**, en aguamarina: cumpleaños, notas, base y portal (solo si comparte la ubicación, o si quien mira es operador), el rango (el prefijo del equipo, con su color) y el medallero (el icono de prank y las medallas visibles; un operador ve también las ocultas). El autocompletado incluye a quien está conectado y a quien ya tiene datos. Funciona con el jugador desconectado. Si el diálogo no se puede abrir, o el comando lo usa la consola, el mismo texto sale en el chat. Base, portal, notas, cumpleaños, si se comparte la ubicación y qué medallas se ven quedan en los datos del mundo, por UUID.

## English

Server-side Fabric mod for Minecraft Java 26.4. Source and homepage: https://github.com/jeftezmont/starlight-core-fabric. Author: Jefté Montenegro / ISNOM. Vanilla clients join without a client mod (`"environment": "server"`). The mod adds no synced blocks or items.

> Still on Minecraft 26.3? Use [Starlight Core 1.1.0](https://github.com/jeftezmont/starlight-core-fabric/releases/tag/v1.1.0). Version 1.2.1 targets 26.4 only.

It runs on ISNOM's Minecraft servers, Starlight and Redstorm, and it is free for anyone to use (MIT). Donations: https://paypal.me/isnom

If it's useful, please ⭐ star the repo, it really helps us.

Each player has one prank level, default **Sin pranks**, and any number of medals. Everywhere the order is the rank, the name, one space, the prank icon with an optional `+` stuck to it, then the visible medals (at most `maxVisibleMedals`, default 3). Chat also puts the player head first. Player damage lands only when both players have `+`. **Sin pranks** can never have `+`. A blocked hit tells the attacker on the action bar.

Ranks are bold: `[Admin]` dark red, `[MOD]` dark green, `[Miembro]` green, `[Invitado+]` yellow. `invitado` is only a label. The default is Miembro. An operator at `ranks.opLevel` or above (default 2) is Admin unless a rank was assigned explicitly. `/rango set` and `/rango quitar` require an operator or the Admin rank. MOD does not grant that. `/rango ver` shows the current rank.

Nametags use one real scoreboard team per rank-and-badge combination, named `starlight_` plus a short hash. The team prefix is the rank and a space. The suffix is a space, the skull and the visible medals, on a single line. Team color stays vanilla white unless `ranks.teamColor` is set. These teams allow friendly fire so they do not override the `+` PvP rule, and empty ones are removed. The tab list is set directly and does not need a team. Chat keeps the head, rank, name and badges.

A player who is already on a team this mod did not create is not moved. Rank and badges still show in chat and on the tab list, and the console logs one warning. `ranks.useTeams: false` skips teams entirely. A rank can set `existingTeam` to an existing team name and that team is used instead of creating a `starlight_` team. `/starlight equipos limpiar` deletes Starlight teams and rebuilds them for online players. `/starlight equipos limpiar todos` deletes every scoreboard team and must be confirmed within 30 seconds with `/starlight equipos limpiar todos confirmar`. Both are operator-only.

`/prank nivel <level>` changes your own level. The first change is immediate; after that the level is locked for 7 days (`levelLockDays`). `/prank` with no arguments shows the level, the `+` state, and when it can change again. `/prank set` does not touch that lock; `/prank set <player> <level> reiniciar` starts it over and `/prank unlock <player>` clears it.

`/prank pvp on|off` toggles your own `+`, with a 60 second cooldown (`pvpToggleCooldownSeconds`) and a 15 second combat tag (`pvpCombatTagSeconds`) that blocks turning it off after you deal or take player damage. Operators bypass both with `/prank pvp <player> on|off`.

### Build and install

Use Java 25, Fabric Loader 0.20.1, Fabric API `0.169.2+26.4`, Loom `1.20.1`. Those are the 26.4 versions from fabricmc.net/develop. Yarn has no 26.4 build; the game ships unobfuscated, so the project uses Mojang names and no mappings line.

```bash
./gradlew build
```

Put `build/libs/starlight_core-1.2.1.jar` and Fabric API in the server `mods/` folder. Nothing goes on the client. Player data is stored by UUID in the world save.

### Commands

Anyone can run `/prank`, `/prank nivel`, `/prank pvp on|off`, `/perfil`, `/perfil ver`, `/medallas` and `/rango ver` for themselves. Operator level 2 (or `ranks.opLevel`), or the Fabric permission node, is required for `/prank set`, `/prank unlock`, `/prank get`, `/prank list`, `/prank pvp <player>`, `/medalla` and `/starlight equipos`. `/rango set` and `/rango quitar` also accept a player whose rank is Admin.

Levels: `sin_pranks`, `basicas`, `intermedias`, `elite`, `extremas`. Tab completion covers levels and medal ids.

```text
/prank set <player> <level>
/prank get <player>
/prank list
/medalla dar <player> <medal> [duration]
/medalla quitar <player> <medal>
/medalla lista [player]
```

Duration examples: `7d`, `12h`, `1d12h`. Omit it for a permanent medal. Give the owner badge with:

```text
/medalla dar <player> configurador
```

`configurador` is aqua `#55FFFF`, icon `{ }` (braces with a space), bold, permanent. `serendipia` is the gold ✪ medal and can expire. `filantropia` is a red ❤, not bold, permanent, with the hover text “Otorgado a quienes hayan donado su tiempo para cumplir un encargo.” `leyenda` is a gold `#FFAA00` ★, bold, permanent, with the hover text “Jugador legendario de Starlight y Redstorm. Su historia ya forma parte del mapa.” `dragon` is a lilac `#D4A5F5` (RGB 212, 165, 245) 🔶, not bold, permanent, with the hover text “Participó en la batalla contra el dragón. Estuvo allí cuando cayó.” Java 26.4’s Mojangles sheet does not include 🔶, so the glyph comes from the Unifont fallback at 16 px and the lilac color does tint it. A Mojangles ◆ would sit at the same size as the ★. Add later medals in `config/starlight_core.json` with `icon`, `color`, `name`, `description`, and optional `bold`. Missing default medals are filled in on startup.

Players choose which medals show, up to 3, in their own order. The others stay owned but hidden. `/medallas` lists that. `/medallas mostrar <medal> [position]`, `/medallas ocultar <medal>`, `/medallas orden <m1> [m2] [m3]`, `/medallas ocultar-todas` and `/medallas mostrar-todas` change it. A newly granted medal is shown automatically when fewer than 3 are visible and “hide all” is off. Chat, tab and the nametag use only that visible list.

`/perfil` opens the vanilla dialog **Editando tu perfil** (yellow). Read-only rows: base, portal, and the prank level (colored ☠ or ☠+, with hover). Inputs: notes (multiline, `profileNotesMaxLength`, default 256), birthday (`dd/mm`), and “Compartir ubicación” (on by default). Buttons mark or clear the base and the portal, open the prank-level picker (same rules as `/prank nivel`, including the 7-day lock) with the `+` toggle (same rules as `/prank pvp`), open the medal case, save (Hecho) or cancel. The medal case is three columns: a preview of head, rank, name and visible medals, then one row per medal (`✔` show / `✖` hide, `▲` / `▼` to reorder). Visible medals come first; hidden ones follow by name. A fourth medal answers in red, “Máximo 3 visibles”. Hecho sends the inputs to the server as a custom click (`starlight_core:perfil`). Text is sanitized (section signs and control characters are removed; newlines in notes stay). An invalid birthday is rejected.

`tab.showHealth` (default true) creates the scoreboard objective `starlight_vida` with the `health` criterion and heart render, and displays it in the TAB list on startup. If another objective already owns that slot, it is left alone and a warning is logged, unless `tab.forceHealth` is true. Turning `showHealth` off clears the slot only when it is `starlight_vida`.

`/perfil ver` and `/perfil ver <nick>` open the read-only dialog **Perfil de &lt;nick&gt;** (aqua): birthday, notes, base and portal when the player shares their location or the viewer is an operator, the team prefix in its own color, and the medal row (prank icon plus visible medals; operators also see hidden ones). Names tab-complete, including offline players stored on the server. If a dialog cannot be shown, the same text is sent in chat. Notes, birthday, sharing, base, portal and medal visibility are stored with the rest of the player data.

### Accounts, EasyAuth, and skins

Leave `online-mode=true`. EasyAuth is what admits non-premium players while premium players keep their real Mojang UUID. This mod never reads `online-mode`. Data is keyed by the UUID already on the server `GameProfile`. Names in `/prank` and `/medalla` resolve locally (online player, then saved data, then the server name cache), case-insensitive, with no Mojang lookup and no offline UUID recomputed from the name.

EasyAuth and FabricTailor are `suggests`, not required dependencies. When EasyAuth is installed, tab and nametag badges wait until `easyAuth$isAuthenticated`. If the mod or that method is missing, badges show anyway.

The chat head is built at message time from the live profile. A `textures` property (what FabricTailor writes on join and on `/skin set`) wins. A premium UUID with no textures is fetched off the server thread, with a short timeout, from `skinFetch.providers` in order: Mojang's session server, then MineTools `raw.properties`, then Ashcon `textures.raw`. Results are cached in memory and in `config/starlight_core_skins.json` for `ttlHours`, and the last known skin is kept when every API is down. An offline UUID with no textures gets the default skin. Skins are never resolved by name. `"chatHead": false` turns the head off.

Chat decoration changes only the chat-type sender name, not the signed body, so a premium chat session still validates. Unsigned messages from players without a session get the same formatting.

The F3 brand defaults to gold bold `§6§lStarlight Core (ISNOM) 26.4§r`. The config stores `&6&lStarlight Core (ISNOM) 26.4&r`; `&` format codes are translated to `§` before the brand is sent.
