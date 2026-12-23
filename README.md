# Ramiro 2.0 (Fabric, Minecraft 26.4.1, Loom 1.19.7)

**Status:** syntax-checked, math generator tested. NOT compiled against Minecraft or run in game.

## Build and install
`gradle compileJava compileClientJava`, then `gradle build` (JDK 25, Gradle 9.8.0),
or run the included GitHub Actions workflow. Server and every player need the same jar plus Fabric API.
**Upload:** put the *contents* of the project in a new, empty GitHub repository (under 100 files),
including `.github` and `ramiro-resourcepack.zip` (do not unzip it). If the build fails, download the
`build-log` artifact. To change the skin, replace the PNG inside that zip.

This source replaces the whole project: merge any local edits you made. Back up the world first.

## Role commands (operator level 2)
- Give: `/ramiro <player>`
- Remove: `/ramiro <player> clear` (removes books, extra health and flight)

## Controls
- Left click: main-hand book. Right click: off-hand book (main hand empty or a book, or sneaking), else main-hand book.
- `+`: menu; L/R puts a book in the main hand or off-hand.
- Flight: use the book to toggle; hold the sprint key to missile.
- Aiming at doors, chests and tables interacts normally unless you sneak.

## Resource pack SHA-1
Current pack: `05973c95a6f6e5233391be0202e4b66a5420bdb5`
- Windows: `certutil -hashfile ramiro-resourcepack.zip SHA1`
- PowerShell: `Get-FileHash ramiro-resourcepack.zip -Algorithm SHA1`
- Linux: `sha1sum ramiro-resourcepack.zip` / macOS: `shasum -a 1 ramiro-resourcepack.zip`
- What players download: `curl -L "YOUR_LINK" | sha1sum` (must match)

Set `resource-pack-sha1=<hash>` in `server.properties` and restart. Hash the exact file you upload:
a zip rebuilt by Gradle can have a different hash. The skin is
`assets/ramiro/textures/entity/ramiro_skin.png` inside the zip (`pack.mcmeta` stays at the zip root).

## Choices and limits
- Seismic Jump breaks the layer underfoot and one 2-5 blocks lower. Blocks with inventories and unbreakable blocks stay.
- Double food = half exhaustion (the vanilla bar is fixed at 20).
- Clouded vision is simulated (veil, soft blobs, nausea), not a blur shader. Flashes respect "Hide Lightning Flashes".
- Entity shadows are soft, round and sized per creature (needs "Entity Shadows" on). Disintegration leaves a shaped mark.
- Exams end on a correct answer or death. Creative/spectator players cannot be targeted.

## First run: check these
Ability books cannot be dropped or stored (try Q, shift-click into a chest, number keys, bundles);
lockdown; each ability with two clients; rejoin and death.
