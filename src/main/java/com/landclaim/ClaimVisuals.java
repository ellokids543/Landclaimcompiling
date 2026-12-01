package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side fake blocks used to show claim corners and borders.
 * Only the viewing player sees them; the real blocks in the world never change.
 */
public class ClaimVisuals {

    /** How far (in blocks) from the player markers are drawn. */
    private static final int RADIUS = 160;
    /** A marker every 6 blocks, so there are 5 blocks in between. */
    private static final int SPACING = 6;

    private final LandClaimPlugin plugin;
    private final Map<UUID, Set<Location>> border = new HashMap<UUID, Set<Location>>();
    private final Map<UUID, Location> corner = new HashMap<UUID, Location>();
    private final Map<UUID, BukkitTask> hideTasks = new HashMap<UUID, BukkitTask>();

    public ClaimVisuals(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ first-corner diamond

    public void showCorner(Player p, Location loc) {
        clearCorner(p);
        Location at = loc.getBlock().getLocation();
        corner.put(p.getUniqueId(), at);
        p.sendBlockChange(at, Material.DIAMOND_BLOCK, (byte) 0);
    }

    public void clearCorner(Player p) {
        Location at = corner.remove(p.getUniqueId());
        if (at != null) {
            restore(p, at);
        }
    }

    // ------------------------------------------------------------ borders

    /** Shows every claim within range: yours in diamond/glowstone, others in gold/redstone. Returns how many. */
    public int showNearby(Player p) {
        List<Claim> own = new ArrayList<Claim>();
        List<Claim> others = new ArrayList<Claim>();
        String world = p.getWorld().getName();
        Location pl = p.getLocation();
        for (Claim c : plugin.getManager().getAllClaims()) {
            if (!c.getWorld().equals(world)) {
                continue;
            }
            double nx = Math.max(c.getMinX(), Math.min(pl.getX(), c.getMaxX()));
            double nz = Math.max(c.getMinZ(), Math.min(pl.getZ(), c.getMaxZ()));
            double dx = pl.getX() - nx;
            double dz = pl.getZ() - nz;
            if (dx * dx + dz * dz > (double) RADIUS * RADIUS) {
                continue;
            }
            if (c.getOwner().equals(p.getUniqueId())) {
                own.add(c);
            } else {
                others.add(c);
            }
        }
        if (own.isEmpty() && others.isEmpty()) {
            return 0;
        }
        showBorder(p, own, others);
        return own.size() + others.size();
    }

    public void showBorder(Player p, Collection<Claim> own, Collection<Claim> others) {
        hideBorder(p);
        Set<Location> shown = new HashSet<Location>();
        for (Claim c : own) {
            draw(p, c, Material.DIAMOND_BLOCK, Material.GLOWSTONE, shown);
        }
        for (Claim c : others) {
            draw(p, c, Material.GOLD_BLOCK, Material.REDSTONE_BLOCK, shown);
        }
        final UUID id = p.getUniqueId();
        border.put(id, shown);

        long ticks = plugin.getConfig().getInt("border-seconds", 15) * 20L;
        hideTasks.put(id, plugin.getServer().getScheduler().runTaskLater(plugin, new Runnable() {
            @Override
            public void run() {
                Player online = Bukkit.getPlayer(id);
                if (online != null) {
                    hideBorder(online);
                } else {
                    cleanup(id);
                }
            }
        }, ticks));
    }

    public void hideBorder(Player p) {
        UUID id = p.getUniqueId();
        BukkitTask task = hideTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        Set<Location> shown = border.remove(id);
        if (shown != null) {
            for (Location loc : shown) {
                restore(p, loc);
            }
        }
    }

    /** Hides everything the player is seeing. */
    public void hideAll(Player p) {
        hideBorder(p);
        clearCorner(p);
    }

    /** Forget a player without sending anything (they left the server). */
    public void cleanup(UUID id) {
        BukkitTask task = hideTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        border.remove(id);
        corner.remove(id);
    }

    // ------------------------------------------------------------ drawing

    private void draw(Player p, Claim c, Material cornerMat, Material edgeMat, Set<Location> shown) {
        World w = Bukkit.getWorld(c.getWorld());
        if (w == null || !w.equals(p.getWorld())) {
            return;
        }
        int x1 = c.getMinX(), z1 = c.getMinZ(), x2 = c.getMaxX(), z2 = c.getMaxZ();

        mark(p, w, x1, z1, cornerMat, shown);
        mark(p, w, x2, z1, cornerMat, shown);
        mark(p, w, x1, z2, cornerMat, shown);
        mark(p, w, x2, z2, cornerMat, shown);

        for (int x = x1 + SPACING; x < x2; x += SPACING) {
            mark(p, w, x, z1, edgeMat, shown);
            mark(p, w, x, z2, edgeMat, shown);
        }
        for (int z = z1 + SPACING; z < z2; z += SPACING) {
            mark(p, w, x1, z, edgeMat, shown);
            mark(p, w, x2, z, edgeMat, shown);
        }
    }

    private void mark(Player p, World w, int x, int z, Material mat, Set<Location> shown) {
        Location pl = p.getLocation();
        double dx = pl.getX() - x;
        double dz = pl.getZ() - z;
        if (dx * dx + dz * dz > (double) RADIUS * RADIUS) {
            return;
        }
        if (!w.isChunkLoaded(x >> 4, z >> 4)) {
            return;
        }
        int y = w.getHighestBlockYAt(x, z) - 1;
        if (y < 0) {
            return;
        }
        Location loc = new Location(w, x, y, z);
        p.sendBlockChange(loc, mat, (byte) 0);
        shown.add(loc);
    }

    @SuppressWarnings("deprecation")
    private void restore(Player p, Location loc) {
        World w = loc.getWorld();
        if (w == null || !w.equals(p.getWorld())) {
            return;
        }
        if (!w.isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
            return;
        }
        Block b = loc.getBlock();
        p.sendBlockChange(loc, b.getType(), b.getData());
    }
}
