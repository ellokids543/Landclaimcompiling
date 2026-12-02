package com.terragen;

import com.terragen.core.BiomeType;
import com.terragen.core.Settings;
import com.terragen.core.TerrainShaper;
import com.terragen.core.TreeGen;
import com.terragen.core.TreeGen.Species;
import com.terragen.core.TreeGen.Wood;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.generator.BlockPopulator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Plants TerraGen's five custom tree species. */
public class TreePopulator extends BlockPopulator {
    private final TerraGenGenerator gen;
    private final Settings cfg;

    public TreePopulator(TerraGenGenerator gen, Settings cfg) {
        this.gen = gen;
        this.cfg = cfg;
    }

    @Override
    public void populate(World world, Random rnd, Chunk chunk) {
        TerrainShaper sh = gen.shaper(world);
        TerrainShaper.Column col = new TerrainShaper.Column();
        int bx = chunk.getX() << 4, bz = chunk.getZ() << 4;
        List<int[]> placed = new ArrayList<>();
        WorldSink sink = new WorldSink(world);
        for (int i = 0; i < 12; i++) {
            int x = bx + rnd.nextInt(16), z = bz + rnd.nextInt(16);
            sh.sample(x, z, col);
            if (rnd.nextDouble() >= chance(col.biome) * cfg.treeDensity) continue;
            boolean crowded = false;
            for (int[] q : placed) {
                int dx = q[0] - x, dz = q[1] - z;
                if (dx * dx + dz * dz < 25) {
                    crowded = true;
                    break;
                }
            }
            if (crowded) continue;
            int gy = TerraGenGenerator.groundY(world, x, z);
            if (gy < TerrainShaper.SEA_LEVEL || gy > 200) continue;
            Material ground = world.getBlockAt(x, gy, z).getType();
            Species sp = pick(col.biome, rnd, gy);
            if (sp == null || !canGrow(sp, ground)) continue;
            TreeGen.grow(sp, sink, rnd, x, gy + 1, z);
            placed.add(new int[]{x, z});
        }
    }

    private static double chance(BiomeType b) {
        switch (b) {
            case VERDANT_HILLS: return 0.36;
            case SPIRE_PEAKS: return 0.24;
            case TERRACE_MESA: return 0.07;
            case DUNE_SEA: return 0.035;
            default: return 0.42;
        }
    }

    private static Species pick(BiomeType b, Random r, int gy) {
        double v = r.nextDouble();
        switch (b) {
            case VERDANT_HILLS: return v < 0.50 ? Species.TWISTED : (v < 0.80 ? Species.PARASOL : Species.SPIRE_PINE);
            case SPIRE_PEAKS: return gy > 140 ? null : (v < 0.85 ? Species.SPIRE_PINE : Species.TWISTED);
            case TERRACE_MESA: return v < 0.65 ? Species.TWISTED : Species.BAOBAB;
            case DUNE_SEA: return Species.BAOBAB;
            default: return v < 0.80 ? Species.WILLOW : Species.TWISTED;
        }
    }

    private static boolean canGrow(Species sp, Material g) {
        switch (sp) {
            case BAOBAB: return g == Material.SAND || g == Material.GRASS || g == Material.DIRT;
            case SPIRE_PINE:
                return g == Material.GRASS || g == Material.DIRT || g == Material.STONE
                        || g == Material.GRAVEL || g == Material.SNOW_BLOCK;
            case TWISTED:
                return g == Material.GRASS || g == Material.DIRT || g == Material.SAND
                        || g == Material.STAINED_CLAY || g == Material.HARD_CLAY;
            default: return g == Material.GRASS || g == Material.DIRT;
        }
    }

    static boolean isLeaf(Material t) {
        return t == Material.LEAVES || t == Material.LEAVES_2;
    }

    static boolean isPlant(Material t) {
        return t == Material.LONG_GRASS || t == Material.YELLOW_FLOWER || t == Material.RED_ROSE
                || t == Material.DEAD_BUSH || t == Material.BROWN_MUSHROOM || t == Material.RED_MUSHROOM
                || t == Material.SNOW || t == Material.VINE || t == Material.DOUBLE_PLANT;
    }

    private static int woodData(Wood w) {
        switch (w) {
            case SPRUCE: return 1;
            case BIRCH: return 2;
            case JUNGLE: return 3;
            case DARK_OAK: return 1;
            default: return 0; // OAK, ACACIA
        }
    }

    /** Writes tree blocks into the world without triggering physics; never replaces solid terrain. */
    private static final class WorldSink implements TreeGen.Sink {
        private final World w;

        WorldSink(World w) {
            this.w = w;
        }

        @Override
        @SuppressWarnings("deprecation")
        public void log(int x, int y, int z, Wood wood, int axis) {
            if (y < 1 || y > 253) return;
            Block b = w.getBlockAt(x, y, z);
            Material t = b.getType();
            if (t != Material.AIR && !isLeaf(t) && !isPlant(t)) return;
            boolean two = wood == Wood.ACACIA || wood == Wood.DARK_OAK;
            int data = woodData(wood) | (axis == TreeGen.AXIS_X ? 4 : (axis == TreeGen.AXIS_Z ? 8 : 0));
            b.setTypeIdAndData((two ? Material.LOG_2 : Material.LOG).getId(), (byte) data, false);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void leaf(int x, int y, int z, Wood wood) {
            if (y < 1 || y > 254) return;
            Block b = w.getBlockAt(x, y, z);
            Material t = b.getType();
            if (t != Material.AIR && !isPlant(t)) return;
            boolean two = wood == Wood.ACACIA || wood == Wood.DARK_OAK;
            // +4 = player-placed flag, so these leaves never decay
            b.setTypeIdAndData((two ? Material.LEAVES_2 : Material.LEAVES).getId(), (byte) (woodData(wood) | 4), false);
        }
    }
}
