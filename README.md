<img src="docs/logo.svg" alt="XrayRoute logo" width="128">

# xray-route

XrayRoute is a client-side Fabric mod that shows ores through walls, warns about drops and lava
before you mine into them, and plans an efficient route to the ores you pick.

**Note:** most multiplayer servers ban X-ray. Use it in single player or where it is allowed.

## Features

- **Toggle** ore outlines with one key. Terrain stays visible; nothing is hidden.
- **Drop and lava warning** while X-ray is on: checks 5 blocks ahead (3 wide), including behind
  blocks you have not mined yet, and under your feet when you look down. Dangerous spots get a red plate, with an
  optional sound. Paused while flying.
- **Custom blocks**: outline any blocks you choose (chests, spawners, ...), with the name and distance
  of the nearest one of each kind. Look at a block and press `N`, or pick from the grid in
  Settings > `Blocks`: search by name or id, click an icon to select or deselect it (green check),
  scroll with the mouse wheel. Opened outside a world, cells show letters instead of icons. They are found within the scan radius.
- **Entity ESP**: `Z` gives players (aqua), hostile mobs (red) and passive mobs (green) a glow outline
  seen through walls. Choose the groups in Settings. Only entities the server sends to your client
  and that are within your entity render distance can be shown.
- **Mining route**: green arrows lead vein by vein. The planner picks the vein with the most blocks per
  mining effort, prefers ore on your level, climbs or descends by stairs you can really walk, avoids gravel and sand stacks, never digs next to lava and
  never steps where there is no floor. The way behind you disappears as you walk, mined veins are ticked
  off, and a new route is planned if you walk away. It only shows the route; it does not move or mine for you.
- **Separate route targets**: the settings have a `Show` row (outlined through walls) and a `Route` row (where
  the route leads), each with ore icons and a `Blocks` button for any other block. Gray checks mean the route
  follows the Show row; click something in the Route row to choose separately, or use the `Route to` button to
  go back. Containers, spawners and unbreakable blocks count as done when you arrive, others when mined.
- **Skip and continue**: `J` leaves out the next vein and plans a new route without it, until you clear the
  route. When a route is complete, the next one is planned automatically (`V` stops it).
- **Status display** in the top left corner: what is on, how much ore is in range, the next vein and how
  many are left. Hidden with the rest of the HUD by `F1`, and while `F3` is open.
- **Tool warning** while X-ray is on: looking at ore with a tool that would destroy it tells you which
  hotbar slot to use instead. It also warns when the item in your hand has 10 uses left.
- **Remember on/off** (off by default) starts the game with X-ray and entity ESP as you left them.
- **Settings** screen with ore icons, sliders and tooltips, also available in Mod Menu.

## Controls

| Key | Action |
| --- | --- |
| `X` | Toggle X-ray |
| `V` | Plan a route / cancel or clear it |
| `J` | Skip the next vein of the route |
| `B` | Open settings |
| `Z` | Toggle entity ESP |
| `N` | Add / remove the block you look at |

Change keys in Settings > Key binds: click a key, then press the new key or mouse button (Escape for no
key). A red key is also used by something else; hover over it to see what. The same keys are in Options >
Controls > Key Binds > XrayRoute. In creative mode `X` is also the vanilla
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
   - the `xray-route` jar from [Releases](https://github.com/4330cfHelioChrome/xray-route/releases)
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

Tests:

```bash
./gradlew test
```

runs the unit tests (route planner, route tracking, hazard detection, block search).

```bash
./gradlew runClientGameTest
```

starts a real client that plays through every feature and saves screenshots to
`build/run/clientGameTest/screenshots/`. It needs a display; on a headless Linux machine use
`SDL_VIDEO_FORCE_EGL=1 xvfb-run ./gradlew runClientGameTest`. GitHub Actions builds and unit-tests all
versions on every push.

## Release

Push a commit to `main` that sets a new `mod_version` in `gradle.properties`, with a section for it in
`CHANGELOG.md`. GitHub then builds all jars and publishes them, with that section as release notes. Pushes
that keep a released version publish nothing. Collect changes that are not to be released yet under
`## Unreleased` in the changelog and leave `mod_version` alone.

## Layout

| Path | Contents |
| --- | --- |
| `src/main/java/.../core` | Route planner and tracking, hazard detection, block search; no Minecraft code |
| `src/main/java/.../` | Keys, scanning, drawing, settings |
| `src/test`, `src/gametest` | Unit tests and the in-game test |
| `versions/*.properties` | Dependency versions for each Minecraft target |
| `versions/src/*/` | The few calls that differ between Minecraft versions |

## Limits

- Only chunks your client has loaded are searched.
- Servers with anti-xray send fake or no ore data.
- At most 512 nearest ores and 512 nearest custom blocks are outlined.
- The route is a guide: water flow and mobs are not taken into account.

## License

[MIT](LICENSE)
