package com.terragen;

import com.terragen.core.BiomeType;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.generator.BlockPopulator;

import java.util.Random;

/** Vanilla-style ore veins, plus extra emeralds under Spire Peaks. */
public class OrePopulator extends BlockPopulator {
    private final TerraGenGenerator gen;

    public OrePopulator(TerraGenGenerator gen) {
        this.gen = gen;
    }

    @Override
    public void populate(World world, Random rnd, Chunk chunk) {
        int bx = chunk.getX() << 4, bz = chunk.getZ() << 4;
        vein(world, rnd, bx, bz, Material.COAL_ORE, 16, 9, 5, 128);
        vein(world, rnd, bx, bz, Material.IRON_ORE, 12, 6, 5, 64);
        vein(world, rnd, bx, bz, Material.GOLD_ORE, 3, 6, 5, 32);
        vein(world, rnd, bx, bz, Material.REDSTONE_ORE, 6, 6, 5, 16);
        vein(world, rnd, bx, bz, Material.LAPIS_ORE, 2, 5, 5, 30);
        vein(world, rnd, bx, bz, Material.DIAMOND_ORE, 3, 5, 5, 16);
        for (int i = 0; i < 6; i++) {
            int x = bx + rnd.nextInt(16), z = bz + rnd.nextInt(16), y = 4 + rnd.nextInt(36);
            if (gen.shaper(world).biomeAt(x, z) != BiomeType.SPIRE_PEAKS) continue;
            Block b = world.getBlockAt(x, y, z);
            if (b.getType() == Material.STONE) b.setType(Material.EMERALD_ORE);
        }
    }

    private static void vein(World w, Random rnd, int bx, int bz, Material ore, int count, int size, int minY, int maxY) {
        for (int i = 0; i < count; i++) {
            int x = bx + rnd.nextInt(16), z = bz + rnd.nextInt(16);
            int y = minY + rnd.nextInt(maxY - minY);
            for (int s = 0; s < size; s++) {
                Block b = w.getBlockAt(x, y, z);
                if (b.getType() == Material.STONE) b.setType(ore);
                x += rnd.nextInt(3) - 1;
                y += rnd.nextInt(3) - 1;
                z += rnd.nextInt(3) - 1;
                if (y < 1) y = 1;
            }
        }
    }
}
