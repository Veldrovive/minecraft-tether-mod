# Tether Crumbs

A Fabric mod for Minecraft Java 26.4. You drop tether poles as you go; poles that can see each other join
with a drooping line, and the lines show the way back to an **anchor** (a base, a portal, a mine entrance). The idea is
Astroneer's tethers, used for finding the way home.

![Two tether poles joined by a rope in a mineshaft; the right one is an anchor](publish/images/tethers.png)

There are two versions, built from this one repository. Install one of them:

| Version | What it is | Guide |
| --- | --- | --- |
| Tether Crumbs | Tethers are crafted and are real blocks. The server and all players need it | [publish/README-crafted.md](publish/README-crafted.md) |
| Tether Crumbs (Client Only) | Tethers are only drawn, and free. Works on any server | [publish/README-client.md](publish/README-client.md) |

## Technical summary

- **Needs:** Minecraft Java 26.4, Fabric Loader 0.20.1 or newer and Fabric API. Mod Menu and YetAnotherConfigLib add
  the settings screen, and LambDynamicLights adds light in the client-only version; all three are optional.
- **Two jars from one code base:** `tethercrumbs-<version>.jar` is the client-only mod. `tethercrumbs-crafted-<version>.jar`
  adds the blocks, items and recipes and carries the first jar inside it.
- **Client only:** the tethers are drawn, not placed in the world, and kept on your computer. With the same jar on a
  server, everyone there who has the mod shares one set.
- **Looks are textures:** poles, lines and items are PNG files that a resource pack can replace.
- **Build:** `mise exec -- ./gradlew build` (JDK 25) builds and tests both jars, into `build/libs` and
  `crafted/build/libs`.

## More

| File | For |
| --- | --- |
| `AGENTS.md` | The full technical guide: every control and setting, files, the server side, building and testing |
| `DESIGN.md` | How it works and why |
| `RELEASING.md` | How a build is published on the mod sites |

## License

MIT, see `LICENSE`.
