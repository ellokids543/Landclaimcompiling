package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Lets a claim owner type their greeting in chat after clicking the book in the menu. */
public class ClaimGreeting implements Listener {

    public static final int MAX_LENGTH = 32;
    private static final long TIMEOUT_MS = 60000L;

    private static class Pending {
        private final UUID claimId;
        private final long expires;

        Pending(UUID claimId, long expires) {
            this.claimId = claimId;
            this.expires = expires;
        }
    }

    private final LandClaimPlugin plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<UUID, Pending>();

    public ClaimGreeting(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    public static int visibleLength(String text) {
        return ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', text)).length();
    }

    public void prompt(Player p, Claim claim) {
        pending.put(p.getUniqueId(), new Pending(claim.getId(), System.currentTimeMillis() + TIMEOUT_MS));
        LandClaimPlugin.send(p, ChatColor.AQUA + "Type your greeting in chat (max " + MAX_LENGTH
                + " characters, you can use color codes like &6). Type " + ChatColor.WHITE + "cancel"
                + ChatColor.AQUA + " to keep the current one or " + ChatColor.WHITE + "clear"
                + ChatColor.AQUA + " to remove it. You have 60 seconds.");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        final UUID id = e.getPlayer().getUniqueId();
        final Pending pd = pending.get(id);
        if (pd == null) {
            return;
        }
        if (System.currentTimeMillis() > pd.expires) {
            pending.remove(id);
            return; // timed out: this is just normal chat
        }
        e.setCancelled(true);
        final String message = e.getMessage().trim();
        Bukkit.getScheduler().runTask(plugin, new Runnable() {
            @Override
            public void run() {
                handle(id, pd, message);
            }
        });
    }

    private void handle(UUID id, Pending pd, String message) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) {
            pending.remove(id);
            return;
        }
        if (message.equalsIgnoreCase("cancel")) {
            pending.remove(id);
            LandClaimPlugin.send(p, ChatColor.YELLOW + "Greeting unchanged.");
            return;
        }
        Claim claim = plugin.getManager().getClaim(pd.claimId);
        if (claim == null || (!claim.getOwner().equals(id) && !p.hasPermission("landclaim.admin"))) {
            pending.remove(id);
            LandClaimPlugin.send(p, ChatColor.RED + "You can't change that claim's greeting.");
            return;
        }
        if (message.equalsIgnoreCase("clear")) {
            claim.setGreeting(null);
            plugin.getManager().saveClaims();
            pending.remove(id);
            LandClaimPlugin.send(p, ChatColor.GREEN + "Greeting removed.");
            return;
        }
        int length = visibleLength(message);
        if (length == 0 || length > MAX_LENGTH) {
            // keep waiting and give them more time
            pending.put(id, new Pending(pd.claimId, System.currentTimeMillis() + TIMEOUT_MS));
            LandClaimPlugin.send(p, ChatColor.RED + (length == 0
                    ? "The greeting can't be empty."
                    : "That's " + length + " characters (max " + MAX_LENGTH + "; color codes don't count).")
                    + " Try again, or type cancel.");
            return;
        }
        claim.setGreeting(message);
        plugin.getManager().saveClaims();
        pending.remove(id);
        LandClaimPlugin.send(p, ChatColor.GREEN + "Greeting set: " + ChatColor.WHITE
                + ChatColor.translateAlternateColorCodes('&', message));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
    }
}
