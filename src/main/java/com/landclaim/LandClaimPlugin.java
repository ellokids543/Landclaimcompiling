package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class LandClaimPlugin extends JavaPlugin {

    public static final String PREFIX = ChatColor.GOLD + "[LandClaim] " + ChatColor.RESET;

    private ClaimManager manager;
    private ClaimListener listener;
    private ClaimGui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new ClaimManager(this);
        manager.load();

        listener = new ClaimListener(this);
        gui = new ClaimGui(this);
        getServer().getPluginManager().registerEvents(listener, this);
        getServer().getPluginManager().registerEvents(gui, this);

        ClaimCommand command = new ClaimCommand(this);
        getCommand("claim").setExecutor(command);
        getCommand("claim").setTabCompleter(command);

        getLogger().info("Loaded " + manager.getAllClaims().size() + " claims.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.save();
        }
    }

    public ClaimManager getManager() { return manager; }
    public ClaimListener getListener() { return listener; }
    public ClaimGui getGui() { return gui; }

    public static void send(CommandSender to, String message) {
        to.sendMessage(PREFIX + message);
    }
}
