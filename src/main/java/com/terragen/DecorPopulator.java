package com.terragen;

import com.terragen.core.BiomeType;
import com.terragen.core.TerrainShaper;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.generator.BlockPopulator;

import java.util.Random;

/** Grass, flowers, mushrooms, dead bushes and cacti. */
public class DecorPopulator extends BlockPopulator {
    private final TerraGenGenerator gen;

    public DecorPopulator(TerraGenGenerator gen) {
        this.gen = gen;
    }

    @Override
    public void populate(World world, Random rnd, Chunk chunk) {
        TerrainShaper sh = gen.shaper(world);
        int bx = chunk.getX() << 4, bz = chunk.getZ() << 4;
        for (int i = 0; i < 24; i++) {
            int x = bx + rnd.nextInt(16), z = bz + rnd.nextInt(16);
            int gy = TerraGenGenerator.groundY(world, x, z);
            if (gy < TerrainShaper.SEA_LEVEL || gy > 200) continue;
            Material ground = world.getBlockAt(x, gy, z).getType();
            if (world.getBlockAt(x, gy + 1, z).getType() != Material.AIR) continue;
            BiomeType biome = sh.biomeAt(x, z);
            double v = rnd.nextDouble();
            if (ground == Material.GRASS) {
                switch (biome) {
                    case GLOW_FEN:
                        if (v < 0.45) put(world, x, gy + 1, z, Material.LONG_GRASS, 1);
                        else if (v < 0.65) put(world, x, gy + 1, z, Material.BROWN_MUSHROOM, 0);
                        else if (v < 0.80) put(world, x, gy + 1, z, Material.RED_MUSHROOM, 0);
                        break;
                    case SPIRE_PEAKS:
                        if (v < 0.35) put(world, x, gy + 1, z, Material.LONG_GRASS, 1);
                        break;
                    default:
                        if (v < 0.70) put(world, x, gy + 1, z, Material.LONG_GRASS, 1);
                        else if (v < 0.88) put(world, x, gy + 1, z, Material.YELLOW_FLOWER, 0);
                        else put(world, x, gy + 1, z, Material.RED_ROSE, rnd.nextInt(9));
                        break;
                }
            } else if (ground == Material.SAND) {
                if (biome == BiomeType.DUNE_SEA) {
                    if (v < 0.12) put(world, x, gy + 1, z, Material.DEAD_BUSH, 0);
                    else if (v < 0.16) cactus(world, rnd, x, gy + 1, z);
                } else if (biome == BiomeType.TERRACE_MESA && v < 0.08) {
                    put(world, x, gy + 1, z, Material.DEAD_BUSH, 0);
                }
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static void put(World w, int x, int y, int z, Material m, int data) {
        w.getBlockAt(x, y, z).setTypeIdAndData(m.getId(), (byte) data, false);
    }

    private static void cactus(World w, Random rnd, int x, int y, int z) {
        int h = 1 + rnd.nextInt(3);
        for (int i = 0; i < h; i++) {
            if (!air(w, x + 1, y + i, z) || !air(w, x - 1, y + i, z)
                    || !air(w, x, y + i, z + 1) || !air(w, x, y + i, z - 1)) return;
            put(w, x, y + i, z, Material.CACTUS, 0);
        }
    }

    private static boolean air(World w, int x, int y, int z) {
        Block b = w.getBlockAt(x, y, z);
        return b.getType() == Material.AIR;
    }
}
