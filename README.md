# Starlight Core

Mod de **solo servidor** para Minecraft Java 26.3. Los clientes vanilla entran sin instalar nada: el mod no añade bloques, objetos ni registros sincronizados, y `fabric.mod.json` declara `"environment": "server"`.

Cada jugador tiene un nivel de prank (inspirado en EliteCraft 4) y puede acumular medallas. El icono del nivel y las medallas se ven en el chat, en la lista de jugadores y en el nametag, sin borrar el prefijo ni el sufijo del equipo vanilla. Quien está en **Sin pranks** no hace ni recibe daño de otros jugadores.

Autor: **ISNOM / Jefté**.

## Requisitos

| Pieza | Versión |
| --- | --- |
| Minecraft Java | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.0+26.3 |
| Loom | 1.19-SNAPSHOT |

Versiones tomadas de [fabricmc.net/develop](https://fabricmc.net/develop) para 26.3. Yarn no publica mappings de 26.3: el juego ya viene sin ofuscar y el proyecto usa los nombres de Mojang. No hay línea `mappings` en Gradle.

## Instalación

1. Monta un servidor dedicado de Fabric 26.3 con Loader 0.20.1.
2. Coloca en `mods/` el jar de Fabric API `0.169.0+26.3` y `starlight_core-1.0.0.jar`.
3. No hace falta ningún mod en el cliente.
4. Arranca el servidor. La primera vez se crea `config/starlight_core.json`.
5. Los datos de cada UUID se guardan en el mundo (`data/`, estado persistente) y sobreviven a un reinicio.

El nivel por defecto es **Sin pranks**. Hasta que alguien con permiso lo cambie, ese jugador no participa en el PvP entre jugadores.

## Compilar

```bash
./gradlew build
```

El jar queda en `build/libs/starlight_core-1.0.0.jar`.

Para abrir un servidor de desarrollo:

```bash
./gradlew runServer
```

Acepta la EULA en `run/eula.txt` la primera vez. `STARLIGHT_TEST=1 ./gradlew runServer` arranca el servidor, ejecuta los comandos de prueba y se apaga.

## Comandos

`/prank` sin argumentos lo puede usar cualquier jugador y muestra su propio nivel. El resto pide nivel de operador 2 (gamemasters) o el permiso de Fabric correspondiente.

| Comando | Permiso | Qué hace |
| --- | --- | --- |
| `/prank` | cualquiera | Muestra tu nivel. |
| `/prank set <jugador> <nivel>` | `starlight_core:command/prank_set` (op 2) | Asigna el único nivel de ese jugador. |
| `/prank get <jugador>` | `starlight_core:command/prank_get` (op 2) | Consulta nivel y medallas. |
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

**Sin pranks** no puede dañar a otros jugadores ni recibir daño de ellos. Eso incluye golpes, proyectiles, tridentes y otras fuentes cuyo causante es un jugador. El daño de criaturas y el daño propio siguen igual. Si un golpe se bloquea, quien pega ve un mensaje en la actionbar.

Los demás niveles usan el PvP de vanilla.

## Medallas

Un jugador puede llevar varias. Se dibujan después del icono de prank, en el orden en que se concedieron. Son datos de `config/starlight_core.json`: icono, color, nombre, descripción y, si hace falta, `"bold": true` para pintar el icono en negrita.

| Id | Icono | Color | Negrita | Duración |
| --- | --- | --- | --- | --- |
| `serendipia` | ✪ | `#FFAA00` | no | la que indiques al darla |
| `configurador` | `{ }` | `#55FFFF` | sí | permanente |

Para añadir otra medalla basta con una entrada nueva en `medals` y reiniciar (o volver a generar la clave si faltaba: al arrancar se rellenan las medallas por defecto que no estén).

## Dónde se ven

```mermaid
flowchart LR
  subgraph jugador [Jugador]
    nivel[Un nivel de prank]
    medallas[Cero o más medallas]
  end
  nivel --> insignias[Icono ☠ + medallas]
  medallas --> insignias
  insignias --> tab[Lista TAB]
  insignias --> tag[Nametag]
  insignias --> chat[Chat]
  cabeza[Cabeza object] --> chat
  equipo[Prefijo y sufijo del equipo vanilla] --> tab
  equipo --> tag
  equipo --> chat
```

- **Chat.** Delante del nombre va la cabeza del jugador (componente de texto `object` / `player`, el de 1.21.9+) y luego las insignias. Se añade al nombre decorativo del tipo de chat, no al cuerpo firmado del mensaje, así que el chat seguro sigue siendo válido. El formato vanilla `<%s> %s` deja la cabeza y las insignias dentro de los ángulos, justo antes del nombre.
- **TAB y nametag.** Las insignias van en un equipo de presentación por grupo (mismo equipo vanilla y mismas insignias). El prefijo de ese equipo es `insignias + prefijo vanilla` y el sufijo se copia tal cual. El equipo original no se reescribe. El color, la visibilidad y el fuego amigo se copian. Si dos jugadores comparten equipo vanilla pero distintas insignias, el fuego amigo del equipo original se sigue respetando. La colisión entre esos subgrupos puede no coincidir con la del equipo original, porque en vanilla la colisión es por equipo.
- Al pasar el cursor por un icono se ve el nombre en su color y, debajo, la descripción.

## Marca en F3

Por defecto el cliente muestra `Starlight Core (ISNOM) 26.3`. Se cambia con la clave `brand` de la config.

## Configuración

`config/starlight_core.json`:

- `brand`: texto de la marca del servidor.
- `pvpBlockedMessage`: texto de la actionbar cuando se bloquea un golpe.
- `levels`: nombre, icono, color `#RRGGBB` y descripción de cada nivel. Los cinco ids son fijos porque el PvP pacífico depende de `sin_pranks`.
- `medals`: medallas. Campos: `name`, `icon`, `color`, `bold`, `description`.

## English

Server-side Fabric mod for Minecraft Java 26.3. Vanilla clients join without a client mod (`"environment": "server"`). The mod adds no synced blocks or items.

Each player has one prank level, default **Sin pranks**, and any number of medals. Badges show before the name in chat, in the tab list, and on the nametag, and they keep an existing vanilla team prefix and suffix. **Sin pranks** players neither deal nor take player-caused damage (melee, projectiles, tridents, and other damage whose source entity is a player). A blocked hit tells the attacker on the action bar.

### Build and install

Use Java 25, Fabric Loader 0.20.1, Fabric API `0.169.0+26.3`, Loom `1.19-SNAPSHOT`. Those are the 26.3 versions from fabricmc.net/develop. Yarn has no 26.3 build; the game ships unobfuscated, so the project uses Mojang names and no mappings line.

```bash
./gradlew build
```

Put `build/libs/starlight_core-1.0.0.jar` and Fabric API in the server `mods/` folder. Nothing goes on the client. Player data is stored by UUID in the world save.

### Commands

Anyone can run `/prank` to see their own level. The other commands need operator level 2 (gamemasters) or the Fabric permission node in the table above.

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

`configurador` is aqua `#55FFFF`, icon `{ }` (braces with a space), bold, permanent. `serendipia` is the gold ✪ medal and can expire. Add later medals in `config/starlight_core.json` with `icon`, `color`, `name`, `description`, and optional `bold`.

### Display

Chat prepends the 1.21.9+ player-head `object` text component plus the badges by decorating the chat-type sender name. The signed message body is left alone, so secure chat stays valid. Tab and nametag use a display scoreboard team whose prefix is the badges plus the vanilla prefix and whose suffix is the vanilla suffix. The original team object is not overwritten.

The F3 server brand defaults to `Starlight Core (ISNOM) 26.3` (`brand` in the config).
