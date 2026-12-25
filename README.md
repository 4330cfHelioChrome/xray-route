# xray-route

XrayRoute is a client-side Fabric mod that shows ores through walls, warns about drops and lava
before you mine into them, and plans an efficient route to the ores you pick.

**Note:** most multiplayer servers ban X-ray. Use it in single player or where it is allowed.

## Features

- **Toggle** ore outlines with one key. Terrain stays visible; nothing is hidden.
- **Drop and lava warning** while X-ray is on: checks 5 blocks ahead (3 wide), including behind
  blocks you have not mined yet, and under your feet when you look down. Dangerous spots are red.
- **Custom blocks**: outline any blocks you choose (chests, spawners, ...), with the name and distance
  of the nearest one of each kind. Look at a block and press `N`, or pick from the grid in
  Settings > Custom blocks: search by name or id, click an icon to select or deselect it (green check),
  scroll with the mouse wheel. Opened outside a world, cells show letters instead of icons. They are found within the scan radius; the mining route covers ores only.
- **Entity ESP**: `Z` gives players (aqua), hostile mobs (red) and passive mobs (green) a glow outline
  seen through walls. Choose the groups in Settings. Only entities the server sends to your client
  and that are within your entity render distance can be shown.
- **Mining route**: green arrows lead vein by vein, numbered in order. The planner picks the vein with
  the most ore per mining effort, climbs or descends by stairs, never digs next to lava and never
  steps where there is no floor. It only shows the route; it does not move or mine for you.
- **Settings** screen (ores, custom blocks, ESP groups, radius, veins per route, warning, drop depth), also available in Mod Menu.

## Controls

| Key | Action |
| --- | --- |
| `X` | Toggle X-ray |
| `V` | Plan a route / clear the route |
| `B` | Open settings |
| `Z` | Toggle entity ESP |
| `N` | Add / remove the block you look at |

Change keys in Options > Controls > Key Binds > XrayRoute. In creative mode `X` is also the vanilla
"load hotbar" key.

## Supported versions

| Jar suffix | Minecraft | Java |
| --- | --- | --- |
| `mc1.21.11` | 1.21.11 | 21 |
| `mc26.1.2` | 26.1 - 26.1.2 | 25 |
| `mc26.2` | 26.2 | 25 |
| `mc26.3` | 26.3 | 25 |
| `mc26.4.1` | 26.4 - 26.4.1 | 25 |

The in-game test was run on 1.21.11, 26.1.2, 26.2, 26.3 and 26.4.1, not on 26.1, 26.1.1 or 26.4.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for your Minecraft version. Fabric is
   the loader that starts mods.
2. Open the `mods` folder of your game directory (create it if missing):
   - Windows: press `Win+R`, enter `%appdata%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
3. Put these files in it, each matching your Minecraft version:
   - [Fabric API](https://modrinth.com/mod/fabric-api) (required library)
   - the `xray-route` jar
   - [Mod Menu](https://modrinth.com/mod/modmenu) (optional; adds a settings button in the mod list)
4. Start the game with the Fabric profile.

Settings are saved in `config/xray-route.json` inside the game directory.

## Build

Needs JDK 25 (to run Gradle) and JDK 21 (for 1.21.11).

```bash
./gradlew build
```

builds the newest version into `build/26.4.1/libs/`. For another one add `-Pmc=1.21.11`
(any file name in `versions/`). All jars at once, collected in `dist/`:

```bash
./build-all.sh
```

Unit tests for the route planner, hazard detection and block search: `./gradlew test`.

## Layout

| Path | Contents |
| --- | --- |
| `src/main/java/.../core` | Route planner, hazard detection and block search, no Minecraft code |
| `src/main/java/.../` | Keys, scanning, drawing, settings |
| `versions/*.properties` | Dependency versions for each Minecraft target |
| `versions/src/*/` | The few calls that differ between Minecraft versions |

## Limits

- Only chunks your client has loaded are searched.
- Servers with anti-xray send fake or no ore data.
- At most 512 nearest ores and 512 nearest custom blocks are outlined.
- The route ignores falling gravel and sand.
