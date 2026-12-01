# LandClaim 1.1 (Spigot / Bukkit 1.12.2)

## Build
Push this project to GitHub: the included workflow builds `LandClaim.jar` (Actions tab > Artifacts).
Or locally with Java 8+ and Maven: `mvn clean package` -> `target/LandClaim.jar`.
Put the jar in your server's `plugins/` folder and restart.

If you ran an older version, delete `plugins/LandClaim/config.yml` first so the new defaults are created.
Players the plugin already saw keep their old claim block total (use `/claim setblocks`).

## Claiming
1. Admin gives a shovel: `/claim shovel [player]`.
2. Right-click one corner: a diamond block appears there (only you see it).
3. Right-click the opposite corner: the claim is made and its border lights up (diamond corners,
   glowstone with 5 blocks between) for a few seconds. These are fake client-side blocks; the world never changes.
4. `/claim see` shows nearby borders again (yours: diamond/glowstone, others': gold/redstone). `/claim unsee` hides them.

Claims cost 1 claim block per square and cover every Y level.

## Permissions menu
`/claim perms <player>` opens a menu for the claim you stand in. Click an icon to switch that permission on (green) or off (red).
The bedrock icon switches every permission at once. `/claim perms` with no name sets the rules for everyone else.
`/claim perms copy <from> <to>` gives <to> the same permissions as <from> in that claim.
Permissions: Build, Containers, Doors & Buttons, Animals, Crops, Buckets, Item Frames, Fire & TNT, Teleporting.
Blocked players see: `Error | This claim is protected. Owner: <name>` (only they see it).
Creeper and TNT explosions are NOT blocked.

## Claim Block Tags (tradeable)
Admin/console: `/claim tag10 [player]`, `/claim tag50 [player]`, `/claim tag100 [player]`.
Right-click the enchanted name tag to receive the blocks. Each tag has a hidden unique ID, so a duplicated tag only
works once (the copy is removed). Used IDs are stored in `usedtags.yml`. From console use e.g. `claim tag50 Steve`.

## Commands (alias /landclaim, /claims)
| Command | Who |
|---|---|
| help, gui, blocks, list, info, top, cancel | everyone |
| see, unsee | everyone |
| perms [player], perms copy <from> <to> | claim owner (or admin) |
| trust / untrust <player> | claim owner (trust = every permission) |
| expand <amount>, delete | claim owner (delete refunds blocks) |
| shovel [player], tag10/tag50/tag100 [player] | admin |
| addblocks / takeblocks / setblocks <player> <amount>, blocks <player> | admin |

## Permissions nodes
- `landclaim.use` (default: everyone)
- `landclaim.admin` (default: op)
- `landclaim.bypass` (default: op) - build anywhere, ignore claim limit and spawn buffer

## Config
starting-claim-blocks (500), min-claim-size, max-claims-per-player, refund-on-delete,
spawn-buffer-radius (2000), enabled-worlds (default: world), border-seconds.
