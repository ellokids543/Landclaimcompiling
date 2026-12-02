package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class LandClaimPlugin extends JavaPlugin {

    public static final String PREFIX = ChatColor.GOLD + "[LandClaim] " + ChatColor.RESET;

    private ClaimManager manager;
    private ClaimListener listener;
    private ClaimGui gui;
    private PermsGui permsGui;
    private ClaimVisuals visuals;
    private ClaimGreeting greeting;
    private ClaimBackup backup;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new ClaimManager(this);
        manager.load();

        visuals = new ClaimVisuals(this);
        listener = new ClaimListener(this);
        gui = new ClaimGui(this);
        permsGui = new PermsGui(this);
        greeting = new ClaimGreeting(this);
        getServer().getPluginManager().registerEvents(listener, this);
        getServer().getPluginManager().registerEvents(gui, this);
        getServer().getPluginManager().registerEvents(permsGui, this);
        getServer().getPluginManager().registerEvents(greeting, this);
        getServer().getPluginManager().registerEvents(new ClaimTravel(this), this);

        ClaimCommand command = new ClaimCommand(this);
        getCommand("claim").setExecutor(command);
        getCommand("claim").setTabCompleter(command);

        // playtime rewards: tick once a minute
        getServer().getScheduler().runTaskTimer(this, new Runnable() {
            @Override
            public void run() {
                manager.tickPlaytime(60);
            }
        }, 1200L, 1200L);

        backup = new ClaimBackup(this);
        backup.start();

        getLogger().info("Loaded " + manager.getAllClaims().size() + " claims.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.save();
            manager.savePlaytime();
        }
    }

    public ClaimManager getManager() { return manager; }
    public ClaimListener getListener() { return listener; }
    public ClaimGui getGui() { return gui; }
    public PermsGui getPermsGui() { return permsGui; }
    public ClaimVisuals getVisuals() { return visuals; }
    public ClaimGreeting getGreeting() { return greeting; }

    public static void send(CommandSender to, String message) {
        to.sendMessage(PREFIX + message);
    }
}
