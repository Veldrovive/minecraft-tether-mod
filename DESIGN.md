# Tether Crumbs: design

Status (2026-12-23): everything in the build order is built: drawing, model, playable client, settings, pole
light, the interaction round, the three styles and the server side (steps 1 to 7). The same jar goes into a client
and into a server. A second jar with craftable tether blocks is built and was tried once in the game: section 14. How to
install, use, build and test it is in `README.md`; this file is how it works and why.

A Fabric mod for Minecraft Java 26.4. You press a key to drop a tether pole; poles that can see each other join with
a bright, drooping, glowing ribbon, so the ribbons show the path you took. Some poles are **anchors** (the "special
tethers": a base, a portal, a mine entrance). Waves of dimming travel along every ribbon toward the nearest anchor,
and a small spool on the HUD shows how much line is left before the connection to the nearest pole breaks. The idea
is Astroneer's tethers, used for finding the way back instead of for oxygen.

It works on any server as a client-only mod with the tethers kept on this computer. If the same jar is also
installed on the server, the server keeps the tethers, hands them to every player who has the mod, and enforces its
rules (section 9).

## 1. Principles

- **Nothing real is placed** by the client-only jar (section 14 is the version with real blocks). No blocks, entities
  or items. A pole cannot be bumped into, broken or pushed. Players without the mod see nothing and are not affected.
- **Efficient with very many tethers.** People will put down thousands. No work per tether per frame and none per
  tether per tick; the costs are listed in section 8, and every design choice below is made against them.
- **Client light is cosmetic.** The light of poles and lines changes what you see, not the real light level: mobs
  still spawn where the server knows it is dark.
- **No automation.** The mod never moves the player.
- **Nothing on screen without a reason** (Aidan removed an always-on overlay before): the spool shows only while
  a pole is in range, the hint only while a pole is looked at. Each can be switched off.

## 2. Placing and removing

Three key binds in their own "Tether Crumbs" category of the vanilla Controls screen (Fabric's key mapping API), so
Controlling's search and Amecs' modifier keys work on them.

| Action | Default key | What it does |
| --- | --- | --- |
| Tether | `J` | Drops a pole where you stand; pressed while looking at a pole, removes that pole |
| Anchor | `K` | Drops an anchor; pressed while looking at a pole, switches it between pole and anchor |
| Mark | `U` | Looking at a pole: opens the colour menu; with Shift, gives it the last colour used |

Each way to place or remove has a setting of its own: "Keys place and remove tethers", the click on a pole, the pickaxe and
the inventory button. All four are on by default in the client-only jar and off with the second one, where using the item is
how a tether is placed (Aidan: the other ways are confusing there). With the first off, `J` does nothing and `K`, with Shift
or without, only switches the pole looked at; `U` has no setting. The hint and the tooltip of the inventory button leave out
what is off. The name of a key on the Controls screen stays the same.

With Shift held, `J` and `K` place on the block face you look at instead (below). `J`, `K` and `U` are free in
Aidan's `options.txt`; every key nearer to WASD is taken. `M` was the first choice for marks and is the prefix of
26 Litematica hotkeys, which live in malilib's own config and not in `options.txt`.

**Looking at a pole** shows a small hint under the crosshair with the keys as they are bound: click or `J` to remove,
`K` to make it an anchor (or a plain pole again). It appears only then (Aidan's request). For a pole that is a block
(section 14) it says instead that breaking it gives it back, whatever the setting for clicks, and `J` still removes if the
keys do.

**Clicking a pole removes it** (Aidan's request): the attack click, when the pole is the first thing under the
crosshair. That click does nothing else: the block behind is not hit. A block or a mob in front of the pole gets
the click as usual, and holding the button to mine never removes a pole, only a fresh click does. A pole that is a
block (section 14) is left to the game, which breaks it like a torch. Can be switched off in the settings.

**A right click with a pickaxe places a tether** (Aidan's request): the use key, with a pickaxe (the item tag
`minecraft:pickaxes`) in the main hand, while the spool shows a line, connected or blocked. By the same rules as `J`:
at the feet or, with Shift held, on the block looked at, with the same refusals. It only ever places; a pole looked at
stays. Only a fresh press counts, not the repeat while the key is held. The arm swings as for a block. Can be switched
off in the settings.

- **With Shift** and a block under the crosshair the tether comes before anything else (Aidan's request), so a torch,
  block, shield or food in the other hand does not win. The whole press is then used up: the game does not get the
  repeats of it either, or the next tick would place the torch.
- **Without Shift** it counts only when the click does nothing else, so a chest opens and a torch in the other hand is
  placed. The same goes for Shift with an entity or nothing under the crosshair. While a block is being mined the
  game tries nothing with the use key, which makes the click free: it places a tether, whatever the other hand holds.

This is the mod's one mixin. Fabric's use callbacks fire before the game has tried the click, and before the other
hand has had its turn, so they cannot tell a click that did nothing. In `Minecraft.startUseItem` everything that uses
the click returns early; the mixin listens at the end of it, can cancel it at the start for the click with Shift, and
marks the call in `handleKeybinds` that belongs to a press to tell it from the repeat. It has priority 500, because
other mods (BridgingMod, Durability Guard, malilib) also cancel at the start and would otherwise be asked first.

**An inventory button places an anchor** where you stand (Aidan's request): while the survival or creative
inventory is open, a small anchor-pole icon sits exactly where the spool sits (same corner, offsets and size), in
the spool's pixel style, with an outline that turns white on hover or keyboard focus. Its tooltip also names the
key that places a pole, so the mod can be discovered without reading the Controls screen. Pressing it closes the
inventory. It shows whether or not a pole is in range and whether or not the spool is switched on; its own setting
hides it. A first version was a framed 18-pixel button on the inventory panel; Aidan found it huge and oddly
placed and proposed the spool's place.

There is no separate remove key: looking at the pole and clicking or pressing `J` covers it, and the clear command
below covers many at once.

**Position.** A new pole takes one cell of the block grid and a mount (section 14). At your feet that is the block
column you are in and the cell whose bottom is nearest to the floor: floors from half a block below the cell's bottom
(exclusive) to half a block above it belong to it, so on a bottom slab the pole is sunk in and on a dirt path it is a
sixteenth above. In the air or swimming it drops to the first floor within 4 blocks below; with no floor your feet
count instead. Placing where a pole already stands does nothing, with a short message above the hotbar.

**On the block you look at** (Aidan's request): Shift+`J` and Shift+`K` put the pole on the face under the
crosshair, within the game's own reach: a floor, a ceiling or a wall, also slabs, panes, stairs and fences. The pole
takes the cell next to that block on the side looked at, so beside a block that does not fill its own it stands off
it. Its base is the middle of the cell's bottom, of its top, or of the side against the wall. A pole keeps its
**mount** (floor, ceiling or one of four walls) in one byte, together with an inset into the block that only poles
from before the grid have; those also keep their heights to a sixteenth. It is the same pole turned:
the head is 0.86 block out along the face's normal, and one class, `PolePosition`, is the only place that works out
base, head and cell, for links, sight, drawing, the ribbon to the player and the look ray. A server checks reach (8
blocks), that the position is on the grid and that the block behind it has a collision shape, and refuses otherwise.
Known limit: with Sneak set to Toggle each Shift press toggles sneaking.

**Marks** (Aidan's request: a way to tell others "already mined out this area"). A pole can carry one of the 16
dye colours, shown as a band tied round the middle of the post with two hanging ends, in the vocabulary of each
style's anchor piece (cloth on Rope, a painted collar on Chain, a glowing band on Glow), so a marked anchor shows
both. It is in the pole's own mesh (only its cell is re-meshed) and reads the same from every side and on every
mount. A first version, a flag of three cloths at right angles, looked to Aidan like half cubes jutting out of
the pole. `U` while
looking at a pole opens a small panel beside the crosshair, clear of the hotbar: 16 swatches, "No mark", and a
line naming the key for the last colour; `U` again in the panel applies the last colour. Shift+`U` applies the
last colour without the panel, and clears the mark if the pole already has that colour, so marking a row of poles
is one key press each. The last colour is kept in the config file; "No mark" does not count as one. The hint under
the crosshair gains a line for the key. On a server a mark is shared, and who may set one is decided as for
switching an anchor. One byte a pole in the file, none when no pole is marked.

**The pole.** Drawn geometry in the client-only jar and for free placing; a crafted pole is a block with a model
(section 14). In the Glow style it is a dark post 1 block tall with a wider dark head and a bright cyan band, after
Astroneer's tether. Ribbons attach at the middle of the band, 0.86 block up, on poles and anchors alike: the
line-of-sight test and the drawn ribbon then always agree, and switching a pole to an anchor changes no link. An
anchor has a gold band and, above the head, a short mast with a gold tip. A torch tether (section 14) has a lit tip on
top of either, 0.18 block more, which counts for looking at it too. The shape can be iterated later without touching
anything else.

**How a pole is looked at:** a ray from the eye against the pole's box, slightly widened, within 6 blocks. It is
found once per tick, and the keys, the click and the hint all use that one answer. A block with a collision shape
or an entity in front of the pole comes first; grass, flowers and torches do not hide a pole. A pole whose box your
own eye is inside is not looked at (otherwise sneaking right after placing one would make the next click remove
it), and none is while a screen is open or the camera is not the player's. Poles are not blocks or entities, so the
game's own targeting does not see them.

**Bulk removal.** A client-side command: `/tethercrumbs clear <radius>` (the poles left around it are linked again by
the rule) and `/tethercrumbs clear all` (this dimension),
confirmed by repeating the command within 10 seconds. On a server with the mod, clearing is the server's decision
(section 9). Ids go on counting after `clear all`: a pole placed afterwards never gets the id of one that is
gone, so a request still on its way for an old pole cannot hit a new one.

Not in the first version: naming anchors, automatic placement, undo.

## 3. Connection rule

One rule decides everything: **two points connect when they are within the link distance and the straight line
between them passes through no block.**

- **Link distance** `L`: 16 blocks by default, adjustable 8 to 48, measured in 3D between the pole heads.
- **Line of sight.** A ray between the two heads is tested against block collision shapes (grass, torches and
  water do not block; anything you cannot walk through does). The ribbon droops, but the test is on the straight
  line: the droop is only how it is drawn (section 6).
- **Which poles link** is section 3a.
- **At most 8 sight tests** for the connection check, on the 8 nearest poles within `L`, nearest first.
- **The player's connection uses the same rule,** tested against the head of the pole that would be placed if you
  pressed the key now. So "the spool shows a connection" and "a pole placed now will link" are the same fact, which
  is the intuitive behaviour Aidan asked for.
- **Spacing.** A pole is refused only where one already stands: in the same cell of the block grid, or with its base
  nearer than half a block. The next block over is allowed.
- Links are stored. They are not re-tested for sight when the world changes: wall off a tunnel and the ribbon
  stays. Changing `L` later takes effect where links are next chosen again (section 3a), which also removes links
  that have become too long.
- Dimensions are separate; nothing links through a portal (put an anchor at the portal).

## 3a. Which poles link

**The rule ("third pole between").** Two poles are linked exactly when they are within `L`, in sight, and there is
no third pole, in sight of both, that is nearer to each of them than they are to each other. Exact ties, common
on a block grid, are broken by where the poles stand (never by which was placed first), so of the three sides of
a triangle the last in that order is always left out. This is the relative neighbourhood graph of the poles,
restricted to pairs in range and sight.

- **It does not depend on the order of placing** (Aidan's requirement): whether two poles are linked follows from
  where the poles are and what is in sight, never from other links. A set built pole by pole in any order, also
  with removals, equals a plain computation over the whole set (tested on random fields with walls and on grids
  full of ties).
- **Nothing is lost:** it contains the shortest network that connects everything, so whatever range and sight can
  connect is connected.
- **What it looks like:** poles in a row form a plain line; a pole placed between two linked poles takes the link
  over; two trails side by side form a ladder; a grid of poles has no diagonals. Loops of four and more occur,
  triangles never. 400 poles 2 blocks apart had 1,590 links under the first rule.
- **Placing a pole** links it to every pole in range by the rule (so always to the nearest in sight) and removes
  each existing link it now stands between. Nothing else can change.
- **Removing a pole** takes its links and links the pairs it stood between, where the rule now says so.
- **Sight:** a pair that is linked counts as in sight without a ray, others cost one ray, remembered for the
  change. Beside a settled line a placement casts 1 ray.
- **Bounds,** for packed clusters only: a change looks at the 48 nearest poles and casts at most 256 rays; what
  is not reached stays as it is until `relink`. Within these bounds the result is exact.
- **`/tethercrumbs relink <radius>`** applies the rule to every pair around the player: for networks laid under the
  first rule, and after lowering `L` (links that are now too long go only then, or when a pole comes between). On
  a server for operators (the owner of a single-player world counts); in the client's own command for its own
  tethers on servers without the mod. Poles in unloaded chunks, and their links, are left as they are. A wall
  built through a line later does not cut it.
- **The other links that change** travel with the change: `pole_placed` and `pole_removed` carry the links removed
  and added, so a client never holds half of one. After `relink`, or a change too large for that, the whole set is
  sent.
- **Cost** (in the model, without the rays): placing among 400 poles 2 blocks apart 0.023 ms median, 0.05 ms
  worst, about 41 rays; in a 100,000-pole world of trails 0.002 ms; relinking 5,000 poles of trails and bases
  5 ms.
- **The connection check is unchanged** (8 nearest, 8 rays). "Connected" still means a pole placed now will link;
  the reverse fails only when more than 8 poles are in range and none of the 8 nearest is in sight.
- There are no settings: "Links per pole" is gone, and old rules and config files that still have it load.

**How it came about.** With the first rule (a new pole links to its 4 nearest), poles near each other all linked
to each other. Aidan compared with Astroneer, which links a new tether only to the closest tether of each
separate network (a tree; patch 1.0.13), and wanted neither that nor a rule that depends on the order of placing.
Tried on the way: skipping small loops in placement order (1,516 links for the 400 poles); then, at his
suggestion, choosing the links of the neighbourhood again each time, shortest first, leaving out loops of fewer
than 5 poles. That was built and thinned well (about 820), but two trails side by side became one rail with rungs,
straight runs of close poles got links skipping four poles, the loop size hardly mattered, and a placement cost
0.2 ms. A drawing of five layouts under the three rules decided it for the present rule.

## 4. Direction to the nearest anchor

"Nearest" is **by path**: the sum of the straight-line lengths of the links on the way (Aidan's decision).

Every pole has a distance `d` along the links to its nearest anchor. On each link the waves run toward the end with
the smaller `d`, so following them always shortens the remaining distance and always ends at an anchor. Where two
anchors compete, the waves part at the midpoint.

- **Keeping `d` current.** Placing an ordinary pole is the common case and costs a handful of operations: its `d`
  comes from its neighbours, and nothing else changes unless the new pole opens a shortcut, which is relaxed
  outward from there. Removing a pole, or adding or removing an anchor, can change `d` over a wide area; that is
  recomputed on a background thread (multi-source Dijkstra from all anchors) and swapped in when ready, so the game
  never waits for it.
- **No anchor reachable.** That group's ribbons are steady, with no waves. Still ribbons mean "this trail leads to
  no anchor yet".

### The waves

Waves of **dimming** on a bright ribbon (Aidan's choice): the ribbon is at full glow, and darker bands travel along
it toward the anchor.

- Brightness at a point is a function of `d` there and of time: `1 - depth * pulse(fract((d + speed * t) /
  spacing))`. Because it uses `d`, not the position inside one link, the bands run continuously through the poles
  and converge on the anchor.
- Each band rises quickly on the anchor side and fades slowly behind, so the direction is readable in a still
  frame too. The edge is a smooth ramp, not a step.
- Subtle and slow (Aidan's call after watching the first test): the ribbon reads as steadily bright with a gentle
  darker ripple moving along it. Defaults: speed 1.5 blocks per second, spacing 10 blocks, depth 30%. All three are
  settings, and the waves can be switched off.
- At 1.5 blocks per second you outrun the bands when walking toward the anchor (4.3 blocks per second), so they
  appear to drift back past you; stand still for a moment to read the direction.
- **Drawn in the shader, not on the CPU.** `d` is stored in each vertex and the fragment shader places the bands.
  Time is sent as a wave phase in one small uniform block per frame, and goes by the client's own ticks and the part of
  one that has gone since (`WorldClock`). So the waves stand still while a single-player game is paused or its ticks are
  frozen (`/tick freeze`), and slow down with a lower tick rate; the client itself never ticks faster than 20 a second. The
  game's shader clock (`GameTime`) is not used: it follows the server's tick count, wraps every 20 minutes and jumps when
  a server lags. The phase is wrapped in double precision on the CPU, so the motion stays smooth for any speed and
  spacing.
- **Where `d` peaks inside a link** (between two anchors, or on a link that is on no shortest path) the mesh uses
  `min(dA + s, dB + length - s)` at each vertex, so the bands part there and run to both sides. A group with no
  anchor has steady ribbons (a negative `d` in the vertex tells the shader).

### The sway

A second way to show the same direction (Aidan's idea, for the rope and the chain, where bands of dimming look out
of place): the line itself moves up and down in a long, slow wave that travels toward the anchor. The setting "Wave
animation" chooses: Dimming, Wiggle, Both, or Auto (default), which dims Glow and sways Rope and Chain. Under Both
a line sways while the bands of dimming run along it, each with its own motion.

- **Shape** (Aidan's formula, after two versions that did not read): `D` is the distance to the nearest anchor
  counted in links, whole links for the poles and the fraction between them, and the lift is
  `H * amp(L) * sin(pi * u) * sin(2 pi * (D / wavelength + t / period))`, with `u` the place on the link from 0 to
  1. The second sine is one wave that travels toward the anchor along all links; because it goes by `D`, every link
  holds the same part of a wave whatever its length, and what reaches a pole comes out of the next link at that
  moment. The first sine is an envelope that pinches at every pole: there the line does not move, it only pivots.
- **Wavelength** is the setting "Wiggle length" in links, 0.5 to 6, default 1.25. The product of the two sines is
  two waves of half the size; below 2 links both run toward the anchor, at 2 one of them has no direction (the link
  just bobs) and above 2 it runs away from the anchor, so long waves hide the direction. At 1 every link does the
  same at the same moment; 1.25 staggers them and the low point of a link still moves toward the anchor for 98% of
  a round. **Period** is 16.8 / wave speed seconds: 11.2 at the default. **Height** `H` is the setting "Wiggle
  height", 2 to 30 cm, default 10: the movement at the middle of a link of 12 blocks or more; `amp` scales it down
  in proportion on a shorter link, like a short taut rope. Vertical only.
- **Hop counts.** The model keeps, beside each pole's path distance, the number of links on that same shortest
  path (fewer links win an exact tie), updated wherever the distance is; neither is stored or sent. Between two
  anchors, where the path distance peaks inside a link, `D` is rounded over the peak so the two halves meet
  without a corner.
- **What was tried before:** a fade over four blocks at each pole (every link swayed by itself), then the wave
  minus the straight line between its values at the two poles (smooth through the poles, but with a wave as long
  as a link it looked like a standing wave and the direction could not be read).
- **The line turns with its slope** (Aidan: "we do have to angle the segments"): the vertex shader adds the slope of
  the lift to the resting tangent before it works out the strip's width direction, so the rope's twist and the
  chain's links stay square to the line instead of being sheared. The extra length, under 2% at the greatest
  height, is ignored.
- **In the vertex shader only.** Nothing is re-meshed and nothing is computed per tether: the per-frame block
  carries the height (0 while the sway is not in force) and a phase for each animation; both phases always
  advance, so switching between the four values makes neither pattern jump. Cell bounds allow for the greatest
  height, so nothing is culled wrongly.
- **Known limits:** line segments are 1.5 blocks long, so at 30 cm with the shortest wiggle length the sway shows corners;
  world light is not recomputed for the moved line; with the greatest droop (8%) a height
  of 20 cm dips a 16-block link about 14 cm into level ground (at the default 5% it stays 16 cm above).

## 5. The spool

The warning for "the line is about to break" is a HUD element, because the ribbon to the pole behind you is out of
view in first person. It is registered through Fabric API's HUD element registry and sits in a bottom corner
(bottom right by default; side, offset and size are settings).

| State | When | What the spool shows |
| --- | --- | --- |
| Connected | A pole passes the connection rule | Thread wound on the spool in proportion to the line left (`1 - distance / L`), and a line running off it toward the middle of the screen; cyan, red once a quarter or less is left |
| Blocked | Poles are in range but none is in line of sight | The thread that range would give, in red, and the line running off stops at a vertical bar (a wall) standing in its way (Aidan's request: the bar blocks the line, it is not across the spool) |
| Snapped | The connection was just lost by distance (not by removing the pole) | An empty red spool for 2 seconds |
| Hidden | No pole in range | Nothing |

**It goes by the spot the next pole is about to be placed on** (Aidan's request): the feet or, while Shift is held, no
screen is open and a block face is in reach, that face. If no line reaches the face, the spool is the empty red one for
as long as it is aimed at, or hidden where it would be hidden anyway. Aiming starts no two-second snap and does not touch
what is known of the feet, by which the ribbon to the player and the snap go on. It costs at most one more check a
tick, when the face changes or the feet are checked, and none without Shift.

**With a crafted tether in either hand** (section 14, Aidan's request) it goes by the block looked at all the time: Shift and
an open screen make no difference. While no block is in reach the spool shows what there is for the feet, with most of its
colour taken out and a little darker. The first jar knows the items by the item tag `tethercrumbs:tethers`, which the second
fills. The pickaxe click still goes by the place where it puts the pole.

**A sign for the pole just placed** (Aidan's request): for 1.5 seconds a small pole stands beside the spool, in place
of the line's faded end or the wall. If the pole was linked, its band is lit in the line's colour, or the anchor's, and the
line runs into it; if it stands alone, the band is unlit and there is no line. An anchor also has its tip. The next
pole replaces the sign. It shows only for poles this player placed, and only while the spool shows a line. On a server
it goes by the `pole_placed` message, so an upload, or a placement so large that the whole set is sent, gives none.

The connection is re-evaluated every 5 ticks and at once after a tether is placed, switched or removed, never per
frame: nearest poles first, at most 8 rays. The spool's logic is a small state machine without Minecraft classes,
unit-tested; the drawing is rectangles on whole screen pixels, 12 by 14 GUI pixels plus 8 for the line (Aidan
found the first, hotbar-slot-sized one too large), crisp at GUI scales 1 to 4. The line always points toward the
middle of the screen: in a left-hand corner the drawing is mirrored. Nothing in it is animated; how long the sign and the
snapped spool stay goes by real time, also in a paused game. While an inventory
screen shows the anchor button in its place, the spool is not drawn; both take their place from one piece of code.

A ribbon is also drawn to the player's waist, as in Astroneer (visible in third person and when you look down or
back). It carries no information of its own and can be switched off in the settings.

- **It ends on the nearest line, not on the pole** (Aidan, after Astroneer: the jump from pole to pole while
  running along a line was distracting). Only the drawing changed: which pole the player is connected to, the
  range, the sight test and the spool still go by the nearest pole, because "connected" has to keep meaning that a
  pole placed here would link. The ribbon ends at the nearest point of the lines that leave the connected pole.
  The line beside the player always joins the two poles the connection switches between, and the nearest point on
  it is the same for both, so the end slides along the line. A pole without lines, or a point hidden by blocks,
  gives the pole's head as before.
- **On the line as drawn:** the end takes the line's droop and the sway's lift at that point in that frame. The
  lift is worked out on the CPU from the frame's phase, a second copy of the shader's formula that a unit test
  pins to the shader's own text. The ribbon's waves and brightness continue from the line's values at the point.
- **Cost and smoothing:** each frame a projection onto the connected pole's lines that are in sight (usually one
  or two); sight to the point is tested in the existing connection check with rays left over from its budget of
  8, and a change of sight counts after two checks in a row. Another line must be 0.4 block nearer to take over,
  and a change of line or a fall back to the pole eases over a quarter of a second, which stops with a paused game but not
  with frozen ticks, in which a player still moves. Inside a sharp bend the
  nearest point really does leap from one line to the next; during that ease the end is on neither.

## 6. How it is drawn

Verified against the 26.4 jars on Aidan's Mac. 26.x replaced the renderer: draws go through Mojang's `renderpearl`
API, with OpenGL and Vulkan backends (this Mac runs Vulkan on MoltenVK).

**Cached meshes, animated by the shader.** The world is divided into 32-block cells. Each cell that holds tethers
has one GPU buffer (ribbons, then poles), built when something in the cell changes and otherwise left alone. A
frame costs two draws per visible cell (poles, ribbons), whatever the number of tethers. Meshes exist only for
cells within 256 blocks of the camera, are built at most 8 per frame, nearest first, and are culled against the
view frustum by their bounding box. This needs the lower-level path (the mod's own `RenderPipeline`
and buffers, drawn on the level's `RenderPass` from Fabric API's `LevelRenderEvents`), the same family of calls
Litematica and Chest Tracker use in Aidan's mod set. The simpler path (`submitCustomGeometry`, which Footsteps Trail
uses) rebuilds all geometry on the CPU every frame and is not used. The one ribbon that moves every frame, the one
to the player, has its own small reusable buffer and one extra draw with the same pipeline.

**Driven by the model.** The renderer listens to the tether set and marks stale only the cells a change touches:
the pole's own cell and, because a link is meshed in the cell of its lower-id pole, the cells of its neighbours.
Stale cells in range are rebuilt at most 8 per frame, nearest first, and a cell's old mesh is drawn until its
replacement exists. Building a cell reads positions, flags, distances and links straight from the set; nothing
per pole is kept outside it.

**Filled exactly as counted.** A cell's buffer is sized by counting first and filled second, so the two must agree
to the vertex. The number of segments of a link is therefore worked out in one place (`CellGeometry.Builder.segments`)
and handed to both; until 2026-12-24 the count used the link's length in the world and the fill the length relative
to the cell, the two could differ in the last bit when a length was a multiple of 1.5, and such a link (floor poles
15 blocks apart in one column, for one) killed the game with a `BufferOverflowException` every time it came into
range. A test fills 210,000 random links and every straight-up link from 2 to 16 blocks on every mount in every
style and compares. Behind that, `MeshGuard`: if building one cell's geometry throws, or writes less than was
counted, that cell has no mesh, the failure is logged once per cell, and the game goes on; the same for the ribbon
to the player. Errors from the GPU itself are not caught, so a lost device still shows.

**The ribbon** looks like a glowing cylinder and costs like a flat strip:

- Each link is a curve with a droop (a parabola, deepest in the middle: 5% of the length by default, a setting
  from 0 to 8%, growing with length up to 10 blocks and constant beyond, so at most half a block by default). It
  is cut into a segment per block and a half or so.
- Each segment is a 4-vertex quad. The vertex shader turns the quad to face the camera (the technique vanilla uses
  for its own lines, but with a width in blocks, not pixels, so it thins with distance like a real cable).
- Its texture shades it across the width: a near-white core, the tether colour around it, and a soft edge that
  fades out. That profile is what reads as a round, glowing tube. Fog is applied the way vanilla does, so distant
  ribbons fade like terrain.
- A ribbon is never drawn thinner than about 1.2 pixels, so a distant one stays a line instead of breaking into
  dots.
- Nor wider than 1.8% of the screen's height: up close, and above all on the ribbon to the player in first person,
  the true width would cover the middle of the view.
- Not done yet: fewer segments per link in far cells (the droop is invisible at that distance).

**Poles** that no block stands for are textured boxes with vanilla's fixed per-face shading, in the same buffer as the
cell's ribbons. They have their own small shader, because they combine a cell origin, the lightmap and fog. In the
Glow style they ignore world light, so posts look a little light at night; in the lit styles they take it as the lines
do (section 6a).

**Shaders** are small GLSL files in the mod's assets, `assets/tethercrumbs/shaders/`: `core/ribbon.vsh` is the line's
vertex shader for every style, `core/glow.fsh` draws the line that gives off light and `core/lit_line.fsh` the others,
`core/pole.vsh|fsh` draw the poles, and `include/frame.glsl` and `waves.glsl` are shared. There are two pipelines for
poles and two for lines (unlit and lit). A unit test compiles the shaders of all four with the game's compiler and
checks that they fit their vertex data and textures.

**What the look test established** (Vulkan on MoltenVK, three runs; OpenGL 4.1, one run):

- **Where it draws:** `LevelRenderEvents.AFTER_SOLID_FEATURES`, with buffers and uniforms prepared in
  `BEFORE_RENDER_PASS`. That part of the frame is the same in both transparency modes; the Fabric docs' example
  event (`AFTER_TRANSLUCENT_TERRAIN`) is skipped under improved transparency. No mixin is needed.
- **Blend and depth:** the Glow ribbon is blended for its soft edge, cull off, and writes depth, because water, glass
  and the sky are drawn after it and would paint over it otherwise; fragments under 10% alpha are discarded. Poles
  are opaque and culled.
- **Vertex data:** a ribbon vertex was 20 bytes at the time (position relative to the cell, tangent and side as 4
  signed bytes, `d`); the styles added light and a coordinate along the link, see section 6a. The cell's block origin is a per-instance integer attribute, combined in the shader with the camera's block
  position, so positions stay exact far from the origin and a cell needs no uniform. The colour is a uniform, so
  changing it needs no re-mesh. Quads use the game's shared quad index buffer.
- **Pipelines compile on first use** (the game's precompile list is closed before mods load); the first-use hitch
  is not measured.
- **Open:** the one OpenGL run (with improved transparency) showed holes in the terrain. Tethers drew correctly;
  whether the holes come from OpenGL, improved transparency, Distant Horizons on a busy machine or this mod is not
  settled. To settle: the same run without Tether Crumbs. Aidan's Mac uses Vulkan, where it did not appear.

Ribbons are depth-tested: rock hides them. Seeing the trail through walls is not planned.

## 6a. Styles

Aidan asked for alternative looks, "like a stick and rope instead of the glowing ribbon". A style is a complete look
chosen in the settings (first option of the Look tab), applied on save: the drawn pole's shape, the textures of pole
and line, and whether they glow or are lit by the world. A pole that is a block looks the same in every style (section
14). All three stay for now: Aidan wants to see them as textures in the game before he decides which to keep.

| Style | Pole | Anchor | Line | Line width |
| --- | --- | --- | --- | --- |
| Glow | Dark post, bright band | Mast with a bright tip | Glowing tube in the tether colour | 1 x the setting |
| Rope (default) | Wooden stake with turns of rope | Taller, cloth band with two hanging ends in the anchor colour | Twisted hemp rope | 1.25 x |
| Chain | Iron rod with a collar | Collar and a ring on top in the anchor colour | Chain links with see-through holes | 1.5 x |

- **One description per style** (`render/TetherStyle`): pole parts, line width, lit or not, the colour that stands
  for the line on the spool. A fourth style is one enum constant, two textures and a name.
- **The look is in textures** (Aidan's decision): `textures/line/<style>.png` and `textures/pole/<style>.png`, which
  the game's texture manager holds (`render/StyleTextures`), so a resource pack replaces them and F3+T loads them
  again. What each file shows is in `README.md`. Code keeps what a texture cannot say: the droop, the waves and the
  wiggle, the width, the boxes of a pole, fog and light. Colours from the settings multiply white parts of a pole's
  texture; for the glowing line the texture says how much white is added to the tether colour (its RGB) and how opaque
  the line is (its alpha). The waves dim that white faster than the colour, or it would turn grey.
- **A pole's texture is one sheet:** each box shows a rectangle of it, `PoleShape.Patch`, given with the box. The
  places are worked out once for each mount, so that the picture turns with the pole. Nearest texel, no smaller
  levels: they would mix neighbouring rectangles.
- **Same geometry and cost in every style:** the same strips, buffers and draw calls. Rope and Chain are opaque
  (Chain discards its holes); only Glow is blended.
- **Pixel-art surface:** a lit line shows single texels, and fades to the average colour of its texture where a texel
  is smaller than about half a pixel, so distant lines do not shimmer. A texture of 8 columns or more steps down
  through its smaller levels first. These are the mod's own (`LineTextureProvider`), down to a single texel, which is
  the average: the game's stop at the first odd size, and holes would count as black. The pattern runs on a coordinate
  along each link (a float in the vertex), since the wave's path distance mirrors at the middle of a link.
- **World light (Rope, Chain):** block and sky light are baked per vertex when a cell is meshed (lines at every
  joint, on the straight line between the pole heads because the droop can dip into a block; poles at the head)
  and looked up in the game's own lightmap, so time of day, the brightness setting, night vision and dynamic
  lights behave as for blocks. The game does not say where light changed, so the cells within 48 blocks of the
  player take turns to be re-meshed, one every 10 ticks; a new torch can take a few seconds to show. Farther cells
  keep the light they were meshed with. Glow ignores world light.
- **Vertices:** line 32 bytes: position, tangent with the side of the strip, path distance, cell origin, the distance
  in links `D` as a float and how it changes along the link, the place on the link (exactly 0 and 1 at its ends) and
  the link's length as 16-bit fractions, light as two bytes. Pole 24: position, tint, light and the place on the
  texture. Glow carries the light bytes unused, so there is one mesh format.
- **Torch tethers** (section 14) have the same tip in every style, on whatever is topmost: a dark box of coal and on it
  a smaller flame. The flame's vertices carry full block light in place of the world's, so it shines in the lit styles
  too; the coal is shaded and lit like the rest of the pole.
- All styles keep the attach height, pole heights and the widest radius, so placing, linking and looking at a
  pole are the same.
- The waves dim or sway the line in every style (section 4). The tether colour tints Glow only and is greyed out
  otherwise. The spool's thread takes the style's line colour. The light of poles and lines is governed by its own
  settings in every style.

Known weak points, seen in the look test: a rope is a plain brown line beyond about 20 blocks and shows less on
dry grass than Glow; near your feet the pattern of the line to the player is stretched.

Rope and Chain are nearly black in an unlit cave unless pole light is on. Aidan decided against a minimum
brightness: they stay fully lit by the world, like blocks.

## 7. Persistence without a server mod

This section is about a server that does not have the mod. In the player's own world and on a server with the mod
the tethers are in the world save (section 9).

- **Settings:** `config/tethercrumbs.json` in the game folder, written by the mod itself, so it runs without a
  config-screen library.
- **Tethers:** `tethercrumbs/<world>/<dimension>.dat` in the game folder: `<world>` is `singleplayer/<save folder>`
  or `multiplayer/<server address>`. One set per entry in the multiplayer list (an entry is known by its address).
- **Every world has its own set** (Aidan's requirement): the file is named by the dimension's id, so the
  Overworld, the Nether, the End, a datapack dimension and each world of a multi-world server (which the server
  presents to the client as a dimension with its own id) are separate. Known limit: a proxy network that puts
  several servers behind one address, each with a `minecraft:overworld`, cannot be told apart by address and id;
  the server-side component solves that for servers that install it.
  Characters a file system refuses are percent-encoded (`minecraft%3Aoverworld.dat`), so two names never collide.
- **Format:** compressed NBT, the game's own format, with a format number. A few arrays for the whole set, not a
  compound per pole: positions as steps from the previous pole, links as "how many poles back", ids as runs. A
  trail is then nearly the same few numbers repeated, which compresses to a few bytes a pole. Mounts, kinds
  (section 14) and marks are a byte a pole each, left out when no pole has one. Path distances are
  not stored; they are recomputed on load. The same encoding is used by the server side and on the wire.
- **Writing:** 2 seconds after the last change and on leaving the dimension or the game, on a thread of its own
  that handles files one at a time and in order, to a temporary file that is then renamed, with the previous file
  kept as `.bak`. Quitting waits for the last save. A failed save is logged, not shown to the player.
- **Path distances after a removal** are recomputed on that same thread from a snapshot and applied on the game
  thread if the set has not changed meanwhile.
- **A file that cannot be read** (damaged, or written by a newer version) is moved aside as `.unreadable`, never
  overwritten; the backup is used instead, or an empty set.

## 8. Efficiency

| Operation | Cost |
| --- | --- |
| Where no pole is near | A few comparisons a tick and a frame: no ray, no buffer write, no allocation |
| A frame | Two draws per visible cell that has tethers (poles, lines); no per-tether work |
| A tick | The connection check four times a second while the player moves, once a second after a second of keeping still (3 rays); the pole looked at |
| Light in the lit styles | One near cell's light is sampled every 10 ticks; it is meshed again only if the light differs |
| Placing a pole | A neighbour lookup in the cell grid, the linking rule over the poles in range (section 3a; 1 ray beside a settled line, 256 at most), a few operations to set `d`, one or two cells re-meshed |
| Anchor change or removal | Background recomputation; affected cells re-meshed a few per frame, nearest first |
| Memory | About 65 bytes a pole in the model; meshes only for cells within the draw distance |
| Disk and network | About 18 bytes a pole, 4 compressed |

Targets, to be measured by an automatic benchmark in the test harness: 100,000 poles in a dimension and 2,000 in
view with no measurable change in frame time; placing a pole in that world under 1 ms on the game thread.

Light is bounded separately: at most 64 lights, of the poles and lines nearest the player, are registered.

Measured on the model alone (unit test at 100,000 poles and 129,000 links, sight tests faked, M-series Mac):
extending a trail 0.0004 ms, placing in a built-up area 0.001 ms, a connection check 0.001 ms, removing a pole
0.0005 ms, a new anchor that lowers 1,000 poles 0.05 ms, a full distance recomputation 11 ms (done off the game
thread from a snapshot that takes 2 ms), saving 106 ms and loading 8 ms (both off the game thread), file size
3.85 bytes a pole. In the game (Vulkan, render distance 16, 300 frames a case, cases interleaved, taken before the Mac got busy):
the mod's own CPU time per frame averaged 0.06 ms with 2,035 poles in view and 0.09 ms with 100,160 poles in the
dimension (231 draw calls, 5.7 MB of meshes for the 330 cells in range); GPU time for the main pass was within
noise of the run without tethers. Whole-frame times were paced to 120 Hz by macOS in most runs, so they prove
little; the one unpaced run showed +0.3 to +0.5 ms on average, not separated from noise.

**The night of 2026-12-24** (Aidan: "make sure we are not impacting the game nearly at all"). Measured with the
`perf` self-test: every entry point of the mod traced with `System.nanoTime`, Flight Recorder for allocation, and
counters for rays, meshes and the sections the game re-meshes; old and new builds on the same stages. Traced times
are upper bounds. Per second of play on the game's main thread, before → after:

| Stage | Mod's own time | Rays | Allocation by the mod |
| --- | --- | --- | --- |
| No poles in the world, or none within reach | 1.5 → 0.3 ms | 24 → 0 | 66 → 0 kB |
| Standing by a 300-pole trail, Rope, connected | 6.2 → 3.9 ms | 32 → 3 | 542 → 3 kB |
| Walking along it | 6.4 → 5.4 ms | 32 → 32 | 357 → 105 kB |
| 2,000 poles in view, 100,000 in the dimension | 8.3 → 6.3 ms | | 140 → 32 kB |

What was done: one question, "is any pole near?" (`NearbyPoles`, answered again only when the set or the player's
cell changes), comes before everything that runs per tick; the renderer returns at once without cells and looks only
at the cells that came into range when the player crosses into another; the spool is one thing handed to the game,
the same object every frame; the ribbon to the player is written once per joint and not uploaded at all while the
player and the line keep still; the hint asks for the key's name only while a pole is looked at; a cell's light is
sampled into one number and the cell is meshed again only if the number differs (a third of the cost, and no GPU
buffer made or freed in steady light: 0 of 96 meshes in 35 s, 18 before); faces of a pole that lie inside another of
its boxes are not meshed (Rope 28,944 → 24,272 vertices for 300 poles). GPU time for the mod's draws is 3 to 160
microseconds a frame in every scene and style, not separable from noise, before and after. Pole light: section 10.

**The textures (2026-12-26), not measured yet.** No work per link or pole was added to a frame: it looks up two
textures by name and binds them. A pole's vertex has 4 bytes more (24), a fragment of a line reads two texels in place
of working out the pattern, one of a pole reads one. With the second jar the mod's meshes hold no block poles; those
are in the game's own chunk meshes.

**Decided against, so that nobody tries again:** fewer draw calls by taller cells (the draws are 1.3 to 1.6 ms a
second for 70 cells; culling would get coarser); the shaders (all the mod's drawing is under 0.2 ms of GPU a frame);
saving (0.4 ms for 5,000 poles on the server thread, the write is elsewhere); sorting stale cells; model memory
(71 to 134 bytes a pole). What is left above 0.05 ms a second is the draws themselves, the frustum test of the
cells, the frame's uniforms, the ribbon while moving and the pole looked at while moving.

## 9. Server side

The same jar, installed on a Fabric server, turns the tethers into a shared feature of that server. A player's own
world runs the same server code inside the game, so single player goes through it too.

- **One shared set** for everyone on the server (Aidan's decision), as in Astroneer co-op. Each pole remembers who
  placed it.
- **Storage.** The game's own saved data, one file per dimension in the world save
  (`dimensions/<namespace>/<dimension>/data/tethercrumbs/tethers.dat`, format 4: format 2 added the owners, 3 the
  mounts and marks, 4 the kinds, each left out when no pole has one; older formats still load, an older jar moves
  a file of a newer format aside as unreadable), so it is
  written and backed up with the world and obeys `save-off`. There is no `.bak` beside it: the world's backups are
  the backup. A file that cannot be read is moved aside as `.unreadable`.
- **Joining.** A client with the mod is sent the rules and the whole set of its dimension (about 4 bytes a pole),
  again on every change of dimension, then single changes as they happen. A client without the mod is sent nothing
  and notices nothing. A client with the mod on a server without it uses its local files (section 7).
- **Authority.** The client asks ("place where I stand", "remove this", "switch this anchor"); the server decides
  from what it knows itself (the player's position, an 8-block reach, the connection rule, the rules below), applies
  it and tells everyone in the dimension, in the order things happened. A client never applies its own request; it
  shows what the server sends. A refusal goes back with its reason and shows above the hotbar. Requests are limited
  to a burst of 20 and then 10 a second per player.
- **Rules.** On a dedicated server they are in `config/tethercrumbs-server.json` (written with defaults at first
  start, re-read by `/tethercrumbs reload`) and override the client's settings, which then show as set by the server
  and cannot be changed:

  | Rule | Default |
  | --- | --- |
  | Link distance | 16 |
  | Poles and lines may cast light | yes |
  | Tethers per player (only drawn ones, all dimensions, 0 = no limit) | 0 |
  | Who may remove, switch or mark a pole | `anyone` (or `placer_and_operators`) |
  | Tethers must be crafted (`tethersMustBeCrafted`); if not, poles that are only drawn can be placed | yes, but no effect without the second jar (section 14) |

  In a player's own world, also when opened to LAN, there is no such file: the rules are the host's own settings
  (link distance and "Tethers must be crafted" from the settings screen, no limit, anyone may remove), and a change
  there takes effect at once. Who may remove is a server setting by Aidan's decision.
- **Commands.** `/tethercrumbs count`, `clear <radius>`, `clear all [dimension]`, `relink <radius>` and `reload` for operators and the
  console (each answers in one line, with English text for a console or a client without the mod);
  `/tethercrumbs upload` for every player with the mod.
- **Tethers from before.** A player's own world takes over the local files of that save once, the first time a
  dimension has no saved set, and renames the old file. On a server, `/tethercrumbs upload` adds the player's local
  set of that server and dimension to the shared one (at most 5,000 poles at a time, only after the player gives the
  command, and only with free placing): a pole that would stand too close to one already there, or in its cell, is
  taken to be that pole, so doing it twice adds nothing; whether blocks are in the way of the links is not tested again.
- **Protocol** (version 3; version 2 added placing on a face, marks and the link changes, version 3 the kinds of
  pole, free placing and refusals for crafted tethers; Fabric's play payloads, which reach a receiver on the server
  thread). `tethercrumbs:hello`
  keeps its name and beginning for ever and carries the version and the rules; every other name contains the
  version, so two versions never misread each other: a client told another version shows no tethers and says so.
  To the client: `set` (whole dimension), `pole_placed` (id, position, kind, anchor, owner, links, other links removed
  and added), `pole_removed` (with the same), `anchor_switched`, `pole_marked`, `refused`, `upload_wanted`. To the
  server: `place`, `place_at`, `remove`, `switch_anchor`, `mark`, `upload`. The
  set may be larger than one packet of the game; Fabric splits and rejoins it.
- After `clear`, `relink` and `upload` the whole set is sent again instead of single changes.
- **With the second jar** poles can be blocks, which come and go by the game's own ways; section 14 says how the set
  follows them and what of the above is different for them.

Checked on a real dedicated server (Fabric 26.4, offline mode, the mods of Aidan's server beside it) by scripted
clients: one player through placing, removing, a refusal, the Nether, rejoining and a server restart; two players
seeing each other's changes and the remove rule; a client without the mod. Not seen yet: online-mode accounts, two
people playing by hand, a LAN guest, a client and server of different versions, dying into another dimension.

Custom packets exist only between a client and a server that both have the mod.

## 10. Pole light

Through LambDynamicLights' API (no second lighting engine), from a `lambdynlights:initializer` entrypoint.
Optional: without LambDynamicLights the mod runs and the five light settings are greyed out.

- At most 64 lights, those nearest the player within 48 blocks, of poles and of lines together. Which ones is worked out
  every 5 ticks and at once when tethers or settings change, from the model's spatial query; only the differences are
  passed on.
- **Lines** (Aidan's request; off by default): each has `ceil(length / 8) - 1` lights that do not move, at equal
  distances on the straight line between the two heads, so one in the middle of a 16-block link and none on a link of
  8 or less. Asked about are the lines of the 64 poles nearest the player, not the whole set. They are treated as the
  lights of poles in everything below; at the same distance a pole comes first. A line can be lit while poles are not.
- **Only where it can show.** A pole or a point of a line is a light only while the world's own light there (the
  greater of block light and the sky's light at this hour and weather, `getMaxLocalRawBrightness`, which does not
  include dynamic lights) is less than its own brightness. By day on the surface no pole is a light. The cost of this
  choice: a pole in daylight at a cave's mouth does not light the dark behind it.
- **One at a time.** Each light that goes on or off makes the game mesh the 8 chunk sections around it again, on its
  builder threads: about 40 ms of their time each, by far the largest thing this mod costs. So at most one light
  goes on or off per update, four a second, nearest first on, farthest first off; a light within 16 blocks of the
  player goes before everything else; a change of settings applies at once. Measured walking through dense rows of
  poles, builder time with light on less off: +240 ms a second before, nothing by day and about +140 at night
  after. A single trail at night is unchanged (about +50): it never switched more than four a second. Underground is
  as night. LambDynamicLights has no cheaper kind of light for sources that do not move.
- One `DynamicLightBehavior` per light, at the pole's head or the point of the line. Light falls off by about 1.94
  levels per block, so the default brightness of 14, for poles and anchors, reaches about 7 blocks. It passes
  through walls, like LambDynamicLights' own lights.
- LambDynamicLights redraws the world around a new light only if it is that light's turn in the tick it was added,
  and lights behind the camera get few turns, so each behaviour reports "changed" once.
- Changing dimension or leaving the world removes all of them.
- A server with the mod can forbid it (section 9).
- Where tethers must be crafted there is none of it, from poles or lines (section 14).

Seen in the game at night, with a brightness of 8 for poles and 12 for anchors: a soft pool of light around each pole,
modest but clear next to the same view with light off.

## 11. Settings screen

Mod Menu's `modmenu` entrypoint opens a screen built with YetAnotherConfigLib (four of Aidan's mods already
require it; Cloth Config is required by one). Both are optional at runtime: without them the file
`config/tethercrumbs.json` is the way to change settings. Every value is clamped on load, so a hand-edited file
cannot break the game. Changes take effect on save, without a restart: values in the per-frame uniform block apply
at once, values baked into meshes (droop, pole colours, draw distance) re-mesh the cells in range.

**Defaults** are Aidan's choice after his first play test. Five depend on whether the second jar is there, on without it and
off with it: the four ways to place or remove (section 2) and "Poles cast light". A value in the file always counts, and the
file has all of them once anything was saved, so a player who goes from one jar to the other keeps what they had. The arrows
in the screen go back to the defaults of the jar that is there.

| Group | Settings |
| --- | --- |
| Tethers | Link distance (8 to 48, default 16), draw distance (64 to 512, default 256), tethers must be crafted (default on, greyed out without the second jar), keys place and remove tethers, click a pole to remove it, right-click with a pickaxe places a tether (all three on, or off with the second jar) |
| Look | Style (Glow, Rope, Chain; default Rope), tether colour, anchor colour, ribbon width (0.04 to 0.30 block, default 0.10), droop (0 to 8%, default 5%) |
| Waves | On/off, animation (Auto, Dimming, Wiggle, Both), speed (0.5 to 16 blocks/s, default 1.5), spacing (4 to 40 blocks, default 10), depth (5 to 80%, default 30%), wiggle height (2 to 30 cm, default 10), wiggle length (0.5 to 6 links, default 1.25) |
| On screen | Spool on/off, corner, offsets, size (50 to 300%); ribbon to the player on/off; hint when looking at a pole; inventory button (on, or off with the second jar) |
| Light | Poles cast light (on, or off with the second jar), pole brightness (default 14), anchor brightness (default 14); lines cast light (default off), line brightness (default 8). All greyed out where tethers must be crafted |

Changing the link distance affects new poles only. The wave pattern does not jump when speed or spacing change:
its phase is advanced frame by frame.

## 12. Toolchain and layout

- Minecraft 26.x is unobfuscated: no mappings, plugin `net.fabricmc.fabric-loom` 1.20.2, Gradle 9.9.4 (wrapper),
  JDK 25 (Temurin, pinned in `mise.toml`), Fabric Loader 0.20.1, Fabric API 0.169.5+26.4.1.
- Compile-only against Mod Menu 22.0.0-rc.3, YACL 3.9.12+26.4 and the LambDynamicLights API 4.14.1+26.4.
- One mixin, client only: `MinecraftMixin`, for the click with a pickaxe (section 2). No access widener.
- Fabric API hooks in use on the server: play networking, server lifecycle and connection events, the level-change
  event, commands.
- The second jar has no mixin either. It uses the chunk load event and the creative tab event besides, and the game's
  own methods of a block (section 14).
- Fabric API hooks in use on the client: level render events, HUD element registry, key mappings, client commands, client tick
  and lifecycle events, screen events, and the client pre-attack callback (which cancels the attack for the click
  that removes a pole; it reports new presses separately from a held button).
- **Source sets:** `src/main` is what a server loads (`core`, `io`, `world`, `config`, `network`, `server` and the
  `main` entrypoint) and may not refer to a client class, which Loom's split source sets enforce at compile time and
  a unit test checks in the class files; `src/client` is everything else. The mod's environment is `*`.
- **Two projects:** the root project is the first jar; the subproject `crafted/` is the second (section 14). It is
  compiled against the root's jar and nests that jar with Loom's `include`. Its package is
  `com.aidandevelops.tethercrumbs.crafted`, all of it in `src/main`. `./gradlew build` builds and tests both.
  The nested copy differs from the first jar in one file, `fabric.mod.json` (section 14), and is made by the root's task
  `nestedJar`; a test compares the two.
- **Packages:** `core` is the tether model (poles, links, the connection rule, path distances) with no Minecraft
  imports, unit-tested with JUnit (`./gradlew test`); `io` is the NBT format and the files; `render` is the
  drawing; `client` is the tether set of the current dimension, keys, the command, the connection check, the
  spool and which poles are lit; `mixin` is the one mixin; `dev` is the self-test scaffolding; `compat` the optional
  integrations (Mod Menu, YACL, LambDynamicLights), each in the one class that touches it.
- **Testing in the game:** `tools/launch_test.py` starts 26.4 in a throwaway game folder beside a copy of the real
  mod set; `-Dtethercrumbs.selftest=<mode>` makes the game run a scripted check, save screenshots and quit.
- Implementation is done by subagents from briefs; the design and the review of what comes back stay with the
  main session (Aidan's instruction).

## 13. Build order

1. Skeleton that builds, loads beside the real mod set and shows in Mod Menu. **Done.**
2. Look test: the ribbon, waves and poles drawn from cached meshes with the mod's own shaders, on hard-coded
   tethers, with screenshots for Aidan and a frame-time benchmark. **Done.**
3. The model: poles, links, the connection rule, path distances, files; unit-tested. **Done.**
4. Playable client: keys, placing and removing, cell meshes driven by the model, the spool, the ribbon to the
   player, saving per world. **Done**, checked by the scripted `play` and `play-verify` self-tests on Vulkan. Not
   yet done by hand or at all: real key presses, a multiplayer server, OpenGL with the model-driven meshes.
5. Settings screen. **Done**; every option was set through the screen's own save path and seen to take effect,
   but nobody has used it with a mouse yet.
6. Pole light. **Done**, seen at night with LambDynamicLights in its "fancy" mode only.
6a. Aidan's interaction round: hint when looking at a pole, `J` or a click removes it, inventory button for an
   anchor. **Done**, checked by the `play` self-test through the game's own key and click handling; no physical
   key or mouse press yet.
6b. Styles: Rope and Chain beside Glow. **Done**, seen in stills by day, by night, by a torch and in a dark room;
   not yet in motion or under water.
6c. The sway as a second wave animation. **Done** in its third form; stills and offline animations made from the
   shader's own text agree with the formula. Aidan judges the motion in the game.
6d. The ribbon to the player ends on the nearest line; wave animation Both. **Done**; `ribbon` self-test.
6e. Placing on the face looked at, marks, and the linking rule (sections 2 and 3a). **Built**, checked by the
   `mounts`, `marks` and `links` self-tests in single player; version 2 of the protocol has not met a dedicated
   server.
7. Server side. **Done**: one shared set per dimension in the world save, rules, commands, upload and import of
   older local tethers; checked by scripted clients on a throwaway dedicated server (section 9).
8. Install into `instances/fabric-26.4/mods`. **Done** on 2026-12-23 with Aidan's go-ahead; the file there is
   replaced with each reviewed build. Still to do: Aidan removes Footsteps Trail once he is happy with the
   tethers.

## 14. Blocks and crafting

Status (2026-12-26): both jars are built on the branch `crafted` and unit-tested. Aidan has tried the second once in the
game; it has had no scripted run and has not been on a server (step 4 of the build order below).

Aidan wants a version in which tethers are crafted and are real blocks, and keeps the version that is only drawn.

### Two jars from one code base

- **Tether Crumbs (Client Only)**: the mod as it is, id `tethercrumbs`. Nothing real is placed. It runs on any
  server; put on a server too, it only shares the tethers between the players who have it.
- **Tether Crumbs**: a second, small jar, id `tethercrumbs_crafted`, built from the subproject `crafted/`, with the
  first jar inside it (jar-in-jar), so that everyone installs one file. It adds the blocks, items and recipes. Client
  and server both need it. This is the one Aidan expects people to take, hence the plain name.
- **Why a jar and not a setting.** Blocks and items are registered when the game starts and must be the same on
  both sides. A server that has them refuses every client that does not: Fabric's registry sync disconnects a client
  that cannot take the registry packet ("This server requires Fabric Loader and Fabric API installed on your
  client", `RegistrySyncManager.configureClient`, read in fabric-registry-sync-v0 8.1.15 for 26.4). So a mod that
  always registered them could no longer sit on a server unnoticed by players without it, and a setting would have
  to match on both sides and need a restart. A jar that is there or not says the same thing in the way launchers,
  mod lists and the sites' dependencies understand.
- **Why not two mods with a shared library.** The model, the linking rule, the protocol, the drawing and the spool
  are the same. Two mod ids would be two protocols and two save formats.
- Both jars have the same version and protocol number and are released together; the second requires exactly the
  version of the first that is inside it. Each has its own page on Modrinth and CurseForge, and the pages link to
  each other. Blocks and items are in the namespace `tethercrumbs`.
- **One entry in Mod Menu.** The copy of the first jar inside the second names the second as its parent and is a library. Mod
  Menu (22.0.0-rc.3) by default hides a library without a settings screen, and folds it under its parent when set to show
  libraries. The first jar provides the settings screen for the second's id then, and none for its own. The jar as
  published by itself cannot carry these words: for a parent that is not installed Mod Menu makes up an entry.

### Kinds of pole

Every pole has a **kind**: drawn only (0), a tether block (1) or a torch tether block (2). It is stored (format 4,
left out when every pole is drawn only), sent with the set and with `pole_placed`, and decides how the pole is drawn
(one of a kind that is a block by the game, without the second jar by the mod, where a torch tether has a lit tip in
every style). The model and everything after it treat all kinds alike: links, path distances, waves, the spool.

A world with the second jar can hold drawn poles too: those from before, and new ones where the rule **free
placing** allows them. The rule is always on without the second jar. With it, it is off by default: on a dedicated
server a line in `tethercrumbs-server.json`, in a player's own world a setting ("Tethers must be crafted", on by
default). So there are not two modes in the code, only two kinds of pole and one rule.

If the second jar is taken away, its poles stay in the set and are treated as drawn ones, on the server and on the
client (`BlockPoles` decides that in one place there).

### Positions are on the block grid

In both jars a new pole takes one block cell and a mount: on a floor its base is the middle of the cell's bottom,
on a ceiling the middle of its top, on a wall the middle of the cell's side against the wall. Aidan decided to drop
the placing to a sixteenth (half-height on a slab, set back on a pane or fence) in both, as long as the spool stays
right. `PolePosition` keeps its fields, so poles from before stay where they are and no file changes for this.

- **At the feet:** the cell whose bottom is nearest the floor under the player (floor heights from `y - 0.5`,
  exclusive, to `y + 0.5` give cell `y`). A drawn pole on a bottom slab or a carpet stands in that block's cell,
  sunk into it; on a dirt path it is a sixteenth above.
- **On a face (Shift):** the cell next to the face, mounted by the face. On a partial block the pole stands off it.
- **One pole a cell,** and no base within half a block of another (was one block: a floor pole and a wall pole in
  neighbouring cells can be 0.71 apart). A block that is there always gets its pole: a drawn pole nearer than that, or
  any pole in its cell, is removed for it.
- **The spool** asks about the position the same function gives, so it stays right by construction.
- **A block pole goes where a torch goes:** the cell must be replaceable and the block behind the mount must hold
  it (centre support for a floor or ceiling, a sturdy face for a wall). Where it cannot, placing is refused; when
  the support goes, it drops as an item. A tether can stand in water (waterlogged); a torch tether cannot and is
  washed away like a torch.

### The blocks and items

| Thing | Recipe | Notes |
| --- | --- | --- |
| `tethercrumbs:tether` | iron nugget over stick, makes 4 | no light |
| `tethercrumbs:torch_tether` | coal or charcoal over iron nugget over stick, makes 4 | block light 14 |
| `tethercrumbs:anchor_tether` | one tether alone, makes 1, and the reverse | an item only: the tether block as an anchor |
| `tethercrumbs:torch_anchor_tether` | one torch tether alone, makes 1, and the reverse | the same for the torch tether |
| `tethercrumbs:line_light` | none, no item | invisible, like air; block light 10 |

- A pole block has no collision, breaks at once, drops itself, is destroyed by a piston, and has an outline half a
  block wide along the whole cell. Its state holds the mount (six values), `anchor` and, for the tether, waterlogged.
- **The game draws it,** from a box model for each of the four combinations of torch and anchor, those with a torch
  without shading, like the vanilla torch: a post two sixteenths thick with an iron band at 13 to 15 sixteenths, where
  the lines are tied (13.76), and for an anchor a mast up to 1.32 blocks with a wider golden band. The heights are
  those of the drawn poles, so looking at a pole, lines and links need nothing new; a unit test compares them. That is
  why coal and flame are 2.88 sixteenths tall and not 3. The mod still draws the lines and the mark, which is fitted
  to this post. Giving up the Style setting and the anchor colour for these poles is Aidan's decision. It also
  means that they are seen only as far as the game draws chunks, while their lines go on to the draw distance.
- **Items are flat pictures** like the vanilla torch's. All pictures are placeholders made by
  `tools/make_placeholder_textures.py` out of the game's torch, iron and coal; Aidan paints the final ones himself.
- **Anchors as items** (Aidan's decision): one tether alone in the grid becomes an anchor and back. The block has one
  item that stands for it, the plain one; picking a block and its drop go by its `anchor`. `K` on a pole that stands
  stays and is free, as are marks, which live in the set only.

### The blocks are the truth, the set is the index

For kinds 1 and 2 the block decides whether the pole exists and whether it is an anchor. The set follows it and still
decides the links.

- **Block added** (any way: the item, a command, a dispenser later): the block's own hook, `onPlace`, tells
  `TetherServer`, which places the pole in the set with that kind and tells the players. Who placed it comes from a
  placing context (`Placer`) that is set around the call that puts the block there. The game calls `onPlace` for every
  change of the block's state: one of only the water in the cell is passed over, one of `anchor` switches the pole in
  the set and keeps its links and mark, and a block that was turned is a new pole.
- **Anchor switched by key:** the server has the block changed (`PoleBodies.setAnchor`), and the block's hook changes
  the set, so there is one way in for the key, `/setblock` and the rest.
- **Block gone** (broken, washed away, blown up, pushed, support removed, `/fill`): the hook
  `affectNeighborsAfterRemoval` removes the pole. `/setblock` and `/fill` call it only after the `onPlace` of the new
  block, so it does nothing if there is a pole block in the cell again: that one has replaced the pole already.
- **What the hooks do not see:** `/setblock`, `/fill` and `/clone` with `strict`, the source of `/clone ... move`,
  structure blocks and editors that ask the game for no side effects. The set follows when the chunk is loaded the
  next time; until then `J` on a pole left over answers that it is gone.
- **Chunk loaded:** poles of kinds 1 and 2 in the chunk without their block are removed, pole blocks without a pole
  are added, without an owner or a mark, and a pole that differs from its block in being an anchor follows the block.
  Blocks saved before they had `anchor` read as plain ones, so anchors from builds before 2026-12-26 are lost that
  way. Only sections whose palette has such a block are looked through. This covers what no hook sees: a crash between
  two saves, a restored region, an editor. It runs as a task of the server right after Fabric's chunk load event,
  because during the event the game does not hand the chunk out yet, and it never loads another chunk.
- **Placing by the item** is the only way that is on by default in this jar (section 2).
- **Placing by key,** where that is switched on. `J`, `K`, Shift with either, and the pickaxe click ask the server as
  before. Without free placing the server takes one tether from the player (the hands first, then the inventory in
  order; none in creative, where a plain tether is placed if none is carried) and sets the block. Any of the four
  items will do, and `J` or `K` decides whether it is an anchor, since the items turn into each other for free; with
  none left it refuses. It also refuses where the game would not let the player build (adventure mode, spawn
  protection, spectators: "not allowed") and where the block cannot be ("no room"). Using the item itself is the
  game's own placing, so tethers in the off hand work beside a pickaxe.
- **Removing.** A block pole is broken like a torch; the click that removes a drawn pole leaves block poles to the
  game. `J` on a block pole breaks it for the player, with its drop, or answers why not: it is gone, or the player may
  not break blocks there. "Who may remove" still governs drawn poles,
  anchors and marks; the limit per player counts drawn poles only.
- **Commands.** `clear` takes block poles out of the world without drops where the chunk is loaded; one in an
  unloaded chunk comes back with its chunk. `upload` adds drawn poles and needs free placing.
- The player sees their own block pole when the server's `pole_placed` arrives, as now.

### Real light

- A torch tether lights like a torch, so it keeps mobs from spawning.
- **No drawn light beside it.** Where the rule "tethers must be crafted" is in force, no pole or line gives light through
  LambDynamicLights (section 10), also not a drawn pole from before, and the five settings for it are greyed out and say
  why: an ordinary tether is to give no light (Aidan's decision). With free placing, and on a server without the mod, where
  only drawn poles exist, they work as in the first jar.
- **A line is lit when both its poles are torch tethers** (Aidan's decision). Along the straight line between the
  heads, `floor(length / 6)` points at equal distances get a `line_light` block, in the cell of the point if that
  is air, else the cell above, else none. At level 10 and at most 6 apart the ground stays above light 0, where
  mobs spawn, for about 6 blocks to either side.
- **Derived, like the links.** The wanted cells follow from the two heads alone. When links or kinds change, the server
  works out the wanted cells before and after around the change and sets only the difference; a cell that another lit
  line wants stays. The lines asked are those of torch tethers within the link distance and 5 blocks of an end of a
  line that went: two points that want the same cell can be 2.5 blocks apart. Unloaded chunks are left alone and put
  right when they load, in the same pass as the poles. A `line_light` nobody wants is removed there too.
- Cost: every changed light is a real block change, as a torch is. It is sent to the players and to the light engine,
  but no neighbour is told, so an observer does not react.
- A block, a piston or water that takes the cell of a light puts it out, an explosion does not. It comes back when the
  chunk is loaded the next time or the line is made anew.

### Light in the client-only jar

A setting "Lines cast light" (off by default) and "Line brightness" (default 8), through LambDynamicLights as for
poles (section 10). Aidan wants it light: a few sources that do not move, at a constant spacing: every link has
`ceil(length / 8) - 1` of them at equal distances (one in the middle of a 16-block link, none on a link of 8 or
less). They share the 64 lights and the one-switch-per-update pacing with the poles, nearest first. The setting for
poles does not govern them, but a server that forbids light from poles forbids theirs too.

### Rules and protocol

Protocol 3: `hello` carries free placing; the set and `pole_placed` carry kinds; new refusals for "no tethers left",
"no room here" and "not allowed here". Whether poles may cast drawn light (section 10) stays the server owner's
choice, with the same default in both jars. The first jar holds a small seam, `PoleBodies`, that the second fills in:
place a block pole for a player, break one, make one an anchor or not, and hear about changes to links and kinds.
Nothing in the first jar refers to a block or item of the second.

### Build order

1. **Done.** First jar, shared and server code: grid positions and the spacing rule, kinds, format 4, protocol 3,
   the free placing rule, the seam. Unit tests.
2. **Done.** First jar, client: torch tip, hint text for block poles, the click leaves block poles alone, line light
   and its settings, the setting "Tethers must be crafted". Unit tests; not seen in the game yet.
3. **Done.** Second jar: the Gradle subproject, blocks, items, recipes, hooks, the chunk pass, line lights. Unit tests,
   among them the data files read by the game's own readers; not seen in the game yet, nor run on a server.
4. In the game: scripted self-tests for both jars, a dedicated server with two clients. Needs Aidan's go-ahead,
   because it opens game windows.
5. Pages, texts and release steps for two projects (`RELEASING.md`, `publish/`). The pages themselves are Aidan's.

### Not settled

- haven's server runs the first jar, and players without the mod can join. With the second jar they could not.
- With the second jar's defaults a drawn pole (from before, or on a server without the mod) can only be removed by command
  until one of the settings for it is switched on.

## Open questions

See "Not settled" in section 14.
