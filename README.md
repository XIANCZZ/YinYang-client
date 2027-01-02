# YinYang

A client-side Fabric mod for Minecraft 1.21.11.

## The menu
Right Shift opens it. A rail of icons down the left (HUD, PvP, Visuals, Utility, Cosmetics, Settings), cards in named groups.

- Click a card to switch it on or off
- Right click it (or tap the three dots) for its own settings, including a key for it
- Search box for finding any module

## Features
- HUD: FPS and graph, ping, CPS, coordinates, keystrokes, compass, minimap (never shows players), armor, potions with time bars, item and potion counts, inventory, pickup log, sprint status, and lines for clock, biome, speed, light, server TPS, lag warning, block looked at, entity count, world border and more
- Every HUD box: size, background (glass style or none), background colour and opacity, corners, text colour, label on or off; drag and scroll in the HUD editor, right click a box for its settings
- PvP: health bars (bar, hearts or number), combat hitboxes, damage numbers, reach, combo, hit sounds, hit marker, attack meter, totem and effect warnings, TNT timer, target panel, fight recap, build limit warning, kill effects, mace smash damage, pearl tracker, shield status and shield break alert, crystal and anchor optimizers (off until you switch them on; some servers ban them)
- Visuals: loot beams with item names, custom crosshair, hit colour, small hands, low shield, low fire, motion blur (camera or trail style), fullbright, clear weather, sky time, block outline, chunk borders, held item position, no break particles, your own name tag
- Utility: toggle sprint and sneak, zoom, freelook (some servers do not allow this), waypoints, shulker peek, name alert, chat time and stacking, auto GG (off until you switch it on), reconnect, copy coordinates, coords guard
- Speed: calm menus (60 FPS), rest when away (30 FPS), hide far clutter, particle limit. "Max FPS" turns on all four
- More looks: item physics, side shield, no view bob, no pumpkin blur, no totem flash
- Your name and the YinYang logo over your head in third person and freelook (only you see them)
- Cosmetics (only you see them): cloth capes that swing as you move, flapping wings, halos, hats, faces, pets, movement trails, auras and hit effects, with a live preview; your own cape from `config/zen/cape.png`
- Five skies of its own (galaxy, aurora, sunset, candy, yin yang) and an emote wheel with eight emotes only you see
- Custom main menu with scenery backgrounds (or your own pictures from `config/zen/backgrounds`) and a "Jump back in" card
- HUD presets, three setup slots, FPS boost in one tap
- Works with the Cosmetica mod if you add it
- With [EvergreenHUD](https://github.com/Polyfrost/EvergreenHUD) installed, YinYang's matching HUD pieces step aside and the menu moves to Right Ctrl. To use YinYang's HUD, leave EvergreenHUD out

## Controls
| Key | Action |
| --- | --- |
| Right Shift | Open the menu |
| C (hold) | Zoom |
| V | Toggle sprint |
| B | Toggle sneak |
| Left Alt (hold) | Freelook |
| N | Waypoints |
| J | Emotes |
| H | Hide or show the YinYang HUD |
| (unset) | Copy coordinates |

All of these can be changed in the menu, under Settings.

## Install
Put the jar from the latest release in your `mods` folder, together with Fabric Loader and Fabric API for 1.21.11.

## Build
GitHub Actions builds on every push. To build yourself (needs Java 25; the mod runs on Java 21): `./gradlew build`, then look in `build/libs/`.

## Credits
The main menu and mod menu layout, the cape cloth physics, the wingbeat and the ideas for the target panel, fight recap, build limit warning, coords guard and no break particles come from [Velo Client](https://github.com/velo345/velo-client) (MIT), and the line icons from [Lucide](https://lucide.dev) (ISC). Both licences are in `assets/zen/licenses/velo-client.txt`.

The scenery pictures are rendered by `tools/scenes.cpp`.

Health bars, zoom, freelook, motion blur and the hitbox options are YinYang's own code, written with ideas from Health Indicators, Zoomify, Freelook, Natural Motion Blur and Combat Hitboxes. Do not install those alongside YinYang, or you will get everything twice.

Pick the font under Settings, Look: Inter, Matcha Mint, Geist, JetBrains Mono, IBM Plex, Poppins, Sora, Space Grotesk, Archivo, Minecraft. Matcha Mint is by [Khurasan](https://khurasanstudio.com). The others besides Inter and Minecraft come by way of Velo Client under the SIL Open Font License; each licence is in `assets/zen/`.

The menu and HUD use the [Inter](https://github.com/rsms/inter) typeface, licensed under the SIL Open Font License (see `assets/zen/LICENSE-Inter.txt`).

A new client made by me and claude.
