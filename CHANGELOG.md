# Changelog

## 1.4.0

### Added
- Choose what the route leads to separately from what is shown, in the new Show and Route rows of the settings.
- Any block can be a route target. Containers, spawners and unbreakable blocks are done when you arrive, others when mined.
- Changing the targets updates the current route.

### Changed
- By default the route leads to everything that is shown, which now includes custom blocks.
- Later stops of a route are outlined too, and very large veins are split into stops of up to 128 blocks.

### Fixed
- The warning that a tool is about to break could be replaced by a drop or lava warning before it was seen.

## 1.3.0

### Added
- Status display in the top left corner: what is on, ore counts in range, next vein and veins left.
- `J` skips the next vein and plans around it.
- The next route is planned as soon as one is complete.
- Tool warning: tells you which hotbar slot to use when the tool in hand would destroy the ore, and when a tool is about to break.
- Option to start the game with X-ray and entity ESP as you left them (off by default).

### Changed
- Every new feature has a switch in the settings, which are a little more compact to make room.

## 1.2.0

### Added
- Key binds screen in the settings: change or remove each key, reset it, and see conflicts with other keys.

## 1.1.2

### Changed
- Routes prefer ore on your level over climbing or descending.
- The next vein shows how far up or down it is.
- Drop and lava warnings are flat red plates on the ground instead of boxes that hide the view.
- Coal outlines are lighter, so they can be seen in the dark.

### Fixed
- Routes going up could use a block as a step that they had already mined.
- Planning a route while jumping or flying started it in mid-air.
- The highlighted vein covered the view with a dark overlay.

## 1.1.1

- New monochrome logo.
- Released under the MIT license.

## 1.1.0

### Added
- The route follows you: the path behind you disappears, and it is planned again if you walk away.
- The next vein shows its ore, remaining blocks and distance; a message tells when the route is complete.
- Settings screen with ore icons, sliders and tooltips.
- Warning sound for drops and lava.
- Custom block search with an icon grid, and entity ESP.
- Mod icon, in-game test and GitHub Actions build.

### Changed
- Route planning is about 10 times faster at the largest radius.
- Routes avoid stacks of gravel and sand.
- Pressing the route key while a route is being planned cancels it.

### Fixed
- An error while planning a route could crash the game.
- Veins in unloaded chunks were treated as mined.
- Drop warnings appeared while flying.
- Typing right after clicking a block in the picker did not reach the search field.
- Settings were lost if the screen was closed by something other than the player.

## 1.0.0

- Ore outlines, drop and lava warnings, mining routes, Mod Menu support for 1.21.11 to 26.4.1.
