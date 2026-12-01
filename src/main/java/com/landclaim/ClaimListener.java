package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class ClaimListener implements Listener {

    private final LandClaimPlugin plugin;
    private final Map<UUID, Location> firstCorners = new HashMap<UUID, Location>();
    private final Map<UUID, Long> lastDeny = new HashMap<UUID, Long>();

    public ClaimListener(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    private ClaimManager mgr() {
        return plugin.getManager();
    }

    public void clearSelection(UUID id) {
        firstCorners.remove(id);
    }

    public boolean hasSelection(UUID id) {
        return firstCorners.containsKey(id);
    }

    /** Returns true if allowed. If not, optionally tells the player (rate limited). */
    private boolean check(Player p, Location loc, boolean notify) {
        if (mgr().canBuild(p, loc)) {
            return true;
        }
        if (notify) {
            long now = System.currentTimeMillis();
            Long last = lastDeny.get(p.getUniqueId());
            if (last == null || now - last > 1500) {
                lastDeny.put(p.getUniqueId(), now);
                Claim c = mgr().getClaimAt(loc);
                String owner = c == null ? "someone" : mgr().ownerName(c);
                LandClaimPlugin.send(p, ChatColor.RED + "This land is claimed by " + owner + ".");
            }
        }
        return false;
    }

    // ------------------------------------------------------------ shovel selection

    private void handleSelect(Player p, Block b) {
        if (!p.hasPermission("landclaim.use")) {
            LandClaimPlugin.send(p, ChatColor.RED + "You don't have permission to claim land.");
            return;
        }
        UUID id = p.getUniqueId();
        Location first = firstCorners.get(id);
        if (first == null) {
            firstCorners.put(id, b.getLocation());
            LandClaimPlugin.send(p, ChatColor.GREEN + "First corner set at X " + b.getX() + ", Z " + b.getZ()
                    + ". Now right-click the opposite corner. (/claim cancel to start over)");
            return;
        }
        firstCorners.remove(id);
        if (!first.getWorld().equals(b.getWorld())) {
            LandClaimPlugin.send(p, ChatColor.RED + "Both corners must be in the same world. Selection reset.");
            return;
        }
        mgr().createClaim(p, first, b.getLocation());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();

        if (e.getAction() == Action.PHYSICAL) {
            // stop farmland trampling in other people's claims
            if (b != null && b.getType() == Material.SOIL && !mgr().canBuild(p, b.getLocation())) {
                e.setCancelled(true);
            }
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || b == null) {
            return;
        }

        boolean mainHand = e.getHand() == EquipmentSlot.HAND;
        if (mainHand && ClaimItems.isShovel(e.getItem())) {
            e.setCancelled(true);
            handleSelect(p, b);
            return;
        }
        // doors, chests, buttons, etc. inside someone else's claim
        if (!check(p, b.getLocation(), mainHand)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        firstCorners.remove(e.getPlayer().getUniqueId());
        lastDeny.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------ protection

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!check(e.getPlayer(), e.getBlock().getLocation(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!check(e.getPlayer(), e.getBlock().getLocation(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        Block target = e.getBlockClicked().getRelative(e.getBlockFace());
        if (!check(e.getPlayer(), target.getLocation(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (!check(e.getPlayer(), e.getBlockClicked().getLocation(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        EntityType type = e.getRightClicked().getType();
        if (type == EntityType.ITEM_FRAME || type == EntityType.ARMOR_STAND) {
            if (!check(e.getPlayer(), e.getRightClicked().getLocation(), true)) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        Player p = playerFrom(e.getRemover());
        if (p != null && !check(p, e.getEntity().getLocation(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageEntity(EntityDamageByEntityEvent e) {
        Entity victim = e.getEntity();
        boolean protectedType = victim instanceof Animals || victim instanceof Villager
                || victim instanceof ArmorStand || victim instanceof Hanging;
        if (!protectedType) {
            return;
        }
        Player p = playerFrom(e.getDamager());
        if (p != null && !check(p, victim.getLocation(), true)) {
            e.setCancelled(true);
        }
    }

    private Player playerFrom(Entity damager) {
        if (damager instanceof Player) {
            return (Player) damager;
        }
        if (damager instanceof Projectile) {
            Object shooter = ((Projectile) damager).getShooter();
            if (shooter instanceof Player) {
                return (Player) shooter;
            }
        }
        return null;
    }

    // ------------------------------------------------------------ explosions

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        removeClaimedBlocks(e.blockList().iterator());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        removeClaimedBlocks(e.blockList().iterator());
    }

    private void removeClaimedBlocks(Iterator<Block> it) {
        while (it.hasNext()) {
            if (mgr().getClaimAt(it.next().getLocation()) != null) {
                it.remove();
            }
        }
    }
}
