# Tetherline

A client-side Fabric mod for Minecraft Java 26.4. You drop tether poles as you go; poles that can see each other join
with a drooping line, and the lines show the way back to an **anchor** (a base, a portal, a mine entrance). The idea is
Astroneer's tethers, used for finding the way home.

It is purely visual: nothing is placed in the world and nothing is sent to the server, so it works on any server and
other players see nothing. The tethers are kept on this computer, one set per world and dimension.

| Where to read | For |
| --- | --- |
| This file | Installing, using, the settings, building and testing |
| `DESIGN.md` | How it works and why: the rules, the drawing, the file format, costs, the planned server side, open questions |

## Requirements and installing

- Minecraft Java **26.4** with Fabric Loader 0.20.1 or newer and Fabric API. Other game versions are refused.
- Optional: **Mod Menu** and **YetAnotherConfigLib** for the settings screen, **LambDynamicLights** for light from the
  poles. Without them the rest works the same, and the settings are changed in the config file.

Put `tetherline-<version>.jar` (from `build/libs` after a build, see below) into the `mods` folder of the game folder
of a Fabric 26.4 profile. On Aidan's Mac that is
`~/Library/Application Support/minecraft/instances/fabric-26.4/mods`. The version number does not change between
builds yet, so a jar is identified by the commit it was built from.

## Using it

| Default | What it does |
| --- | --- |
| `J` | Place a tether where you stand; while looking at a pole, remove it |
| `K` | Place an anchor; while looking at a pole, switch it between tether and anchor |
| Left click on a pole | Remove it, and leave what is behind it alone; holding the button to mine never removes one |
| Anchor icon in the inventory | Place an anchor where you stand |
| `/tetherline clear <radius>` | Remove all tethers within so many blocks; repeat within 10 seconds to confirm |
| `/tetherline clear all` | Remove all tethers of this dimension; repeat within 10 seconds to confirm |

The keys are in the "Tetherline" category of the Controls screen; the click is whatever the game's own attack key is.

**Poles and links.** A new pole links to the nearest poles within the link distance (16 blocks) that it has a clear
line to, up to 4 of them. A line never passes through a block. A pole cannot be placed within a block of another. If
you are connected to a pole when you place one, the new pole links to it. A pole stands on the ground under you, up to
4 blocks down if you are in the air.

**Anchors and waves.** Every line carries slow bands of dimming that run toward the nearest anchor, measured along
the lines, so following them leads back. Lines that reach no anchor are steady.

**The spool.** While a pole is in reach, a small spool in the bottom right corner shows how much line is left before
you lose the connection to the nearest pole, and a line is drawn from that pole to you.

| Spool | Meaning |
| --- | --- |
| Full to a quarter left, in the line's color | Connected; the thread shrinks as you walk away |
| Red, a quarter or less left | About to break |
| Red, with a bar across the line running off it | A pole is in reach but a wall is in the way |
| Empty and red | Just lost the connection |
| Not shown | No pole in reach |

**Looking at a pole.** You look at a pole when it is the first thing under the crosshair, within 6 blocks: a block or
a mob in front of it gets the click as usual. Grass, flowers, torches and other blocks you can walk through do not
hide it. A line of text under the crosshair then names the keys that do something to it.

**The inventory icon.** While the inventory is open, survival or creative, a small anchor sits where the spool is
otherwise. Clicking it places an anchor where you stand and closes the inventory; its tooltip names the keys.

## Styles

The Style setting changes the whole look. Rules, links and files are the same in all three.

| Style | Pole | Anchor | Line |
| --- | --- | --- | --- |
| Glow (default) | Dark post with a bright band | Mast with a bright tip | Glowing ribbon in the tether color |
| Rope | Wooden stake with turns of rope | Taller, with a cloth in the anchor color | Twisted hemp rope |
| Chain | Iron rod with a collar | Collar and a ring on top in the anchor color | Chain links |

Glow shines the same in the dark. Rope and Chain are lit by the world like blocks, with no minimum brightness
(Aidan's choice): in an unlit cave they are nearly black unless the poles cast light. After a torch is placed they take
a few seconds to follow.

## Settings

The settings screen opens from Mod Menu. A change takes effect on saving, without a restart; the link distance and the
links per pole count for poles placed from then on.

| Tab | Setting | Default | Range |
| --- | --- | --- | --- |
| Tethers | Link distance | 16 blocks | 8 to 48 |
| Tethers | Links per pole | 4 | 1 to 8 |
| Tethers | Draw distance | 256 blocks | 64 to 512 |
| Tethers | Click a pole to remove it | on | |
| Look | Style | Glow | Glow, Rope, Chain |
| Look | Tether color (Glow only) | `#28D7FF` | |
| Look | Anchor color | `#FFC02E` | |
| Look | Ribbon width | 0.10 block | 0.04 to 0.30; rope is 1.25 and chain 1.5 times this |
| Look | Droop | 5% of the length | 0 to 8% |
| Waves | Show waves | on | |
| Waves | Wave speed | 3 blocks/s | 0.5 to 16 |
| Waves | Wave spacing | 10 blocks | 4 to 40 |
| Waves | Wave depth | 30% | 5 to 80% |
| On screen | Show spool | on | |
| On screen | Spool corner | bottom right | any corner |
| On screen | Spool distance from side, from top or bottom | 4 pixels each | 0 to 200 |
| On screen | Spool size | 100% | 50 to 300% |
| On screen | Ribbon to you | on | |
| On screen | Hint when looking at a pole | on | |
| On screen | Inventory button | on | |
| Light | Poles cast light | on | needs LambDynamicLights |
| Light | Pole brightness | level 8 | 1 to 15 |
| Light | Anchor brightness | level 12 | 1 to 15 |

The settings are kept in `config/tetherline.json` in the game folder, which can also be edited by hand while the game
is closed. Values out of range are brought into range, and a file that cannot be read gives the defaults.

Light from the poles is only for the eye: mobs spawn as if it were not there. Only the 64 poles nearest you within 48
blocks give light.

## Where the tethers are kept

`<game folder>/tetherline/singleplayer/<save folder>/<dimension>.dat` and
`<game folder>/tetherline/multiplayer/<server address>/<dimension>.dat`: one file per dimension, so the Overworld, the
Nether, the End and each world of a multi-world server have their own set. The previous file is kept beside it as
`.bak`, and a file that cannot be read is moved aside as `.unreadable` instead of being overwritten. Changes are saved
two seconds after the last one and on leaving. To move tethers to another computer, copy the `tetherline` folder.

Known limit: a proxy network that puts several servers behind one address, each with its own `minecraft:overworld`,
shares one set between them.

## Status

Everything above is built. It was checked by unit tests (`./gradlew test`, 122 tests) and by scripted runs in the real
game on the Vulkan backend with Aidan's full mod set (see "Test in the game"). Not yet tried: physical key and mouse
presses, a multiplayer server, the OpenGL backend with the current drawing, and the styles in motion or under water.

Planned and not started: an optional server side, where the same jar on a server keeps one set of tethers shared by
everyone and enforces its rules (`DESIGN.md` section 9).

## Build

JDK 25 comes from mise (`mise.toml`); Gradle comes from the wrapper. The first build downloads Minecraft, Fabric and
the libraries into `~/.gradle` (about 600 MB).

```bash
mise exec -- ./gradlew build
```

The jar lands in `build/libs/tetherline-<version>.jar`. The versions of Minecraft, Fabric and the optional mods it is
compiled against are in `gradle.properties`; keep them in step with the installed jars.

## Layout

| Path | Holds |
| --- | --- |
| `src/main/java/.../core` | The tether model: poles, links, the connection rule, path distances. No Minecraft classes |
| `src/main/java/.../io` | The file format and the files |
| `src/main/java/.../render` | Drawing: cell meshes, pipelines, styles |
| `src/main/java/.../client` | Keys, clicks, the command, the spool, the hint, the inventory icon, which poles are lit |
| `src/main/java/.../compat` | Mod Menu, YetAnotherConfigLib and LambDynamicLights, each in the one class that touches it |
| `src/main/java/.../dev` | The scripted self-tests; they run only when asked for on the command line |
| `src/main/resources/assets/tetherline` | Shaders and English texts |
| `src/test/java` | Unit tests |
| `tools/launch_test.py` | Starts the game for a self-test without the launcher (macOS, Apple Silicon) |

There are no mixins and no access wideners.

## Test in the game

`tools/launch_test.py <game folder>` starts Fabric 26.4 without the launcher, using the launcher's own Java,
libraries and assets, in a throwaway game folder: copy the jars from
`~/Library/Application Support/minecraft/instances/fabric-26.4/mods` and the built jar into `<game folder>/mods`
first. It prints the game's process id and writes the game's output to `<game folder>/stdout.log`. Single-player
only (the access token is a dummy); add `--quickPlaySingleplayer <save name>` to go straight into a world in
`<game folder>/saves`.

With nobody at the keyboard, add `-Dtetherline.selftest=config-screen`: the game opens the mod's settings screen
from the title screen, saves a screenshot of each tab to `<game folder>/screenshots`, clicks through the styles without
saving, and quits.

The other modes need `--quickPlaySingleplayer <save name>` with a throwaway copy of a save, which they change
(spectator mode, time, weather). `look` takes the same views in every style and saves them as
`screenshots/look-<view>-<style>.png`: a chain of test tethers on open ground, by day (twice, one second apart, to
compare the waves) and by night, then a levelled field with poles close up, a long row, the line to the player, a
torch at night and a dark room. It needs a save without tethers and the default settings, and leaves others.
`benchmark` logs frame times with no tethers, 2,000 in view and 100,000 in the dimension; for it, set
`enableVsync:false`, `maxFps:260` (no limit), `inactivityFpsLimit:"minimized"` and `pauseOnLostFocus:false` in the
game folder's `options.txt` and leave out the Dynamic FPS mod, which slows a window in the background.

`play` uses the mod as a player would, through the code behind the keys and the command: it levels a field, lays a
trail, walks out of range, goes behind a wall, switches and removes poles, visits the Nether and quits right after a
last change. On the way it presses the keys, the attack button and the inventory icon the way the game's input
handlers do, to check what a click on a pole does and does not do, the hint, and that the icon is in the spool's place
and on top of no other widget. It logs a `Self-test: PASS` or `FAIL` line for every check, and saves
`screenshots/play-*.png`. Start it on a save without tethers, so delete `<game folder>/tetherline` first.
`play-verify`, started afterwards on the same save, checks that the same tethers were loaded from the files, and then
clears them.

`settings` lays the same trail, changes one setting after another the way the settings screen does, by night for the
light, and saves `screenshots/settings-*.png` along with `PASS` and `FAIL` lines. It too needs a save without tethers.
It expects the default settings and leaves others, so delete `<game folder>/config/tetherline.json` before and after.

Every launch opens a game window. A build goes into the real `mods` folder only after it was reviewed.

## License

All rights reserved. This is Aidan Dempster's private project.
