![Two tether poles joined by a rope in a mineshaft](images/tethers.png)

Tether Crumbs lets you leave a trail of tether poles to mark where you have been as you explore caves. Poles within line of sight of each other join into a line that allow you to find your wait back out.

This idea comes directly from Astroneer and the initial versions are basically a replication of the Astroneer tether mechanic.

## This version
[Client side]
This is the client side version of the mod. You can play with it on any server as long as you are ok making cave exploration easier without any material input.

Alternatively, there is a version of the mod that requires you to craft the tethers. It is available [here](PLACEHOLDER).

[Crafted version]
This version of the mod adds tethers as craftable items similar to torches. You will not be able to use it on servers that do not have Tether Crumbs installed.

Alternatively, there is a version of the mod that is client-side and allows you to use it on servers. However, in that version the tethers are not crafted which may be seen as a cheat.

## Tethers
<table>
<tr>
<td>

**Tether** poles connect to each other to guide your way back out of complex cave systems. **Anchors** are special tether poles that mark places you want to be able to find your way back to. Tethers wave subtly in the direction of the nearest anchor in the network. Tethers may also be marked with a colored flag to communicate things such as "mined out".

</td>
<td><img src="images/anchor.png" alt="An anchor tether with a blue mark" width="220"></td>
</tr>
</table>

Tethers only reach 16 blocks and cannot pass through walls. 

| Within range | Almost out of range | Out of range | Behind a wall |
| :---: | :---: | :---: | :---: |
| ![A spool with thread](images/spool-connected.png) | ![A red spool with little thread](images/spool-low.png) | ![An empty red spool](images/spool-empty.png) | ![A red spool whose line ends at a bar](images/spool-blocked.png) |

[Client side]
Place tether poles under you with `J` or by right clicking with only a pickaxe in your main hand. Hold shift while placing a tether to position it under your crosshair.

Integrates with LambDynamicLights to make tethers case client side light. This will not prevent mob spawning as it is client only.

If a server has Tether Crumbs installed, tethers will be shared between players. Otherwise they are local to only you.

[Crafted version]
Craft tethers using a stick and an iron nugget. Alternatively, to have the tether also cast light, craft with a stick, an iron nugget, and coal.

| Tether | Torch tether |
| :---: | :---: |
| ![Iron nugget over a stick gives four tethers](images/recipe-tether.png) | ![Coal over an iron nugget over a stick gives four torch tethers](images/recipe-torch-tether.png) |

Transform back and forth between a normal tether and an anchor by putting it alone in the crafting grid.

| Tether to anchor | Anchor to tether |
| :---: | :---: |
| ![A tether alone in the grid gives an anchor](images/recipe-anchor-tether.png) | ![An anchor alone in the grid gives a tether](images/recipe-anchor-tether-back.png) |

## Controls

[Client side]
| Default | Behavior |
| --- | --- |
| `J` | Place a tether where you stand. Removes a pole that you are looking at. |
| `K` | Place an anchor. Switches an existing pole between an anchor and normal tether. |
| Shift + `J` or `K` | Place on the block face you are looking at |
| `U` | While looking at a pole, choose a color to mark it with |
| Shift + `U` | Mark the pole with the last color used, or take that mark away |
| Left click on a pole | Remove the pole |
| Right-click with a pickaxe | Place a tether on the surface you are looking at. |

[Crafted version]
| Default | Behavior |
| --- | --- |
| `K` | Switches an existing pole between an anchor and normal tether. |
| `U` | While looking at a pole, choose a color to mark it with |
| Shift + `U` | Mark the pole with the last color used, or take that mark away |

## Integrations
[Client side]
- Client side light requires [LambDynamicLights](PLACEHOLDER)
[All]
- [Mod Menu](PLACEHOLDER) and [YetAnotherConfigLib](PLACEHOLDER) are required for the settings screen. Otherwise settings are in `config/tethercrumbs.json`.

## AI Usage Statement
The code for this mod is AI written. No art was generated using an AI, but the torch texture was copied into the new tether block using AI since I was not sure how to do it. This was a mod I had been wanting for a long time and I have been playing with it and tweaking it for while now so I am confident in its quality.