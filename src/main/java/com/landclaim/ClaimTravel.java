package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Walking in and out of claims: "Entering / Leaving" messages, the owner's greeting,
 * "X has entered your claim" alerts, and keeping people out of claims with Enter turned off.
 */
public class ClaimTravel implements Listener {

    private static final long ALERT_COOLDOWN_MS = 60000L;

    private final LandClaimPlugin plugin;
    /** Which claim each player is currently standing in (missing = none). */
    private final Map<UUID, UUID> inside = new HashMap<UUID, UUID>();
    private final Map<String, Long> alertCooldown = new HashMap<String, Long>();
    private final Map<UUID, Long> lastDeny = new HashMap<UUID, Long>();

    public ClaimTravel(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    private ClaimManager mgr() {
        return plugin.getManager();
    }

    private static boolean same(UUID a, UUID b) {
        return a == null ? b == null : a.equals(b);
    }

    private UUID claimIdAt(Location loc) {
        Claim c = mgr().getClaimAt(loc);
        return c == null ? null : c.getId();
    }

    // ------------------------------------------------------------ movement

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null || (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()
                && from.getWorld().equals(to.getWorld()))) {
            return;
        }
        Player p = e.getPlayer();
        Claim current = mgr().getClaimAt(to);
        UUID currentId = current == null ? null : current.getId();
        UUID previousId = inside.get(p.getUniqueId());
        if (same(previousId, currentId)) {
            return;
        }

        // keep people out of claims that have Enter turned off for them
        if (current != null && !mgr().canAny(p, to, ClaimPerm.ENTER)) {
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            Long last = lastDeny.get(p.getUniqueId());
            if (last == null || now - last > 1500) {
                lastDeny.put(p.getUniqueId(), now);
                p.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Error " + ChatColor.RED + "| "
                        + ChatColor.GRAY + "This claim is private. Owner: " + ChatColor.WHITE + mgr().ownerName(current));
            }
            return;
        }

        if (previousId != null) {
            Claim previous = mgr().getClaim(previousId);
            if (previous != null) {
                leave(p, previous);
            }
        }
        if (current != null) {
            enter(p, current);
            inside.put(p.getUniqueId(), currentId);
        } else {
            inside.remove(p.getUniqueId());
        }
    }

    /** Teleports (homes, /rtp, portals): update where they are without a "leaving" message. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Location to = e.getTo();
        if (to == null) {
            return;
        }
        Player p = e.getPlayer();
        Claim current = mgr().getClaimAt(to);
        UUID currentId = current == null ? null : current.getId();
        if (same(inside.get(p.getUniqueId()), currentId)) {
            return;
        }
        if (current != null) {
            enter(p, current);
            inside.put(p.getUniqueId(), currentId);
        } else {
            inside.remove(p.getUniqueId());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        set(e.getPlayer(), e.getRespawnLocation());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        set(e.getPlayer(), e.getPlayer().getLocation());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        inside.remove(e.getPlayer().getUniqueId());
        lastDeny.remove(e.getPlayer().getUniqueId());
    }

    private void set(Player p, Location loc) {
        UUID id = claimIdAt(loc);
        if (id == null) {
            inside.remove(p.getUniqueId());
        } else {
            inside.put(p.getUniqueId(), id);
        }
    }

    // ------------------------------------------------------------ messages

    private void enter(Player p, Claim c) {
        boolean own = c.getOwner().equals(p.getUniqueId());
        p.sendMessage(ChatColor.GREEN + (own ? "Entering your claim" : "Entering " + mgr().ownerName(c) + "'s claim"));

        String greeting = c.getGreeting();
        if (greeting != null) {
            p.sendMessage(ChatColor.WHITE + ChatColor.translateAlternateColorCodes('&', greeting));
        }

        if (!own) {
            alertOwner(p, c);
        }
    }

    private void leave(Player p, Claim c) {
        boolean own = c.getOwner().equals(p.getUniqueId());
        p.sendMessage(ChatColor.YELLOW + (own ? "Leaving your claim" : "Leaving " + mgr().ownerName(c) + "'s claim"));
    }

    private void alertOwner(Player visitor, Claim c) {
        Player owner = Bukkit.getPlayer(c.getOwner());
        if (owner == null) {
            return;
        }
        // friends with their own permissions don't trigger alerts
        EnumSet<ClaimPerm> own = c.getPlayerPerms().get(visitor.getUniqueId());
        if (own != null && !own.isEmpty()) {
            return;
        }
        String key = visitor.getUniqueId() + ":" + c.getId();
        long now = System.currentTimeMillis();
        Long last = alertCooldown.get(key);
        if (last != null && now - last < ALERT_COOLDOWN_MS) {
            return;
        }
        alertCooldown.put(key, now);
        Location l = visitor.getLocation();
        LandClaimPlugin.send(owner, ChatColor.YELLOW + visitor.getName() + " has entered your claim "
                + ChatColor.GRAY + "(X " + l.getBlockX() + ", Z " + l.getBlockZ() + ")");
    }
}
