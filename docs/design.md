# XrayRoute design

## Intent
A convenient X-ray mod: quick toggle, no falling off unseen cliffs, and an efficient route to chosen ores.

## Non-goals
Auto-walking, auto-mining, hiding terrain, evading anti-cheat.

## Approaches
- **Outlines through walls with vanilla gizmos (chosen):** no mixins, same API on 1.21.11 to 26.4,
  works beside rendering mods, and terrain stays visible.
- **Hiding non-ore blocks in the chunk mesher:** classic X-ray look, but needs version-specific mixins,
  breaks with Sodium, and makes cliffs harder to see.

## Multi-version
One shared source tree, one build per target (`-Pmc=`). 1.21.11 is obfuscated and uses Mojang
mappings; 26.x is not. Differing calls live in `versions/src/<group>/.../compat/Compat.java`.

## Route
The area is copied into a snapshot a slice per tick, then planned off the game thread. Dijkstra from the
current position picks the vein with the best `blocks / (cost + 4)`, repeated up to the vein limit.
