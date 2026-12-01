package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ClaimListener implements Listener {

    /** Blocks that count as farming: handled by the Crops permission (Build also works). */
    private static final Set<Material> CROP_BLOCKS = EnumSet.copyOf(Arrays.asList(
            Material.CROPS, Material.CARROT, Material.POTATO, Material.BEETROOT_BLOCK,
            Material.NETHER_WARTS, Material.MELON_STEM, Material.PUMPKIN_STEM, Material.SOIL,
            Material.MELON_BLOCK, Material.PUMPKIN, Material.SUGAR_CANE_BLOCK, Material.COCOA));

    private static final Set<Material> CONTAINERS = EnumSet.copyOf(Arrays.asList(
            Material.CHEST, Material.TRAPPED_CHEST, Material.FURNACE, Material.BURNING_FURNACE,
            Material.DISPENSER, Material.DROPPER, Material.HOPPER, Material.BREWING_STAND,
            Material.BEACON, Material.JUKEBOX));

    private final LandClaimPlugin plugin;
    private final Map<UUID, Location> firstCorners = new HashMap<UUID, Location>();
    private final Map<UUID, Long> lastDeny = new HashMap<UUID, Long>();

    public ClaimListener(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    private ClaimManager mgr() {
        return plugin.getManager();
    }

    /** Forget a half-made selection and remove its diamond marker. */
    public void clearSelection(Player p) {
        firstCorners.remove(p.getUniqueId());
        plugin.getVisuals().clearCorner(p);
    }

    // ------------------------------------------------------------ permission checks

    private boolean isContainer(Material m) {
        return CONTAINERS.contains(m) || m.name().endsWith("SHULKER_BOX");
    }

    private boolean isDoorLike(Material m) {
        String n = m.name();
        return n.contains("DOOR") || n.contains("FENCE_GATE") || n.contains("BUTTON") || m == Material.LEVER;
    }

    /** True if allowed. If not, optionally tells the player (private, rate limited). */
    private boolean check(Player p, Location loc, boolean notify, ClaimPerm... any) {
        if (mgr().canAny(p, loc, any)) {
            return true;
        }
        if (notify) {
            long now = System.currentTimeMillis();
            Long last = lastDeny.get(p.getUniqueId());
            if (last == null || now - last > 1500) {
                lastDeny.put(p.getUniqueId(), now);
                Claim c = mgr().getClaimAt(loc);
                String owner = c == null ? "someone" : mgr().ownerName(c);
                p.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Error " + ChatColor.RED + "| "
                        + ChatColor.GRAY + "This claim is protected. Owner: " + ChatColor.WHITE + owner);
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
        if (!mgr().isWorldEnabled(b.getWorld().getName())) {
            LandClaimPlugin.send(p, ChatColor.RED + "Claims aren't enabled in this world.");
            return;
        }
        UUID id = p.getUniqueId();
        Location first = firstCorners.get(id);
        if (first == null) {
            firstCorners.put(id, b.getLocation());
            plugin.getVisuals().showCorner(p, b.getLocation());
            LandClaimPlugin.send(p, ChatColor.GREEN + "First corner set at X " + b.getX() + ", Z " + b.getZ()
                    + ". Now right-click the opposite corner. (/claim cancel to start over)");
            return;
        }
        firstCorners.remove(id);
        plugin.getVisuals().clearCorner(p);
        if (!first.getWorld().equals(b.getWorld())) {
            LandClaimPlugin.send(p, ChatColor.RED + "Both corners must be in the same world. Selection reset.");
            return;
        }
        Claim made = mgr().createClaim(p, first, b.getLocation());
        if (made != null) {
            plugin.getVisuals().showBorder(p, java.util.Collections.singletonList(made),
                    java.util.Collections.<Claim>emptyList());
        }
    }

    // ------------------------------------------------------------ claim block tags

    /** Redeems a claim block tag held in the main hand. Returns true if the item was a tag. */
    private boolean handleTag(PlayerInteractEvent e, Player p) {
        ClaimItems.TagData tag = ClaimItems.parseTag(e.getItem());
        if (tag == null) {
            return false;
        }
        e.setCancelled(true);

        ItemStack hand = p.getInventory().getItemInMainHand();
        boolean fresh = mgr().redeemTag(tag.id);
        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
        } else {
            p.getInventory().setItemInMainHand(null);
        }

        if (!fresh) {
            LandClaimPlugin.send(p, ChatColor.RED + "That claim block tag was already used (it was probably copied). It has been removed.");
            return true;
        }
        mgr().addBalance(p.getUniqueId(), tag.amount);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        LandClaimPlugin.send(p, ChatColor.GREEN + "+" + tag.amount + " claim blocks! You now have "
                + mgr().getBalance(p.getUniqueId()) + ".");
        return true;
    }

    // ------------------------------------------------------------ interact

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        Action action = e.getAction();

        if (action == Action.PHYSICAL) {
            if (b == null) {
                return;
            }
            Material t = b.getType();
            boolean ok = true;
            if (t == Material.SOIL) {
                ok = mgr().canAny(p, b.getLocation(), ClaimPerm.CROPS, ClaimPerm.BUILD);
            } else if (t.name().contains("PLATE") || t == Material.TRIPWIRE) {
                ok = mgr().canAny(p, b.getLocation(), ClaimPerm.DOORS);
            }
            if (!ok) {
                e.setCancelled(true);
            }
            return;
        }

        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) {
            return;
        }
        boolean mainHand = e.getHand() == EquipmentSlot.HAND;

        if (mainHand && handleTag(e, p)) {
            return;
        }
        if (action != Action.RIGHT_CLICK_BLOCK || b == null) {
            return;
        }
        if (mainHand && ClaimItems.isShovel(e.getItem())) {
            e.setCancelled(true);
            handleSelect(p, b);
            return;
        }

        Material type = b.getType();
        if (type == Material.ENDER_CHEST) {
            return; // your own ender chest is always fine
        }
        ItemStack item = e.getItem();
        ClaimPerm[] need;
        if (item != null && (item.getType() == Material.FLINT_AND_STEEL || item.getType() == Material.FIREBALL)) {
            need = new ClaimPerm[]{ClaimPerm.FIRE_TNT};
        } else if (isContainer(type)) {
            need = new ClaimPerm[]{ClaimPerm.CONTAINERS};
        } else if (isDoorLike(type)) {
            need = new ClaimPerm[]{ClaimPerm.DOORS};
        } else if (CROP_BLOCKS.contains(type) || type == Material.SOUL_SAND) {
            need = new ClaimPerm[]{ClaimPerm.CROPS, ClaimPerm.BUILD};
        } else {
            need = new ClaimPerm[]{ClaimPerm.BUILD};
        }
        if (!check(p, b.getLocation(), mainHand, need)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        firstCorners.remove(id);
        lastDeny.remove(id);
        plugin.getVisuals().cleanup(id);
    }

    // ------------------------------------------------------------ blocks

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Material t = e.getBlock().getType();
        ClaimPerm[] need = CROP_BLOCKS.contains(t)
                ? new ClaimPerm[]{ClaimPerm.CROPS, ClaimPerm.BUILD}
                : new ClaimPerm[]{ClaimPerm.BUILD};
        if (!check(e.getPlayer(), e.getBlock().getLocation(), true, need)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        Location loc = e.getBlock().getLocation();
        Material t = e.getBlock().getType();
        ClaimPerm[] need = CROP_BLOCKS.contains(t)
                ? new ClaimPerm[]{ClaimPerm.CROPS, ClaimPerm.BUILD}
                : new ClaimPerm[]{ClaimPerm.BUILD};
        if (!check(p, loc, true, need)) {
            e.setCancelled(true);
            return;
        }
        if (t == Material.TNT && !check(p, loc, true, ClaimPerm.FIRE_TNT)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        Block target = e.getBlockClicked().getRelative(e.getBlockFace());
        if (!check(e.getPlayer(), target.getLocation(), true, ClaimPerm.BUCKETS)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (!check(e.getPlayer(), e.getBlockClicked().getLocation(), true, ClaimPerm.BUCKETS)) {
            e.setCancelled(true);
        }
    }

    // ------------------------------------------------------------ entities

    private ClaimPerm permForEntity(Entity en) {
        if (en instanceof Hanging || en instanceof ArmorStand) {
            return ClaimPerm.FRAMES;
        }
        if (en instanceof Animals || en instanceof Villager) {
            return ClaimPerm.ANIMALS;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        // stop claim block tags from renaming mobs
        if (ClaimItems.parseTag(p.getInventory().getItemInMainHand()) != null
                || ClaimItems.parseTag(p.getInventory().getItemInOffHand()) != null) {
            e.setCancelled(true);
            return;
        }
        ClaimPerm perm = permForEntity(e.getRightClicked());
        if (perm != null && !check(p, e.getRightClicked().getLocation(), true, perm)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (!check(e.getPlayer(), e.getRightClicked().getLocation(), true, ClaimPerm.FRAMES)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        Player p = playerFrom(e.getRemover());
        if (p != null && !check(p, e.getEntity().getLocation(), true, ClaimPerm.FRAMES)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageEntity(EntityDamageByEntityEvent e) {
        ClaimPerm perm = permForEntity(e.getEntity());
        if (perm == null) {
            return;
        }
        Player p = playerFrom(e.getDamager());
        if (p != null && !check(p, e.getEntity().getLocation(), true, perm)) {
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

    // ------------------------------------------------------------ teleporting in

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        TeleportCause cause = e.getCause();
        if (cause != TeleportCause.ENDER_PEARL && cause != TeleportCause.CHORUS_FRUIT) {
            return;
        }
        if (e.getTo() != null && !check(e.getPlayer(), e.getTo(), true, ClaimPerm.TELEPORT)) {
            e.setCancelled(true);
        }
    }
}
