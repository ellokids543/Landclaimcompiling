# LandClaim (Spigot / Bukkit 1.12.2)

## Build
Needs Java 8+ and Maven.

    mvn clean package

The plugin jar appears at `target/LandClaim.jar`. Drop it in your server's `plugins/` folder and restart.
(In IntelliJ: File > Open the folder, then Maven > Lifecycle > package.)

## How players claim land
1. An admin gives a shovel: `/claim shovel` (or `/claim shovel <player>`).
2. Right-click one corner block with the Claim Shovel, then the opposite corner.
3. The claim covers every Y level between the two corners and costs 1 claim block per X/Z square.
4. `/claim gui` opens a menu showing remaining / used / total claim blocks.

## Commands (alias: /landclaim, /claims)
| Command | Who | What |
|---|---|---|
| /claim help | everyone | List commands |
| /claim gui | everyone | Claim block menu |
| /claim blocks | everyone | Blocks in chat |
| /claim list / info | everyone | Your claims / claim you stand in |
| /claim trust / untrust <player> | claim owner | Share a claim |
| /claim expand <amount> | claim owner | Push the edge you face outward, costs blocks |
| /claim delete | owner (or admin) | Delete claim, refunds blocks |
| /claim cancel | everyone | Clear a half-made selection |
| /claim shovel [player] | admin | Give the golden Claim Shovel |
| /claim addblocks / takeblocks / setblocks <player> <amount> | admin | Change claim blocks |
| /claim blocks <player> | admin | Check someone's blocks |

## Permissions
- `landclaim.use` (default: everyone) - claim and use player commands
- `landclaim.admin` (default: op) - shovel and block commands, manage any claim
- `landclaim.bypass` (default: op) - build anywhere, ignore claim limit

## Config (plugins/LandClaim/config.yml)
starting-claim-blocks, min-claim-size, max-claims-per-player, refund-on-delete.

## Protection
Non-trusted players can't break/place, use buckets, open doors/chests/buttons, trample farmland,
hit animals/villagers/armor stands/item frames, or blow up blocks in a claim (explosions skip claimed blocks).
Data is saved to claims.yml and players.yml in the plugin folder.
