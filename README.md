# Tetherline (working name)

A client-side Fabric mod for Minecraft Java 26.4: drop tether poles that link into a glowing trail showing the way
back to an anchor. Purely visual; nothing is placed in the world or sent to the server. The design, its open
questions and the build order are in `DESIGN.md`. It is playable: poles are placed and removed with keys, link up,
are saved per world and dimension under `<game folder>/tetherline/`, cast light at night, and a small spool in the bottom
right corner shows how much line is left. Still to come: the optional server side.

## Keys and commands

| Default | What it does |
| --- | --- |
| `J` | Place a tether where you stand; while looking at a pole, remove it |
| `K` | Place an anchor; while looking at a pole, switch it between tether and anchor |
| Left click on a pole | Remove it, and leave what is behind it alone; holding the button to mine never removes one |
| `/tetherline clear <radius>` | Remove all tethers within so many blocks; repeat within 10 seconds to confirm |
| `/tetherline clear all` | Remove all tethers of this dimension; repeat within 10 seconds to confirm |

The keys are in the "Tetherline" category of the Controls screen; the click is whatever the game's own attack key is.

You look at a pole when it is the first thing under the crosshair, within 6 blocks: a block or a mob in front of it gets
the click as usual. Grass, flowers, torches and other blocks you can walk through do not hide it. A line under the crosshair then names the keys that do something to it.

While the inventory is open, survival or creative, a small anchor sits where the spool is otherwise (bottom right unless
you move the spool). Clicking it places an anchor where you stand, and its tooltip names the keys.

## Settings

The settings screen opens from Mod Menu and needs YetAnotherConfigLib. It covers how far poles link and are drawn, the
look of tethers and their waves, what is on the screen (spool, hint, inventory button), clicking poles, and the light. A
change takes effect on saving, without a restart; the link distance and the links per pole count for poles placed from
then on.

The Style on the Look tab changes the whole look: Glow (dark posts, ribbons that shine), Rope (wooden stakes, hemp rope) or
Chain (iron rods, chains). The light of the world falls on rope and chain as on blocks; after a torch is placed they take
a moment to follow. The tether color is for Glow only, the anchor color for all three.

The settings are kept in `config/tetherline.json`, which can also be edited by hand while the game is closed. Values out
of range are brought into range, and a file that cannot be read gives the defaults.

Light from the poles needs LambDynamicLights. It is only for the eye: mobs spawn as if it were not there. Without any of
these three mods the rest works the same.

## Build

JDK 25 comes from mise (`mise.toml`); Gradle comes from the wrapper.

```bash
mise exec -- ./gradlew build
```

The jar lands in `build/libs/tetherline-<version>.jar`.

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
`screenshots/look-<view>-<style>.png`: a chain of test tethers on open ground, by day (twice, one second apart, to compare
the waves) and by night, then a levelled field with poles close up, a long row, the line to the player, a torch at night
and a dark room. It needs a save without tethers and the default settings, and leaves others. `benchmark` logs frame times with no tethers,
2,000 in view and 100,000 in the dimension; for it, set `enableVsync:false`, `maxFps:260` (no limit),
`inactivityFpsLimit:"minimized"` and `pauseOnLostFocus:false` in the game folder's `options.txt` and leave out the
Dynamic FPS mod, which slows a window in the background.

`play` uses the mod as a player would, through the code behind the keys and the command: it levels a field, lays a trail,
walks out of range, goes behind a wall, switches and removes poles, visits the Nether and quits right after a last change.
On the way it presses the keys, the attack button and the inventory button the way the game's input handlers do, to check
what a click on a pole does and does not do, the hint, and that the button is in the spool's place and on top of
no other widget.
It logs a `Self-test: PASS` or `FAIL` line for every check, and saves `screenshots/play-*.png`. Start it on a save without
tethers, so delete `<game folder>/tetherline` first. `play-verify`, started afterwards on the same save, checks that the
same tethers were loaded from the files, and then clears them.

`settings` lays the same trail, changes one setting after another the way the settings screen does, by night for the
light, and saves `screenshots/settings-*.png` along with `PASS` and `FAIL` lines. It too needs a save without tethers. It
expects the default settings and leaves others, so delete `<game folder>/config/tetherline.json` before and after.

Do not copy a build into the real `instances/fabric-26.4/mods` without Aidan's go-ahead.
