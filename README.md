# Tetherline (working name)

A client-side Fabric mod for Minecraft Java 26.4: drop tether poles that link into a glowing trail showing the way
back to an anchor. Purely visual; nothing is placed in the world or sent to the server. The design, its open
questions and the build order are in `DESIGN.md`. So far the drawing exists (`render/`), shown only by the self-tests
below; there is no way to place a tether yet.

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
from the title screen, saves a screenshot to `<game folder>/screenshots` and quits.

Two more modes need `--quickPlaySingleplayer <save name>` with a throwaway copy of a save, which they change
(spectator mode, time, weather). `look` puts a chain of test tethers on open ground near the player and takes pairs of
screenshots one second apart from several places, by day and by night. `benchmark` logs frame times with no tethers,
2,000 in view and 100,000 in the dimension; for it, set `enableVsync:false`, `maxFps:260` (no limit),
`inactivityFpsLimit:"minimized"` and `pauseOnLostFocus:false` in the game folder's `options.txt` and leave out the
Dynamic FPS mod, which slows a window in the background.

Do not copy a build into the real `instances/fabric-26.4/mods` without Aidan's go-ahead.
