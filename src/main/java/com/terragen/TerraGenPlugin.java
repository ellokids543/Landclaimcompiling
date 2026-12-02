package com.terragen;

import com.terragen.core.Settings;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class TerraGenPlugin extends JavaPlugin {
    private Settings settings = new Settings();
    private File worldsFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = readSettings(getConfig());
        worldsFile = new File(getDataFolder(), "worlds.yml");
        if (getCommand("terrain") != null) getCommand("terrain").setExecutor(new TerrainCommand(this));

        // Re-load worlds that were made with /terrain create (plugin loads at STARTUP).
        for (String name : YamlConfiguration.loadConfiguration(worldsFile).getStringList("worlds")) {
            if (Bukkit.getWorld(name) == null) {
                createTerraWorld(name, null);
                getLogger().info("Loaded TerraGen world '" + name + "'");
            }
        }
    }

    /** Used when a world is set up via bukkit.yml (generator: TerraGen) or Multiverse (-g TerraGen). */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return new TerraGenGenerator(settings);
    }

    public World createTerraWorld(String name, Long seed) {
        WorldCreator wc = new WorldCreator(name).generator(new TerraGenGenerator(settings));
        if (seed != null) wc.seed(seed);
        return wc.createWorld();
    }

    /** Remember a /terrain create world so it is re-loaded on restart. */
    public void rememberWorld(String name) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(worldsFile);
        List<String> list = new ArrayList<>(y.getStringList("worlds"));
        if (!list.contains(name)) {
            list.add(name);
            y.set("worlds", list);
            try {
                y.save(worldsFile);
            } catch (IOException e) {
                getLogger().warning("Could not save worlds.yml: " + e.getMessage());
            }
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static Settings readSettings(FileConfiguration c) {
        Settings s = new Settings();
        s.heightScale = clamp(c.getDouble("terrain.height-scale", 1.0), 0.3, 2.0);
        s.horizontalScale = clamp(c.getDouble("terrain.horizontal-scale", 1.0), 0.4, 3.0);
        s.floatingIslands = c.getBoolean("terrain.floating-islands", true);
        s.islandBaseY = (int) clamp(c.getInt("terrain.island-base-y", 150), 100, 200);
        s.caves = c.getBoolean("terrain.caves", true);
        s.treeDensity = clamp(c.getDouble("generation.tree-density", 1.0), 0.0, 3.0);
        s.decorations = c.getBoolean("generation.decorations", true);
        s.ores = c.getBoolean("generation.ores", true);
        return s;
    }
}
