# Tether Crumbs: technical guide

The full guide for people and coding agents working on this repository: installing, every control and setting, the
files, the server side, building and testing. `README.md` is the short front page; `DESIGN.md` is how it works and why;
`RELEASING.md` is how a build is published.

A Fabric mod for Minecraft Java 26.4. You drop tether poles as you go; poles that can see each other join
with a drooping line, and the lines show the way back to an **anchor** (a base, a portal, a mine entrance). The idea is
Astroneer's tethers, used for finding the way home.

![Two tether poles joined by a rope in a mineshaft; the right one is an anchor](publish/images/tethers.png)

There are two jars, built from this one repository. Install one of them:

| Jar | Name in the game | What it is | Short guide |
| --- | --- | --- | --- |
| `tethercrumbs-crafted-<version>.jar` | Tether Crumbs | Tethers are crafted and are real blocks. Server and all players need it | [Tether Crumbs](publish/README-crafted.md) |
| `tethercrumbs-<version>.jar` | Tether Crumbs (Client Side) | Tethers are only drawn, and free. Works on any server | [Tether Crumbs (Client Side)](publish/README-client.md) |

**The client-only jar** is purely visual: nothing is placed in the world. On its own the client works on any server:
nothing is sent to it, other players see nothing, and the tethers are kept on this computer, one set per server and
dimension. With the same jar on the server, everyone there who has the mod shares one set, kept in the world save (see
"Server"). This file describes that jar; what the other adds and changes is under "Tethers to craft".

| Where to read | For |
| --- | --- |
| This file | Installing, using, the settings, building and testing |
| `README.md` | The short front page, with links to the two version guides |
| `DESIGN.md` | How it works and why: the rules, the drawing, the file format, costs, the server side, open questions |

## Requirements and installing

- Minecraft Java **26.4** with Fabric Loader 0.20.1 or newer and Fabric API. Other game versions are refused.
- Optional: **Mod Menu** and **YetAnotherConfigLib** for the settings screen, **LambDynamicLights** for light from the
  poles and lines. Without them the rest works the same, and the settings are changed in the config file.

Put one of the two jars (see "Build" for where they are) into the `mods` folder of the game folder of a Fabric 26.4
profile. On Aidan's Mac that is
`~/Library/Application Support/minecraft/instances/fabric-26.4/mods`. The version number does not change between
builds yet, so a jar is identified by the commit it was built from.

## Using it

| Default | What it does |
| --- | --- |
| `J` | Place a tether where you stand; while looking at a pole, remove it |
| `K` | Place an anchor; while looking at a pole, switch it between tether and anchor |
| Shift + `J` | Place a tether on the block you look at: on its top, on a side or, hanging down, on its underside |
| Shift + `K` | The same with an anchor |
| `U` | While looking at a pole, open the menu of colors to mark it with; `U` again picks the last color used |
| Shift + `U` | While looking at a pole, mark it with the last color at once, or take that mark away again |
| Right click with a pickaxe in the hand | While the spool shows a line, place a tether where you stand, if the click does nothing else; with Shift held, on the block you look at, before anything else |
| Left click on a pole | Remove it, and leave what is behind it alone; holding the button to mine never removes one |
| Anchor icon in the inventory | Place an anchor where you stand |
| `/tethercrumbs clear <radius>` | Remove all tethers within so many blocks, and link what is left around them; repeat within 10 seconds to confirm |
| `/tethercrumbs clear all` | Remove all tethers of this dimension; repeat within 10 seconds to confirm |
| `/tethercrumbs relink <radius>` | Choose the links anew among the tethers within so many blocks |

In single-player and on a server with the mod, `/tethercrumbs` is the server's command instead (see "Server"), which
does not ask for confirmation.

The keys are in the "Tether Crumbs" category of the Controls screen; the clicks are whatever the game's own attack and
use keys are.

Settings switch each of these ways off: "Keys place and remove tethers", "Click a pole to remove it", "Right-click with a
pickaxe places a tether" and "Inventory button". All are on with this jar and off in the one with tethers to craft. With the
first one off, `J` does nothing and `K` only switches the pole you look at between tether and anchor; `U` always works. What is
off is not named in the hint under the crosshair either.

**With a pickaxe.** Without Shift the right click places a tether only if it does nothing else: a chest opens, and a torch
in the other hand is placed, as usual. With Shift held and a block in reach the tether comes first, also before the
other hand: no torch is placed. While you are mining a block the game gives the right click to nothing, so it places
a tether then too, whatever the other hand holds. It never removes a pole, and holding the button places no more than
the one of the press.

**Poles and links.** A line never passes through a block. A pole cannot be placed within half a block of another. If you
are connected to a pole when you place one, the new pole links to it. A pole stands on the ground under you, up to 4
blocks down if you are in the air.

Two poles are linked when they are within the link distance (16 blocks), have a clear line to each other, and no third
pole is between them: one that both have a clear line to and that is nearer to each of them than they are to each
other. Between equally long lines, where the poles stand decides. So poles in a row form a line, there are
no triangles, a pole placed between two linked poles takes their link over, whatever can be connected is, and it does
not matter in which order the poles were placed. Only the links around a pole change when it is placed or removed.
`/tethercrumbs clear <radius>` decides anew about all links within the link distance of what it removed.

The spool tests the 8 nearest poles for a clear line. While it shows a connection, a pole placed now links. When it
shows none, a pole can still link if more than 8 poles are in range and the first one in sight comes after those 8.

In a crowd the work is bounded: a pole that is placed or removed changes links only among the 48 nearest, and tests at
most 256 lines. A link that is missing after that comes with `/tethercrumbs relink`.

A change of the link distance leaves the links that stand as they are, also those that are now too long;
`/tethercrumbs relink <radius>` decides anew about the links of all poles within so many blocks of you (up to 256), as
far as the chunks are loaded. A linked pair counts as having a clear line, so a wall built through a line does not cut it.

**On walls and ceilings.** With Shift held, `J` and `K` place a pole on the side of the block under the crosshair, as
far as you can reach blocks, and never remove or switch one. The pole stands straight out from that side, in the
middle of the block next to it. Beside a slab, stairs, a pane or a fence it stands there too, a little off what it is
fixed to. A pole dropped at your feet stands on the block grid as well, so on a slab it is sunk in. One block has room for one pole;
plants, torches and water are looked through. Its line starts at its head, so a wall that hides the head hides the
pole. A pole stays where it is when the block behind it goes. It is the Shift keys that count, whatever sneaking is
bound to; while they are bound to sneaking you sneak too, and if the game's Sneak setting is "Toggle", each press
switches it.

**Marks.** A pole can carry a mark in one of the game's 16 dye colors, to tell others something about the place,
such as "mined out"; what a color means is up to you. It is a band tied around the middle of the post with two ends
hanging down, and an anchor shows it below its own color. In the menu, a white frame shows the color the pole has and a
white dot the last one used, which `U` chooses. A click on a color marks the pole, "No mark" takes it away, and `Esc` changes
nothing. The mark is no part of what counts as looking at a pole. Marks change nothing about links and distances, are
seen by everyone who shares the tethers, and may be changed by whoever may remove the pole. A new pole has none.

**Anchors and waves.** Every line carries slow waves that run toward the nearest anchor, measured along the lines, so
following them leads back. They stand still while the game is paused or its ticks are frozen. A glowing line shows them as bands of dimming, a rope or a chain by swaying gently up and
down, in waves that travel along each line and go on in the next, while the line stays put at the poles; the setting
"Wave animation" gives any style either of the two, or both at once. Lines that reach no anchor are steady.

![An anchor: a pole with a golden top, here with a blue mark](publish/images/anchor.png)

**The spool.** While a pole is in reach, a small spool in the bottom right corner shows how much line is left before
you lose the connection to the nearest pole, and a line is drawn to you. It starts at the nearest point of the lines
that leave that pole, so it slides along beside you as you follow them, and at the pole itself if it has no lines or
they are out of your sight. Only the picture does this: what counts is still the distance to the pole and the sight of it.

The spool goes by the place where the next pole would stand: your feet or, while Shift is held, the block you look at if
it is within reach. With a crafted tether in either hand it is the block you look at without Shift, and while no block is
in reach the spool shows your feet and is greyed. The line to you always goes by where you stand.

| Picture | Spool | Meaning |
| --- | --- | --- |
| ![A full spool in the line's color](publish/images/spool-connected.png) | Full to a quarter left, in the line's color | Connected; the thread shrinks as you walk away |
| ![A red spool with little thread](publish/images/spool-low.png) | Red, a quarter or less left | About to break |
| ![A red spool whose line ends at a bar](publish/images/spool-blocked.png) | Red, with a bar across the line running off it | A pole is in reach but a wall is in the way |
| ![An empty red spool](publish/images/spool-empty.png) | Empty and red | Just lost the connection; with Shift held or a tether in the hand, no line reaches the place you look at |
| | Greyed | You hold a tether but look at no block within reach |
| | A small pole beside it, its band lit and the line running into it | The pole you just placed is linked; an anchor has its color and a tip |
| | A small pole beside it, gray and without a line | The pole you just placed is linked to nothing |
| | Not shown | No pole in reach |

The small pole goes after a second and a half.

**Looking at a pole.** You look at a pole when it is the first thing under the crosshair, within 6 blocks: a block or
a mob in front of it gets the click as usual. Grass, flowers, torches and other blocks you can walk through do not
hide it. A line of text under the crosshair then names the keys that do something to it, and
a second line the key for marking.

**The inventory icon.** While the inventory is open, survival or creative, a small anchor sits where the spool is
otherwise. Clicking it places an anchor where you stand and closes the inventory; its tooltip names the keys.

## Tethers to craft

With `tethercrumbs-crafted-<version>.jar` in the game and on the server:

| Item | Recipe, from top to bottom | Makes | Light |
| --- | --- | --- | --- |
| Tether | iron nugget, stick | 4 | none |
| Torch Tether | coal or charcoal, iron nugget, stick | 4 | as a torch |
| Anchor Tether | one Tether, alone in the grid | 1 | none |
| Torch Anchor Tether | one Torch Tether, alone in the grid | 1 | as a torch |

| Tether | Torch Tether | Tether to anchor | Anchor to tether |
| --- | --- | --- | --- |
| ![A stick under an iron nugget gives four tethers](publish/images/recipe-tether.png) | ![Coal over an iron nugget over a stick gives four torch tethers](publish/images/recipe-torch-tether.png) | ![A tether alone in the grid gives an anchor tether](publish/images/recipe-anchor-tether.png) | ![An anchor tether alone in the grid gives a tether](publish/images/recipe-anchor-tether-back.png) |

An anchor alone in the grid gives the plain one back. All four look like a torch that is taller and has an iron band;
an anchor has a wider golden band above that.

- They are placed like torches: on the ground, on a wall, and also under a ceiling, as a lantern. They drop when what
  holds them goes. A tether can stand in water; a torch tether is washed away.
- Using the item is the only way to place one unless you switch on others in the settings: the keys `J` and `K`, the
  click with a pickaxe and the inventory icon. Those place one that you carry: from the hands first, then from the
  inventory in its order. All four items count, and the key decides whether the pole is an anchor, not the item. In
  creative none is used up.
- An anchor item places the pole as an anchor. `K` while looking at a pole still makes it an anchor or a tether again,
  and `U` marks it; both are free.
- A pole is broken like a torch and drops the item of what it is at that moment.
- They are ordinary blocks with models: the Style setting and the anchor color do not change them, only their lines
  and marks, and they are seen as far as the chunks around them are drawn. Their lines are seen up to the draw
  distance.
- While a tether is in either hand, the spool shows what one placed on the block you look at would do.
- **A line between two torch tethers gives real light** along its length, from points at most 6 blocks apart, so mobs do
  not spawn beside it. Any other line gives none.
- Tethers that were only drawn stay. To place such ones too, for free, turn off "Tethers must be crafted", in your
  own world in the settings, on a server in its file, and switch on "Keys place and remove tethers"; then the keys place
  those, and the items the crafted ones. Drawn tethers can be removed only with that setting or "Click a pole to remove
  it" on, or by command.
- On a server without the mod nothing can be crafted, and tethers are drawn ones as with the other jar: there too the keys
  have to be switched on.
- While tethers must be crafted, poles and lines give no light through LambDynamicLights, and all settings of the Light tab
  are greyed out.
- Mod Menu shows one entry, Tether Crumbs, with the settings. The client-only mod inside it is a library, which Mod Menu
  hides unless it is set to show libraries.
- A player without this jar cannot join a server that has it.

Commands such as `/fill` with `strict`, structure blocks and world editors can put poles there or take them away without
the mod noticing. It does when the chunk is loaded the next time.

## Styles

The Style setting changes the look of lines and of poles that are only drawn. Rules, links and files are the same in
all three.

| Style | Pole | Anchor | Line |
| --- | --- | --- | --- |
| Glow | Dark post with a bright band | Mast with a bright tip | Glowing ribbon in the tether color |
| Rope (default) | Wooden stake with turns of rope | Taller, with a cloth in the anchor color | Twisted hemp rope |
| Chain | Iron rod with a collar | Collar and a ring on top in the anchor color | Chain links |

A mark is the same band in every style, as wide as the post needs. Glow shines the same in the dark, the mark too. Rope and Chain are lit by the world like blocks, with no minimum brightness
(Aidan's choice): in an unlit cave they are nearly black unless the poles cast light. After a torch is placed they take
a few seconds to follow.

## Changing the looks with a resource pack

All looks are PNG files that a resource pack can replace. In a pack a
file has the same path as here, under `assets/tethercrumbs/textures/`, and F3 + T loads a changed one.

In the jar with tethers to craft (`crafted/src/main/resources/assets/tethercrumbs/textures/`):

| File | Size | Shows |
| --- | --- | --- |
| `item/tether.png` | 16×16 | The item in the inventory and the hand |
| `item/torch_tether.png` | 16×16 | The same with coal and a flame |
| `item/anchor_tether.png` | 16×16 | The same with the golden band |
| `item/torch_anchor_tether.png` | 16×16 | The same with both |
| `block/tether.png` | 16×16 | The placed pole from the side, one pixel for each sixteenth of a block |
| `block/torch_tether.png` | 16×32 | The placed pole, with its foot at the bottom edge |
| `block/anchor_tether.png` | 16×32 | The same |
| `block/torch_anchor_tether.png` | 16×32 | The same |

The block's model shows only what is on the post (columns 8 and 9, counted from 1), the iron band (7 to 10) and the
golden band (6 to 11), the same on all four sides. To move or resize parts, a pack replaces `models/block/<name>.json`
as well. The pieces that fly off a pole when it breaks come from the same picture.

In both jars (`src/client/resources/assets/tethercrumbs/textures/`), one for each style:

| File | Size | Shows |
| --- | --- | --- |
| `line/rope.png` | 4×5 | The line, as wide as the picture and repeated along it from top to bottom. Transparent pixels are holes |
| `line/chain.png` | 3×8 | The same |
| `line/glow.png` | 32×32 | The same for the glowing line: black is the tether color and white is white, the more opaque the more solid |
| `pole/rope.png` | 32×32 | The parts of a pole that is only drawn, and of its mark |
| `pole/chain.png` | 32×32 | The same |
| `pole/glow.png` | 32×32 | The same |

- A picture for a line can have any size, as its pixels are square on the line: with 16 columns a rope has four times
  the detail.
- A picture for a pole can be larger in the same layout, such as 64×64. Each rectangle on it is what one part shows on
  each of its four sides; its top shows the first row and its underside the last. White rectangles get their color in
  the game: that of tethers, of anchors, or of the mark (the two at the top right). Which part is where is in
  `TetherStyle.java` and, for the mark and the torch, `PoleShape.java`.
- The spool's thread does not follow the picture of the line.

To paint one, open the file in a pixel editor that keeps transparency, save it under the same name and size, and
either put it into a pack or over the one in the repository and build again. The script overwrites all of them; with
`--only item/tether` it makes that one alone.

## Settings

The settings screen opens from Mod Menu. A few defaults differ between the two jars; what is saved in the settings file counts
in both. A change takes effect on saving, without a restart; the link distance
counts for poles placed from then on. In your own world it is the rule for everyone in it, also when it is open to LAN. On someone else's server with the mod it is the server's: greyed out, showing its value,
and so are "Poles cast light" and "Lines cast light" where the server does not allow it.

| Tab | Setting | Default | Range |
| --- | --- | --- | --- |
| Tethers | Link distance | 16 blocks | 8 to 48 |
| Tethers | Draw distance | 256 blocks | 64 to 512 |
| Tethers | Tethers must be crafted | on | needs the version with tethers to craft; without it placing is always free |
| Tethers | Keys place and remove tethers | on; off with tethers to craft | |
| Tethers | Click a pole to remove it | on; off with tethers to craft | only drawn poles; a block is broken like a torch |
| Tethers | Right-click with a pickaxe places a tether | on; off with tethers to craft | |
| Look | Style | Rope | Glow, Rope, Chain; for lines and drawn poles |
| Look | Tether color (Glow only) | `#28D7FF` | |
| Look | Anchor color | `#FFC02E` | drawn poles only |
| Look | Ribbon width | 0.10 block | 0.04 to 0.30; rope is 1.25 and chain 1.5 times this |
| Look | Droop | 5% of the length | 0 to 7% |
| Waves | Show waves | on | |
| Waves | Wave animation | Auto | Auto, Dimming, Wiggle, Both; Auto is Dimming for Glow and Wiggle for Rope and Chain |
| Waves | Wave speed | 1.5 blocks/s | 0.5 to 16; sets the tempo of the wiggle too, whose waves take 11.2 seconds each at 1.5 blocks/s |
| Waves | Wave spacing (Dimming and Both) | 10 blocks | 4 to 40 |
| Waves | Wave depth (Dimming and Both) | 30% | 5 to 80% |
| Waves | Wiggle height (Wiggle and Both) | 10 cm | 2 to 30, up and as much down, in the middle of a line; lines shorter than 12 blocks move less; a block is 100 cm |
| Waves | Wiggle length (Wiggle and Both) | 1.25 lines | 0.5 to 6: how many lines from pole to pole one wave spans, however long they are |
| On screen | Show spool | on | |
| On screen | Spool corner | bottom right | any corner |
| On screen | Spool distance from side, from top or bottom | 4 pixels each | 0 to 200 |
| On screen | Spool size | 100% | 50 to 300% |
| On screen | Ribbon to you | on | |
| On screen | Hint when looking at a pole | on | |
| On screen | Inventory button | on; off with tethers to craft | |
| Light | Poles cast light | on; off with tethers to craft | needs LambDynamicLights |
| Light | Pole brightness | level 14 | 1 to 15 |
| Light | Anchor brightness | level 14 | 1 to 15 |
| Light | Lines cast light | off | needs LambDynamicLights |
| Light | Line brightness | level 8 | 1 to 15 |

The settings and the last color used for marking are kept in `config/tethercrumbs.json` in the game folder, which can also be edited by hand while the game
is closed. Values out of range are brought into range, and a file that cannot be read gives the defaults.

This light is only for the eye: mobs spawn as if it were not there. Only the 64 poles nearest you within 48 blocks
give light, and only where the world itself is darker than they are: on open ground they go on at dusk and off at
dawn, the nearest ones first on and last off, at most four a second. Lines can give light as well, from fixed points
at most 8 blocks apart; a line of 8 blocks or less has none. These points count toward the 64.

## Where the tethers are kept

In single-player and on a server with the mod, in the world save:
`<save>/dimensions/<namespace>/<dimension>/data/tethercrumbs/tethers.dat`. The game writes it together with the rest of
the world, and a copy of the save has its tethers. A file that cannot be read is moved aside as `.unreadable`.

On a server without the mod, in `<game folder>/tethercrumbs/multiplayer/<server address>/<dimension>.dat`: one file per
dimension, so the Overworld, the Nether, the End and each world of a multi-world server have their own set. The previous
file is kept beside it as `.bak`, and a file that cannot be read is moved aside as `.unreadable` instead of being
overwritten. Changes are saved two seconds after the last one and on leaving. To move tethers to another computer, copy
the `tethercrumbs` folder.

Known limit: a proxy network that puts several servers behind one address, each with its own `minecraft:overworld`,
shares one set between them.

## Server

Put the same jar into the `mods` folder of a Fabric 26.4 server; Fabric API is the only other mod it needs. Players
need nothing: whoever has the mod sees and changes the shared tethers, and whoever has not is sent nothing. The
integrated server of a single-player world works the same way, except that its rules are the player's own settings.

At its start the server logs its rules and how many tethers each dimension has. A dedicated server has its
rules in `config/tethercrumbs-server.json`, written with the defaults at the first start. What it holds beside these keys is ignored:

| Key | Default | Range | What it does |
| --- | --- | --- | --- |
| `linkDistance` | 16 | 8 to 48 | How far apart, in blocks, two poles can be and still link |
| `polesCastLight` | true | | Whether clients may show light from the poles and lines |
| `tethersPerPlayer` | 0 | 0 or more | How many a player can have over all dimensions; 0 is no limit |
| `whoMayRemove` | `anyone` | or `placer_and_operators` | Who may remove a pole, switch it between tether and anchor, or mark it |
| `tethersMustBeCrafted` | true | | Whether placing takes a tether that was crafted. No effect with this jar alone, which has none to craft: placing is always free |

`/tethercrumbs reload` applies a changed file and tells the players. The commands are for operators (level 2), the
console and RCON, and the owner of a single-player world, except `upload`:

| Command | What it does |
| --- | --- |
| `/tethercrumbs count` | How many tethers each dimension has |
| `/tethercrumbs clear <radius>` | Remove those within so many blocks of whoever gives the command, and link what is left around them |
| `/tethercrumbs clear all [dimension]` | Remove all of a dimension, by default the one the command is given in |
| `/tethercrumbs relink <radius>` | Choose the links anew among those within 1 to 256 blocks, by the rules as they are now |
| `/tethercrumbs reload` | Read the rules again; dedicated servers only |
| `/tethercrumbs upload` | For every player: add the tethers this client kept for this server and dimension before the server had the mod, up to 5,000 at once. The local file stays |

A client and a server with versions of the mod that do not understand each other show no tethers; the client says so
when joining. Replace the jar on both sides together. A file of tethers in the format of another version cannot be read, and is moved
aside as `.unreadable`.

## Status

Everything above is built. The jar with tethers to craft was tried in the game by Aidan once and is checked by unit
tests and by scripted runs in single-player and on a dedicated Fabric 26.4 server, with one and with two players (the
`crafted` modes, and `server` with free placing, see "Test in the game"). Known fault: with that jar the game can crash
when the first pole in view since it was started is a single block, before any line is drawn (`StyleTextures.bind`, a
texture that was not yet chosen); it did in several scripted runs with two players, and in a try with the ribbon to the
player switched off. With it the click with a pickaxe, the inventory icon, the spool with a tether in the hand, the stop
of the waves in a paused game and the pictures of the items have not been seen in the game yet. The client-only jar was
checked by unit tests (`./gradlew test`, 406 tests for both), by scripted runs in the real game on the Vulkan backend
with Aidan's full mod set, and on a dedicated Fabric 26.4 server with one and with two players (see "Test in the game").
Not yet tried: the click with a pickaxe while a block is being mined, physical key and mouse presses, the OpenGL backend
with the current drawing, the styles in motion or under water, light from lines in the client-only jar, and a client and
server whose versions do not understand each other.

## Build

JDK 25 comes from mise (`mise.toml`); Gradle comes from the wrapper. The first build downloads Minecraft, Fabric and
the libraries into `~/.gradle` (about 600 MB).

```bash
mise exec -- ./gradlew build
```

This builds and tests both jars:

| Jar | Lands in | Built from |
| --- | --- | --- |
| Client only | `build/libs/tethercrumbs-<version>.jar` | the root project, `src/` |
| Tethers to craft | `crafted/build/libs/tethercrumbs-crafted-<version>.jar` | `crafted/`, with the first jar inside. That copy also has an entry for Mod Menu in its `fabric.mod.json`, from `build/nested/` |

`mise exec -- ./gradlew :build` builds the first alone. Both have the version from `gradle.properties`, and the second
accepts only the first of the same version. The versions of Minecraft, Fabric and the optional mods it is
compiled against are in `gradle.properties`; keep them in step with the installed jars. How a build is published on the
mod sites is in `RELEASING.md`.

## Layout

| Path | Holds |
| --- | --- |
| `src/main` | What a dedicated server loads too; nothing in it may refer to a client class |
| `src/main/java/.../core` | The tether model: poles, owners, marks, links, the connection rule, path distances. No Minecraft classes |
| `src/main/java/.../io` | The file format, the client's own files, and replacing a file safely |
| `src/main/java/.../config` | The server's rules, and what both settings files need |
| `src/main/java/.../network` | What client and server send each other |
| `src/main/java/.../world` | Lines of sight, where a pole stands and what it can be fixed to |
| `src/main/java/.../server` | The shared sets in the world save, the checking of requests, the server's command |
| `src/main/resources` | `fabric.mod.json` and the English texts |
| `src/client/java/.../render` | Drawing: cell meshes, pipelines, styles |
| `src/client/java/.../client` | Keys, clicks, the client's command, the spool, the hint, the inventory icon, the menu of marks, which poles and lines are lit, following a server |
| `src/client/java/.../mixin` | The one change to the game's own code |
| `src/client/java/.../compat` | Mod Menu, YetAnotherConfigLib and LambDynamicLights, each in the one class that touches it |
| `src/client/java/.../dev` | The scripted self-tests; they run only when asked for on the command line |
| `src/client/resources` | Shaders, the textures of lines and drawn poles, and the list of mixins |
| `src/test/java` | Unit tests |
| `crafted/src/main/java` | The second jar: blocks, items, placing and breaking, light of lines, checking loaded chunks |
| `crafted/src/main/resources` | Its `fabric.mod.json`, recipes, drops, models, textures and English names |
| `crafted/src/test/java` | Its unit tests |
| `tools/launch_test.py` | Starts the game for a self-test without the launcher (macOS, Apple Silicon) |
| `tools/make_placeholder_textures.py` | Makes the placeholder textures anew, over those that are there |
| `publish/` | The page text and the changelog for the mod sites |
| `RELEASING.md` | How to publish a release |
| `LICENSE` | The MIT license |

There is one mixin, on the client's `Minecraft` class: it offers the mod each use of the use key before the game
does anything with it, and tells it of a click that the game had no use for. Both are for placing a tether with a
pickaxe in the hand. There are no access wideners.

## Test in the game

`tools/launch_test.py <game folder>` starts Fabric 26.4 without the launcher, using the launcher's own Java,
libraries and assets, in a throwaway game folder: copy the jars from
`~/Library/Application Support/minecraft/instances/fabric-26.4/mods` and the built jar into `<game folder>/mods`
first. It prints the game's process id and writes the game's output to `<game folder>/stdout.log`. The access
token is a dummy, so it can join only servers in offline mode. Add `--quickPlaySingleplayer <save name>` to go straight
into a world in `<game folder>/saves`, or `--quickPlayMultiplayer <address>` to join a server, and `--player=<name>`
for another name than TetherDev.

With nobody at the keyboard, add `-Dtethercrumbs.selftest=config-screen`: the game opens the mod's settings screen
from the title screen, saves a screenshot of each tab to `<game folder>/screenshots`, clicks through the styles without
saving, and quits.

The next modes need `--quickPlaySingleplayer <save name>` with a throwaway copy of a save, which they change
(spectator mode, time, weather). `look` takes the same views in every style and saves them as
`screenshots/look-<view>-<style>.png`: a chain of test tethers on open ground, by day (twice, one second apart, to
compare the waves) and by night, then a levelled field with poles close up, a long row, the line to the player, a
torch at night and a dark room. For the wiggle it adds a line with links of 16, 9, 13 and 4 blocks and one between two anchors, and
takes each view at rest and then eight times over one wave: from the side, at a pole, along the line, and with
several lengths of the wave. It needs a save without tethers and the default settings, and leaves others.
`benchmark` logs frame times with no tethers, 2,000 in view and 100,000 in the dimension; for it, set
`enableVsync:false`, `maxFps:260` (no limit), `inactivityFpsLimit:"minimized"` and `pauseOnLostFocus:false` in the
game folder's `options.txt` and leave out the Dynamic FPS mod, which slows a window in the background.

`play` uses the mod as a player would, through the code behind the keys and the command: it levels a field, lays a
trail, walks out of range, goes behind a wall, switches and removes poles, visits the Nether and quits right after a
last change. On the way it presses the keys where the game's window hands them over, and the attack button and the
inventory icon the way the game's input handlers do, to check what a click on a pole does and does not do, the hint, and that the icon is in the spool's place
and on top of no other widget. It logs a `Self-test: PASS` or `FAIL` line for every check, and saves
`screenshots/play-*.png`. Start it on a save without tethers.
`mounts` lays the same trail, builds a wall with a roof, a slab, a glass pane and a pillar past its end, and places
poles on them with Shift held, through the game's own handler for key events. It checks where each came to stand,
which of them link, what is refused, by the client and by the server, and that `J` alone removes one from a wall. It
saves `screenshots/mounts-<view>-<style>.png` close up in every style. It too needs a save without tethers.
`links` places poles with `J` in the arrangements that decide whether the links look right: a cluster, a straight
run, two trails side by side, a grid, a pole in the middle of a link, one removed from a trail. It checks the links of
each and what `/tethercrumbs relink` and `clear <radius>` do to them, and saves `screenshots/links-*.png` from above. It needs a save without tethers and no
`config/tethercrumbs.json`.
`marks` lays the trail once more, places a tether and an anchor on the floor and on a wall and a tether on a ceiling, and
marks them with the menu, by real mouse events, and with Shift and `U`. It saves `screenshots/marks-menu*.png` and
`screenshots/marks-<view>-<style>.png`. It needs a save without tethers and no `config/tethercrumbs.json`.
`pickaxe` lays the trail and clicks the use key past its end, through the game's own key handling: with a pickaxe,
connected, behind a wall and out of range, with other things in the hand, with a torch in the other hand, with Shift
held at a wall that is in range while the player is not, on a crafting table, with the key held down on the way, and with the setting off. It checks which
clicks place a pole, what the spool shows for the place aimed at, and its sign for the pole just placed. It
saves `screenshots/pickaxe-*.png`. It needs a save without tethers and no `config/tethercrumbs.json`.
`crafted` tries the second jar: its recipes, placing with the item, the keys and commands, in survival and creative, what
is refused, what makes a block go and what that drops, water, the lights of a line, placing for free, and `clear all`. After
each it checks that the block and the pole of the set agree on kind, mount and anchor. It saves
`screenshots/crafted-*.png` and leaves four tethers standing. It needs `tethercrumbs-crafted-<version>.jar` in `mods`
instead of the first jar, a save without tethers and no `config/tethercrumbs.json`.
`play-verify`, started after `play`, `mounts`, `marks` or `crafted` on the same save, checks that the same tethers were
loaded from the save, and then clears them.

`ribbon` lays the same trail and watches where the ribbon to the player meets it: standing beside it at regular steps,
in every tick of a run past its poles, behind a corner, between two branches, and close up while the line sways. It
needs a save without tethers and the default settings, and leaves others.

`settings` lays the same trail, changes one setting after another, those of the wave animation in the settings screen,
by night for the light, and saves
`screenshots/settings-*.png` along with `PASS` and `FAIL` lines. It too needs a save without tethers.
It expects the default settings and leaves others, so delete `<game folder>/config/tethercrumbs.json` before and after.

`perf` measures what the mod costs, by the Java Flight Recorder: counts go to the log and recordings to `<game folder>/perf`.
`-Dtethercrumbs.perf=<stage>,...` picks from `unused`, `far`, `ordinary`, `torches`, `styles`, `heavy`, `server`, `keys`, `churn`, `lights` and `shaft`.
`stills` takes the same 277 pictures of poles and of the spool on every copy of a save, to compare two builds pixel by pixel.

The modes for a server need a throwaway one in offline mode, with the default rules. They log `Self-test: WAITING for
someone to ...` when something has to be done from its console, such as making the player an operator, changing a rule
or restarting it. One that cannot join says why in the log and quits. Give the server a fresh world whenever its jar changes.

| Mode | What it checks |
| --- | --- |
| `server-without-mod` | On a server without the mod the client keeps the tethers itself, as ever. Leaves a trail in the local file |
| `server` | After the mod was installed there: uploading that trail, every request, a refusal, the locked settings, the Nether, joining again, a restart, 70,000 tethers |
| `server-first-player`, `server-second-player` | Two games at once, each in a game folder of its own and with `-Dtethercrumbs.selftest.peer=<the other's folder>`: both have the same poles, ids and links after every change, and `placer_and_operators` holds. The second player must be called TetherB and not be an operator; start it when the first waits for it |
| `crafted-server` | The second jar in the game and on the server: what `crafted` checks but for the recipes, with the rule changed in the server's file, then joining again and a restart with four tethers and a lit line standing |
| `crafted-first-player`, `crafted-second-player` | The same in two games, started like the two above: both have the same poles and see the same blocks and lights after every change. Under `placer_and_operators` the second breaks the first's block poles, and may not switch them |
| `crafted-refused` | A game with only the first jar cannot join a server that has the second, and is told that the mods do not match |

`server-without-mod`, `server` and the two for two players also run with the second jar in the game, and on the server
where they need the mod there. The server's file must then have `"tethersMustBeCrafted": false` all the time, also where a test
asks for the default rules.

Every launch opens a game window. A build goes into the real `mods` folder only after it was reviewed.
