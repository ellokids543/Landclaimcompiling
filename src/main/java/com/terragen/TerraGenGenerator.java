package com.terragen;

import com.terragen.core.BiomeType;
import com.terragen.core.Settings;
import com.terragen.core.TerrainShaper;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.material.MaterialData;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Builds the raw terrain: bedrock, stone, biome surfaces, water, caves, floating islands. */
public class TerraGenGenerator extends ChunkGenerator {
    private static MaterialData md(Material m) {
        return new MaterialData(m);
    }

    private static MaterialData md(Material m, int data) {
        return new MaterialData(m, (byte) data);
    }

    private static final MaterialData AIR = md(Material.AIR);
    private static final MaterialData BEDROCK = md(Material.BEDROCK);
    private static final MaterialData STONE = md(Material.STONE);
    private static final MaterialData DIRT = md(Material.DIRT);
    private static final MaterialData GRASS = md(Material.GRASS);
    private static final MaterialData SAND = md(Material.SAND);
    private static final MaterialData RED_SAND = md(Material.SAND, 1);
    private static final MaterialData SANDSTONE = md(Material.SANDSTONE);
    private static final MaterialData GRAVEL = md(Material.GRAVEL);
    private static final MaterialData CLAY = md(Material.CLAY);
    private static final MaterialData SNOW_BLOCK = md(Material.SNOW_BLOCK);
    private static final MaterialData GLOWSTONE = md(Material.GLOWSTONE);
    private static final MaterialData WATER = md(Material.STATIONARY_WATER);
    private static final MaterialData LAVA = md(Material.STATIONARY_LAVA);

    /** Mesa strata, repeated up the cliff faces. */
    private static final MaterialData[] BANDS = {
            md(Material.STAINED_CLAY, 1), md(Material.STAINED_CLAY, 1), md(Material.STAINED_CLAY, 12),
            md(Material.STAINED_CLAY, 1), md(Material.STAINED_CLAY, 8), md(Material.STAINED_CLAY, 0),
            md(Material.STAINED_CLAY, 4), md(Material.STAINED_CLAY, 1), md(Material.STAINED_CLAY, 14),
            md(Material.STAINED_CLAY, 12), md(Material.HARD_CLAY, 0), md(Material.STAINED_CLAY, 1)
    };

    private final Settings settings;
    private final ConcurrentHashMap<UUID, TerrainShaper> shapers = new ConcurrentHashMap<>();

    public TerraGenGenerator(Settings settings) {
        this.settings = settings;
    }

    public Settings settings() {
        return settings;
    }

    /** One shaper per world, seeded from the world seed. */
    public TerrainShaper shaper(World world) {
        TerrainShaper s = shapers.get(world.getUID());
        if (s == null) {
            s = new TerrainShaper(world.getSeed(), settings);
            TerrainShaper prev = shapers.putIfAbsent(world.getUID(), s);
            if (prev != null) s = prev;
        }
        return s;
    }

    @Override
    public ChunkData generateChunkData(World world, Random rnd, int cx, int cz, BiomeGrid biomes) {
        TerrainShaper sh = shaper(world);
        ChunkData data = createChunkData(world);
        TerrainShaper.Column c = new TerrainShaper.Column();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = (cx << 4) + lx, wz = (cz << 4) + lz;
                sh.sample(wx, wz, c);
                biomes.setBiome(lx, lz, mapBiome(c.biome));
                fillColumn(data, sh, lx, lz, wx, wz, c, rnd);
            }
        }
        return data;
    }

    private void fillColumn(ChunkData d, TerrainShaper sh, int lx, int lz, int wx, int wz,
                            TerrainShaper.Column c, Random rnd) {
        int h = c.height;
        d.setBlock(lx, 0, lz, BEDROCK);
        for (int y = 1; y <= 3; y++) {
            int chance = y == 1 ? 60 : (y == 2 ? 35 : 15);
            d.setBlock(lx, y, lz, rnd.nextInt(100) < chance ? BEDROCK : STONE);
        }
        for (int y = 4; y <= h; y++) {
            d.setBlock(lx, y, lz, blockFor(c.biome, h, y, h - y, rnd));
        }
        for (int y = h + 1; y <= TerrainShaper.SEA_LEVEL; y++) {
            d.setBlock(lx, y, lz, WATER);
        }
        if (c.islandTop >= 0) {
            MaterialData top = c.biome == BiomeType.DUNE_SEA ? SAND
                    : (c.biome == BiomeType.TERRACE_MESA ? RED_SAND : GRASS);
            for (int y = c.islandBottom; y <= c.islandTop; y++) {
                int dep = c.islandTop - y;
                d.setBlock(lx, y, lz, dep == 0 ? top : (dep <= 3 ? DIRT : STONE));
            }
        }
        for (int y = 5; y <= h; y++) {
            if (sh.isCave(wx, y, wz, h)) d.setBlock(lx, y, lz, y <= 10 ? LAVA : AIR);
        }
    }

    private MaterialData blockFor(BiomeType b, int h, int y, int depth, Random rnd) {
        if (depth > 14) return STONE;
        if (h < TerrainShaper.SEA_LEVEL) {
            // underwater floor
            if (b == BiomeType.GLOW_FEN) {
                if (depth == 0 && rnd.nextInt(45) == 0) return GLOWSTONE;
                return depth <= 2 ? CLAY : (depth <= 4 ? DIRT : STONE);
            }
            if (depth <= 2) return h >= TerrainShaper.SEA_LEVEL - 4 ? SAND : GRAVEL;
            if (depth <= 4 && b != BiomeType.SPIRE_PEAKS) return b == BiomeType.DUNE_SEA ? SANDSTONE : DIRT;
            return STONE;
        }
        switch (b) {
            case VERDANT_HILLS:
                return depth == 0 ? GRASS : (depth <= 3 ? DIRT : STONE);
            case SPIRE_PEAKS:
                if (h >= 158) return depth <= 2 ? SNOW_BLOCK : STONE;
                if (h >= 118) return STONE;
                return depth == 0 ? GRASS : (depth <= 3 ? DIRT : STONE);
            case TERRACE_MESA:
                if (depth == 0) return RED_SAND;
                return depth <= 12 ? BANDS[y % BANDS.length] : STONE;
            case DUNE_SEA:
                return depth <= 4 ? SAND : (depth <= 9 ? SANDSTONE : STONE);
            default: // GLOW_FEN
                return depth == 0 ? GRASS : (depth <= 3 ? DIRT : STONE);
        }
    }

    static Biome mapBiome(BiomeType b) {
        switch (b) {
            case SPIRE_PEAKS: return Biome.EXTREME_HILLS;
            case TERRACE_MESA: return Biome.MESA;
            case DUNE_SEA: return Biome.DESERT;
            case GLOW_FEN: return Biome.SWAMPLAND;
            default: return Biome.FOREST;
        }
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }

    /** Spiral outwards from 0,0 until we find dry, moderately low land. */
    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        TerrainShaper sh = shaper(world);
        TerrainShaper.Column c = new TerrainShaper.Column();
        for (int r = 0; r <= 3000; r += 32) {
            int count = Math.max(1, r / 16);
            for (int i = 0; i < count; i++) {
                double ang = i * Math.PI * 2 / count;
                int x = (int) Math.round(Math.cos(ang) * r), z = (int) Math.round(Math.sin(ang) * r);
                sh.sample(x, z, c);
                if (c.height >= TerrainShaper.SEA_LEVEL + 2 && c.height <= 110) {
                    return new Location(world, x + 0.5, c.height + 1, z + 0.5);
                }
            }
        }
        return new Location(world, 0.5, 100, 0.5);
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        List<BlockPopulator> list = new ArrayList<>();
        if (settings.ores) list.add(new OrePopulator(this));
        list.add(new TreePopulator(this, settings));
        if (settings.decorations) list.add(new DecorPopulator(this));
        return list;
    }

    /**
     * Highest ground block at x,z: skips air and small plants, stops on anything else
     * (including leaves and water, which callers then reject by type).
     */
    static int groundY(World w, int x, int z) {
        int y = Math.min(254, w.getHighestBlockYAt(x, z));
        while (y > 1) {
            Material t = w.getBlockAt(x, y, z).getType();
            if (t != Material.AIR && !TreePopulator.isPlant(t)) break;
            y--;
        }
        return y;
    }
}
