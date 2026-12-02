package com.landclaim;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;

/** Copies the data files into plugins/LandClaim/backups/<date>/ once a day and keeps the last few days. */
public class ClaimBackup {

    private static final String[] FILES = {"claims.yml", "players.yml", "usedtags.yml", "playtime.yml"};

    private final LandClaimPlugin plugin;

    public ClaimBackup(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    /** Checks 30 seconds after startup, then once an hour; makes a backup if today's doesn't exist yet. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                runIfNeeded();
            }
        }, 20L * 30, 20L * 60 * 60);
    }

    public void runIfNeeded() {
        String today = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        File dir = new File(new File(plugin.getDataFolder(), "backups"), today);
        if (dir.exists()) {
            return;
        }
        // write the latest data first so the copy is current
        plugin.getManager().save();
        plugin.getManager().savePlaytime();

        dir.mkdirs();
        for (String name : FILES) {
            File src = new File(plugin.getDataFolder(), name);
            if (!src.exists()) {
                continue;
            }
            try {
                Files.copy(src.toPath(), new File(dir, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                plugin.getLogger().warning("Backup of " + name + " failed: " + e.getMessage());
            }
        }
        plugin.getLogger().info("Daily backup saved to backups/" + today);
        prune();
    }

    /** Deletes the oldest backup folders beyond the number of days to keep. */
    private void prune() {
        int keep = Math.max(1, plugin.getConfig().getInt("backup-days-to-keep", 7));
        File root = new File(plugin.getDataFolder(), "backups");
        File[] dirs = root.listFiles();
        if (dirs == null || dirs.length <= keep) {
            return;
        }
        Arrays.sort(dirs); // yyyy-MM-dd names sort oldest first
        for (int i = 0; i < dirs.length - keep; i++) {
            File[] inside = dirs[i].listFiles();
            if (inside != null) {
                for (File f : inside) {
                    f.delete();
                }
            }
            dirs[i].delete();
        }
    }
}
