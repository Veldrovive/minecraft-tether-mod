# Releasing

How Tether Crumbs gets onto [Modrinth](https://modrinth.com) and [CurseForge](https://www.curseforge.com/minecraft).
The projects are made by hand; the files are uploaded by Gradle's `publishMods`, which only pretends to unless it is
told otherwise. The texts for the sites are in `publish/`.

## Once, before the first release

**The repo.** Make the GitHub repo public. Before that, look at the git history: old versions of `DESIGN.md` name
Aidan's own server and its hostname, and every commit carries his email address. None of it is a secret. Decide whether
it may be public, or publish from a fresh history.

**The icon.** A square PNG made by Aidan himself, a drawing or an in-game screenshot, at
`src/main/resources/assets/tethercrumbs/icon.png`, which `fabric.mod.json` names as the mod's icon.
The same image is the logo on both sites. CurseForge wants at least 400 × 400 pixels, and neither a blank square of one
color nor the game's own logo.

**The gallery.** His own in-game screenshots, for example:

- a line of poles leading to an anchor at night
- the three styles side by side
- the spool
- a marked pole
- poles on a cave wall

**Modrinth's rules on AI**, since August 2026:

- No image on the page may be made by AI.
- A project may not be "entirely or primarily" the output of generative AI.
- A project made with the help of AI must switch on "Contains AI-generated content" in its settings, on the Disclosures
  tab. Here that is for code and text.

All of this mod's code was written by an AI coding agent, to Aidan's design and direction, and the disclosure says
exactly that: the code is entirely written by a coding agent, and the page text was written with one. Aidan read the
rules on 2026-12-25 and judges the mod to be within them. Every image on the page (the gallery, anything in the
description) is his own work. See the [rules](https://modrinth.com/legal/rules) and the
[announcement](https://modrinth.com/news/article/ai-policy-and-disclosures/).

**The projects.** Create one on each site, by hand and in Aidan's own account:

| Field | Value |
| --- | --- |
| Name | `Tether Crumbs` |
| Summary | `Drop tether poles that link into a trail of lines leading back to your base. Works on any server; shared with everyone when the server has it too.` |
| Description | The text of `publish/README-client.md` (client-only page) or `publish/README-crafted.md` (crafted page), with the picture links changed to full addresses |
| License | MIT |
| Source | `https://github.com/Veldrovive/minecraft-tether-mod` |
| Issues | `https://github.com/Veldrovive/minecraft-tether-mod/issues` |
| Environment | Client required, server optional. On Modrinth this is "Client and server", "Optional on server" |
| Loader | Fabric |
| Minecraft | 26.4 |
| Categories on Modrinth | Utility, Adventure |
| Categories on CurseForge | Utility & QoL, Map and Information |
| Logo | The icon; CurseForge asks for it when the project is created |

Check the categories against the sites' lists when creating the projects.

Both sites review a new project by hand. Modrinth aims at two days, but says that it can take four weeks and sometimes
over two months. CurseForge reviews the project and each file; a new project goes to review when its first file is
uploaded, so its page has to be finished by then.

**The pages (2026-12-26).** Each site has two projects, which link to each other in their descriptions:

| Page | Jar | Modrinth | CurseForge |
| --- | --- | --- | --- |
| Tether Crumbs (`tether-crumbs`) | `tethercrumbs-crafted-<version>.jar` | `DBoYh4sh` | `1903860` |
| Tether Crumbs (Client Side) (`tether-crumbs-client-side`) | `tethercrumbs-<version>.jar` | `hbGxi1H8` | `1907006` |

The table of fields above is for the client-only page. The crafted page differs in its summary (`Craft tether poles,
much like torches, that link into a trail of lines leading back to your base. The server and every player need the
mod.`) and its environment (required on client and server), and LambDynamicLights is not among its optional mods.
`publishMods` uploads each jar to its own pages: the root project the client-side jar with `publish/changelog.md`,
the subproject `crafted` the crafted jar with `publish/changelog-crafted.md`. `./gradlew publishMods` does both,
`./gradlew :crafted:publishMods` or `./gradlew :publishMods` one of them. The pictures in the descriptions are loaded from this repository
on GitHub at a fixed commit, so they change only when the addresses in the descriptions are changed.

**The ids.** Put the ids of the two projects into `gradle.properties`: on Modrinth the one of eight letters and digits,
not the name in the address, on CurseForge the number. Add `"homepage"`, the address of the Modrinth page, to `contact`
in `fabric.mod.json`.

## Each release

1. Set `version` in `gradle.properties` to `<mod version>+<minecraft version>`, for example `1.0.0+26.4`. The name of
   the jar changes with it: remove the older jar from every `mods` folder it is in, and if a server's start script
   names the file, change the name there.
2. Write `publish/changelog.md` and `publish/changelog-crafted.md`.
3. Build with `mise exec -- ./gradlew build`. With that jar, run the self-tests of `AGENTS.md`, "Test in the game", and start
   the game once with Fabric API as the only other mod, in single-player and on a server.
4. Release the file those tests ran on. Note its checksum (`shasum build/libs/*.jar crafted/build/libs/*.jar`) and change nothing that goes into
   it afterwards. `publishMods` builds the jar again if something did change, and a build with another JDK or Loom may
   differ. For the same reason the self-tests (the `dev` package) stay in the jar; they do nothing unless asked for on
   the command line.
5. Do a dry run with `mise exec -- ./gradlew publishMods`. It uploads nothing and needs no token. It prints the name,
   version, changelog and dependencies for each site, and puts the file it would upload into
   `build/publishMods/publishModrinth` and `build/publishMods/publishCurseforge`, and the same under `crafted/build`. Compare the checksum. A site whose id
   is empty is left out without a word.
6. Publish with `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN` in the environment:

   ```bash
   mise exec -- ./gradlew publishMods -PpublishForReal=true
   ```

7. Commit, tag `v<version>`, push.

The tokens are never written into a file of this repo:

| Token | Made at | Scopes |
| --- | --- | --- |
| `MODRINTH_TOKEN` | <https://modrinth.com/settings/pats> | Create versions, Read versions, Write versions |
| `CURSEFORGE_TOKEN` | <https://authors.curseforge.com/#/settings/api-tokens> | None to choose, as far as its documentation says |
