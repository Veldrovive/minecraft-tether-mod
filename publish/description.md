Tether Crumbs lets you leave a trail of tether poles as you explore. Poles that can see each other join with a line, and slow waves on the lines run toward the nearest **anchor**, so following them always leads back to your base, your portal or the mine entrance. The idea comes from the tethers in Astroneer.

Nothing is placed in the world. Poles are not blocks or entities: they cannot be bumped into, broken by accident or pushed, and players without the mod see nothing.

## What it does

- **Tethers and anchors.** `J` drops a pole where you stand and `K` an anchor. With Shift held they go on the block face you look at instead: floors, walls and ceilings.
- **The way back.** Every line carries waves that travel toward the nearest anchor, measured along the lines. Lines that reach no anchor stay still.
- **A spool on screen.** While a pole is in reach, a small spool shows how much line is left before a new pole would no longer link. It turns red when the line is about to break and shows a bar when a wall is in the way. With Shift held it goes by the spot you are aiming at. For a moment after you place a pole it shows whether that pole joined the lines.
- **Placing while mining.** With a pickaxe in your hand and the spool showing, a right-click that does nothing else places a tether where you stand. Shift and right-click places it on the block you look at, before anything in your other hand is used.
- **Marks.** A pole can carry a band in any of the 16 dye colors, to tell others something about the place, such as "mined out".
- **Three styles.** Glow (a glowing ribbon), Rope and Chain. Colors, width, droop and the waves can all be changed.
- **Light.** With LambDynamicLights installed, poles and anchors light up dark places. This is for the eye only: mobs spawn as if the light were not there.
- **Shared on a server.** With the mod on a server too, everyone who has it sees and extends the same lines.

## Before you install

- **Needs** Minecraft Java 26.4, Fabric Loader 0.20.1 or newer and Fabric API.
- **On your own client only** it works on any server, vanilla ones too. Nothing is sent to the server, and the tethers are kept on your computer, one set per server and dimension.
- **On a server** it is optional. Put the same jar into the server's `mods` folder and the tethers are kept in the world save and shared. Players without the mod are sent nothing. The server sets the link distance, whether poles may give light, a limit per player and who may remove a pole.
- **Optional mods:** Mod Menu and YetAnotherConfigLib give the settings screen; without them the settings are in `config/tethercrumbs.json`. LambDynamicLights gives the light.
- It is built for very many poles: thousands in one world cost nothing where none of them is near you.

## Controls

| Default | What it does |
| --- | --- |
| `J` | Place a tether where you stand; while looking at a pole, remove it |
| `K` | Place an anchor; while looking at a pole, switch it between tether and anchor |
| Shift + `J` or `K` | Place on the block face you look at |
| `U` | While looking at a pole, choose a color to mark it with |
| Shift + `U` | Mark the pole with the last color used, or take that mark away |
| Left click on a pole | Remove it |
| Right-click with a pickaxe | Place a tether, while the spool shows |
| Anchor icon in the inventory | Place an anchor where you stand |
| `/tethercrumbs clear <radius>` or `clear all` | Remove many at once |

All keys can be changed in the "Tether Crumbs" category of the Controls screen, and each on-screen element can be switched off in the settings.

## How it was made

All of this mod's code was written by an AI coding agent (Claude), to the author's design and direction, and checked by unit tests and by scripted runs in the game. The icon is a placeholder for now, a picture of the spool as that code draws it in the game; the screenshots on this page are the author's own.
