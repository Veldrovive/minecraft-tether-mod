# Tether trail mod: design

Status: draft for Aidan's review, 2026-12-23. Nothing but the empty skeleton is built yet.
Working name `Tetherline` (mod id `tetherline`); the name is Aidan's to choose, see "Open questions".

A client-side Fabric mod for Minecraft Java 26.4. You press a key to drop a tether pole; poles close to each other
join with a glowing line, so the lines show the path you took. Some poles are marked as **anchors** (the "special
tethers": a base, a portal, a mine entrance). Every line carries waves of brightness that travel toward the nearest
anchor, and a line from the nearest pole to you changes colour as it gets close to breaking, which tells you when
to drop the next one. The idea is Astroneer's tethers, used for finding your way back instead of for oxygen.

Sections marked **(question)** need Aidan's answer; each gives a recommended answer, and the mod can be built on
the recommendations if he has no preference.

## 1. What "purely visual" means here

The mod draws things and remembers where it drew them. It never changes the world or talks to the server.

- No blocks, entities or items are created. Other players see nothing. A pole cannot be bumped into, broken,
  pushed by a piston or destroyed by an explosion.
- No packets: no custom payloads, no chat commands sent to the server. The server (Fabric + Carpet on the home server, or a
  vanilla one) cannot tell the mod is installed.
- Pole light is client-side dynamic light. It changes what you see, not the real light level: mobs still spawn
  in what the server knows is dark, and Lighty's overlay keeps showing the real values.
- The data lives in files on this Mac. It does not follow you to another computer or to another player.
- The mod reads the world only to draw well: it ray-casts through chunks the client already has, to decide which
  poles can see each other. It never moves the player, so there is no "walk me home".
- Nothing on the HUD. Everything is drawn in the world.

## 2. Placing and removing

Three key binds, registered through Fabric's key mapping API in their own "Tetherline" category of the vanilla
Controls screen, so Controlling's search and Amecs' modifier keys work on them.

| Action | Default key | What it does |
| --- | --- | --- |
| Place tether | `J` | Drops a pole where you stand |
| Place anchor | `K` | Drops an anchor pole; pressed while looking at one of your poles, switches it between pole and anchor |
| Remove tether | `U` | Removes the pole you are looking at (within 6 blocks), else the nearest within 3 blocks |

`J`, `K` and `U` are free in the current `options.txt`; every key nearer to WASD is taken.

**Position.** A pole stands on the block column you are in: x and z snap to the centre of the block, y is your
feet. If you are in the air or swimming, it drops to the first floor within 4 blocks below; with no floor there it
floats where you are (useful over lava or water). Placing within 1 block of an existing pole does nothing, so a
double press cannot stack poles.

**The pole (question 3).** It is drawn geometry, not a block: a thin dark post 1.25 blocks tall with a bright
cube on top in the tether colour (cyan). An anchor is 2 blocks tall with a larger gold cap that turns slowly.
Lines attach at the caps. It is flat-coloured and always full-bright, so it reads as a hologram and cannot be
mistaken for a real block. The alternative is to draw a vanilla block model there (an end rod looks right and
needs no art), which blends in better but looks exactly like a block that is not there.

**Bulk removal.** A client-side command, handled by Fabric's client command API and never sent to the server:
`/tetherline clear <radius>` and `/tetherline clear all` (this dimension), both asking for confirmation by
repeating the command within 10 seconds. A file backup is kept (section 7).

Not in the first version: naming anchors, an auto-place mode that drops poles for you as the line is about to
break (Aidan asked for a key press, and automatic trails are what Footsteps Trail already does), and undo.

## 3. Connection rule

Links are decided when a pole is placed, then stored. They are not recomputed from positions every time, so
changing the link distance later only affects new poles, and removing a pole removes only its own links.

- **Link distance** `L`: 16 blocks by default, measured in a straight line in 3D between the caps
  (question 4). There is no separate vertical limit: a 20-block drop breaks the line like a 20-block walk.
- **The walked link.** A new pole always links to the pole the player line is attached to at that moment
  (section 5), with or without line of sight. You walked from there to here, so the path exists even if the
  straight line clips a corner.
- **Extra links.** The new pole also links to up to 2 more poles within `L`, nearest first, but only where a ray
  between the two caps hits no block. Without the line-of-sight test, two tunnels 5 blocks apart would join
  through the rock, and the direction waves would send you into a wall.
- **No walked link** (first pole, or placed after the line broke): only the extra-links rule applies. A pole with
  no links is fine; it is a new trail.
- Links are not re-tested when the world changes. If you wall off a tunnel, the line stays until you remove a
  pole. Dimensions are separate: nothing links through a portal (put an anchor at the portal).

## 4. Direction to the nearest anchor

**Reading of the request (question 1):** "nearest" is by distance along the lines, not in a straight line. In
a cave the anchor 30 blocks away through solid rock is not the one you want.

Each time the graph changes (place, remove, switch to or from anchor), one multi-source shortest-path pass
(Dijkstra from all anchors at once, edge weight = link length) gives every pole its distance `d` along the lines to
its nearest anchor. On every link, the waves run toward the end with the smaller `d`. Following the waves
therefore always shortens the remaining distance and always ends at an anchor. Where two anchors compete, the waves
part at the midpoint, each side flowing to its own anchor. Cost: microseconds for hundreds of poles, a few
milliseconds for ten thousand; it runs only on a change, never per frame.

**No anchor reachable.** The lines of that group are drawn steady and dimmer, with no waves. Still lines mean
"this trail leads to no anchor yet"; the moment an anchor joins the group, its lines start to flow.

### The shimmer

Brightness along a line is a function of `d` at that point and of time: `pulse(fract((d + speed * t) / spacing))`.
Because it uses `d` and not the position inside one link, the pattern is continuous across poles: a pulse runs the
whole trail and all pulses arrive at the anchor together.

- **Shape.** Each pulse is a comet: a sharp bright front on the anchor side and a tail fading behind it, about a
  quarter of the spacing long. The asymmetry makes the direction readable in a still screenshot too.
- **Speed** 8 blocks per second, **spacing** 10 blocks, so a pulse passes a given point every 1.25 s. The speed is
  deliberately faster than sprinting (5.6 blocks/s): at walking or sprinting speed the pulses still visibly
  overtake you instead of standing still beside you.
- **Clock.** A client render clock, paused with the game, not the server's tick count, so server lag does not
  make it stutter.
- **How it is drawn.** No custom shader. Each link is cut into pieces of at most half a block and each vertex gets
  its colour from the formula, every frame, on the CPU. Far links (beyond 48 blocks) are drawn as one piece with
  the average brightness. A custom shader with a time uniform would make the geometry static, but shaders are the
  riskiest part of the new renderer (two backends, OpenGL and Vulkan), and the vertex counts here do not need it.

Settings: shimmer on/off, speed, spacing, strength. With shimmer off, direction is shown by a static gradient
(brighter toward the anchor) so the feature survives for anyone who dislikes the motion.

## 5. The player line

A line from the pole you are attached to, to your waist (drawn from the interpolated player position, so it does
not jitter, and from the player, not the camera, so Freecam does not drag it along).

- **Attach.** With no line, you attach to the nearest pole within `L` that you have line of sight to (or any pole
  within 3 blocks).
- **Stay.** You stay attached when you lose line of sight (you went round a corner). You switch to another pole
  only when it is nearer by at least 1 block and in line of sight, which stops flicker between two poles.
- **Break.** Beyond `L` the line breaks: it flashes red, fades in a quarter second, and you are detached until you
  come back in range of a pole. Break distance and link distance are the same number on purpose: while the line
  holds, a pole dropped now is guaranteed to link.
- **Colour.** Up to 60% of `L` the line has the tether colour. From 60% to 85% it blends to yellow, from 85% to
  100% to red, and in the last 10% it pulses. The thresholds are settings.
- The player line carries no direction waves; its job is the distance warning.
- Optional soft click when it breaks, off by default (a sound is not visual, so it is opt-in).

## 6. How it is drawn

Verified against the 26.4 jars installed on this Mac, not from older tutorials. 26.x replaced the renderer: draw
calls go through Mojang's `renderpearl` API with OpenGL and Vulkan backends, and world features are "submitted"
into a collector that vanilla sorts and batches.

- **Path chosen.** Register on Fabric API's `LevelRenderEvents.COLLECT_SUBMITS` and call
  `submitNodeCollector().submitCustomGeometry(poseStack, renderType, (pose, vertexConsumer) -> ...)` with a
  vanilla `RenderType`. This is the route vanilla's own entity extras take, so batching, sorting, fog and both
  backends are vanilla's problem. Footsteps Trail, already in Aidan's mod set next to Sodium, ImmediatelyFast and
  Distant Horizons, draws exactly this way (`COLLECT_SUBMITS` + `RenderTypes.debugQuads()`), which is the
  evidence that it survives that set.
- **Path rejected for now.** The Fabric docs' world-rendering example builds its own `RenderPipeline`, fills a
  `StagedVertexBuffer` and issues draws on the `RenderPass` in `AFTER_TRANSLUCENT_TERRAIN` (Chest Tracker does
  this, with a mixin). It gives full control (drawing through walls needs it) at the price of owning buffers,
  pipeline state, the "improved transparency" stages and a `GameRenderer` mixin for cleanup. Kept in reserve.
- **Also rejected.** Vanilla's `Gizmos` debug-drawing API: one colour per line and debug-oriented lifetimes.
- **Render types to use.** Poles: `RenderTypes.debugQuads()` (position + colour, translucent blend, depth-tested,
  no culling). Lines: decided by a look test (question 2) between `RenderTypes.linesTranslucent()` (true
  lines: per-vertex colour and width, constant width on screen, so they stay visible far away; fog applies) and a
  camera-facing ribbon on `RenderTypes.lightning()` (additive glow, width in blocks, so it thins with distance
  like a real cable).
- **No mixins** are planned. Everything hangs off Fabric API events, which is what keeps a mod alive across
  Minecraft updates.
- Lines are depth-tested: rock hides them. Seeing your trail through walls is not in the first version (it needs
  the rejected path, and it is the kind of thing that changes how the game plays).

Per-frame work: poles and links are kept in a grid of 16-block cells. Each frame the renderer takes the cells
within the draw distance (default 96 blocks, capped by the game's render distance), drops links outside the camera
frustum, and emits the rest. Worst realistic case, 300 visible links at full detail: about 20,000 vertices a
frame, the size of a busy particle scene. A vertex budget shortens the full-detail radius before it is exceeded.

## 7. Persistence

- **Settings:** `config/tetherline.json` in the game folder (Fabric's config directory), written by the mod
  itself with Gson, so the mod works when the config-screen library is absent.
- **Tethers:** `tetherline/<world>/<dimension>.json` in the game folder, where `<world>` is
  `singleplayer/<save folder name>` or `multiplayer/<server address as in the server list>`, and `<dimension>`
  is the dimension id with `:` replaced (`minecraft_overworld.json`). Mods' own folders in the game directory are
  the convention for client-only world data (Distant Horizons does the same); nothing is written into the save.
- **Format:** versioned JSON, a list of poles (id, x, y, z, anchor flag) and a list of links (pairs of ids).
- **Writing:** 2 seconds after the last change and on leaving the world; written to a temporary file and renamed,
  with the previous file kept as `.bak`.
- **Known limit (question 5).** A server is identified by the address typed in the server list. The same
  server reached by two addresses (LAN name, Tailscale address, `mc.example.com`) is two separate tether
  sets. A world that is reset keeps its old tethers until cleared.

## 8. Pole light

Done through LambDynamicLights' API, not a second lighting engine. LambDynamicLights 4.14.1 has a
`DynamicLightBehavior` interface for lights that are not entities: a bounding box and a `lightAtPos(BlockPos,
falloffRatio)` function, registered with `DynamicLightsContext.dynamicLightBehaviorManager().add(...)` from a
`lambdynlights:initializer` entrypoint (names confirmed in the installed jar; its docs page describes them).

- The integration is optional. Its one class is only ever loaded by LambDynamicLights calling the entrypoint, so
  the mod runs without it; the light toggle is then greyed out with "needs LambDynamicLights".
- Only poles within 48 blocks of the player are registered as lights, at most 64 of them, re-evaluated once a
  second. A pole does not move, so `hasChanged()` is true once and LambDynamicLights re-lights nothing afterwards.
- Settings: **Poles cast light** (the toggle Aidan asked for, on by default), pole brightness (8), anchor
  brightness (12).
- To check during implementation: the right bounding-box size for a fixed light and its cost with 64 lights
  (LambDynamicLights has a debug view for behaviour boxes).

## 9. Settings screen

Mod Menu's `modmenu` entrypoint returns a config screen factory. **YetAnotherConfigLib builds the screen**, not
Cloth Config: both are installed, but YACL is the one Aidan's set depends on most (Bridging Mod, Chest Tracker,
Durability Guard and Zoomify require it; only Gamma Utils requires Cloth Config), it has colour pickers and
sliders that apply live, and its builder API is the simpler of the two. YACL and Mod Menu are optional
dependencies: without them the mod runs on its config file.

| Group | Settings |
| --- | --- |
| Tethers | Link distance (8 to 48, default 16), extra links per pole (0 to 3, default 2), draw distance |
| Look | Tether colour, anchor colour, line style and width |
| Shimmer | On/off, speed, spacing, strength |
| Player line | On/off, warning thresholds, break sound |
| Light | Poles cast light, pole brightness, anchor brightness |

Keys are set in the vanilla Controls screen, not here.

## 10. Limits

- No hard cap on poles. Memory is about 100 bytes a pole; ten thousand poles in a dimension is a 600 kB file and
  a path recomputation of a few milliseconds.
- Frame cost depends on what is in view, not on the total (section 6). Target: no measurable frame-time change
  with 500 poles in the world and 50 in view.
- Nothing runs on the server thread or waits on disk during a frame; saving happens off the render thread.

## 11. Toolchain and layout

Facts checked on 2026-12-23 (sources: the Fabric 26.4 blog post, the `26.4` branch of `fabric-example-mod`, the
Loom docs, Maven metadata, and the jars in `instances/fabric-26.4/mods`).

- Minecraft 26.x ships unobfuscated: **no mappings**, Mojang's own names, plugin id `net.fabricmc.fabric-loom`
  (not `fabric-loom-remap`), plain `implementation` / `compileOnly` instead of `modImplementation`.
- JDK 25 (Temurin 25.0.5.1, pinned for this project in `mise.toml`), Gradle 9.9.4 through the wrapper, Loom
  1.20.2, Fabric Loader 0.20.1, Fabric API 0.169.5+26.4.1 (the build Aidan has installed).
- Compile-only against Mod Menu 22.0.0-rc.3 (`maven.terraformersmc.com`), YACL 3.9.12+26.4
  (`maven.isxander.dev`) and the LambDynamicLights API 4.14.1+26.4 (`maven.gegy.dev`).
- One source set (`src/main`), `"environment": "client"`. Logic that needs no Minecraft classes (the graph, the
  path pass, the wave function, the file format) lives in its own package and is unit-tested with JUnit, so most
  behaviour is checked by `./gradlew test` without starting the game.
- In-game testing uses the throwaway-game-folder recipe from `docs/hosts/mac/minecraft.md` in the
  infra-management repo: the launcher's own libraries and assets, a copy of the real mod set, plus the built jar.
  Loom's `runClient` is not used; it would download the game assets a second time.

## 12. Build order

1. Skeleton that builds, loads beside the real mod set and shows in Mod Menu (this pass).
2. Look test: hard-coded poles and both line styles in a test world; screenshots for Aidan to choose from.
3. Core: place, remove, links, player line, persistence, with unit tests.
4. Anchors, the path pass and the shimmer.
5. Settings screen.
6. Pole light.
7. Install into `instances/fabric-26.4/mods` (with Aidan's go-ahead) and add the mod to the client doc.

## Open questions

1. **Nearest anchor by path or by straight line?** Recommended: along the lines (section 4).
2. **Line style.** Recommended: decide from screenshots of both in step 2; my guess is the constant-width line.
3. **Pole look.** Recommended: the hologram post, not a fake vanilla block (section 2).
4. **Link and break distance.** Recommended: 16 blocks, adjustable 8 to 48.
5. **One tether set per server address?** Recommended: yes for now; add an alias setting if the LAN and public
   addresses are both used.
6. **Name.** Tetherline (working name), Lifeline, or Waytether. The mod id and package follow the name, and
   renaming is cheap until step 3.
7. **Footsteps Trail** overlaps in spirit (a trail of where you walked, automatic and fading). Recommended: keep
   both for now and decide after using the tethers for a while.
