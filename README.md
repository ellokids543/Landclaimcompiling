# TerraGen (Spigot / Paper 1.12.2)

A world generator with its own terrain and trees instead of vanilla's.

## Biomes
| Biome | Look |
|---|---|
| Verdant Hills | huge smooth rolling hills |
| Spire Peaks | sharp ridge lines with needle spires, snow caps, emeralds underground |
| Terrace Mesa | stepped plateaus cut by narrow gorges, striped clay cliffs |
| Dune Sea | long sharp-crested sand dunes |
| Glow Fen | low wetland full of pools, glowstone flecks in the water |

Everywhere: domain-warped coastlines, spaghetti caves and big caverns, sparse floating islands.

## Custom trees
Twisted Oak (snaking trunk, arching branches) / Parasol (jungle trunk, flat umbrella crown) /
Willow (pale trunk, hanging leaf curtains) / Spire Pine (tall jagged spruce) / Baobab (fat trunk, acacia canopies).
Leaves are non-decaying.

## Install
1. Push this folder to a GitHub repo. The Actions workflow builds `TerraGen-1.0.jar` (Artifacts section of the run).
2. Drop the jar in `plugins/` and restart.
3. Make a world, either:
   - In game: `/terrain create <name> [seed]`, then `/terrain tp <name>`. These worlds auto-load on restart.
   - Or in `bukkit.yml`:
     ```yaml
     worlds:
       world:
         generator: TerraGen
     ```
     then delete the old world folder. (Multiverse: `/mv create <name> normal -g TerraGen`.)

Existing chunks are never regenerated, so TerraGen needs a new world.

## Commands (permission `terragen.admin`, default op)
`/terrain create <name> [seed]`, `/terrain tp <world>`, `/terrain biome`, `/terrain list`

## Config
See `plugins/TerraGen/config.yml`. Set values before generating a world.
