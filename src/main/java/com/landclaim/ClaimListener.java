package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ClaimListener implements Listener {

    /** Blocks that count as farming: handled by the Crops permission (Place/Break also work). */
    private static final Set<Material> CROP_BLOCKS = EnumSet.copyOf(Arrays.asList(
            Material.CROPS, Material.CARROT, Material.POTATO, Material.BEETROOT_BLOCK,
            Material.NETHER_WARTS, Material.MELON_STEM, Material.PUMPKIN_STEM, Material.SOIL,
            Material.MELON_BLOCK, Material.PUMPKIN, Material.SUGAR_CANE_BLOCK, Material.COCOA));

    private static final Set<Material> CONTAINERS = EnumSet.copyOf(Arrays.asList(
            Material.CHEST, Material.TRAPPED_CHEST, Material.FURNACE, Material.BURNING_FURNACE,
            Material.DISPENSER, Material.DROPPER, Material.HOPPER, Material.BREWING_STAND,
            Material.BEACON, Material.JUKEBOX));

    private static final Set<Material> WORKSTATIONS = EnumSet.copyOf(Arrays.asList(
            Material.WORKBENCH, Material.ANVIL, Material.ENCHANTMENT_TABLE, Material.BED_BLOCK));

    private static final ClaimPerm[] CROPS_OR_PLACE = {ClaimPerm.CROPS, ClaimPerm.PLACE};
    private static final ClaimPerm[] CROPS_OR_BREAK = {ClaimPerm.CROPS, ClaimPerm.BREAK};
    private static final ClaimPerm[] CROPS_ANY = {ClaimPerm.CROPS, ClaimPerm.PLACE, ClaimPerm.BREAK};
    private static final ClaimPerm[] PLACE_OR_BREAK = {ClaimPerm.PLACE, ClaimPerm.BREAK};

    private static final long DEATH_PICKUP_MS = 5 * 60 * 1000L;
    private static final double DEATH_PICKUP_RANGE = 10.0;

    private static class DeathSpot {
        private final Location location;
        private final long time;

        DeathSpot(Location location, long time) {
            this.location = location;
            this.time = time;
        }
    }

    private final LandClaimPlugin plugin;
    private final Map<UUID, Location> firstCorners = new HashMap<UUID, Location>();
    private final Map<UUID, Long> lastDeny = new HashMap<UUID, Long>();
    private final Map<UUID, DeathSpot> deathSpots = new HashMap<UUID, DeathSpot>();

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

    private boolean isSign(Material m) {
        return m == Material.SIGN_POST || m == Material.WALL_SIGN;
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
            plugin.getVisuals().showBorder(p, Collections.singletonList(made),
                    Collections.<Claim>emptyList());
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
                ok = mgr().canAny(p, b.getLocation(), CROPS_OR_BREAK);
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
        } else if (WORKSTATIONS.contains(type)) {
            need = new ClaimPerm[]{ClaimPerm.WORKSTATIONS};
        } else if (isSign(type)) {
            need = new ClaimPerm[]{ClaimPerm.SIGNS};
        } else if (CROP_BLOCKS.contains(type) || type == Material.SOUL_SAND) {
            need = CROPS_ANY;
        } else {
            need = PLACE_OR_BREAK;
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
        deathSpots.remove(id);
        plugin.getVisuals().cleanup(id);
        plugin.getManager().savePlaytime();
    }

    // ------------------------------------------------------------ blocks

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        ClaimPerm[] need = CROP_BLOCKS.contains(e.getBlock().getType())
                ? CROPS_OR_BREAK : new ClaimPerm[]{ClaimPerm.BREAK};
        if (!check(e.getPlayer(), e.getBlock().getLocation(), true, need)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        Location loc = e.getBlock().getLocation();
        Material t = e.getBlock().getType();
        ClaimPerm[] need = CROP_BLOCKS.contains(t) ? CROPS_OR_PLACE : new ClaimPerm[]{ClaimPerm.PLACE};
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

    // ------------------------------------------------------------ items

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        deathSpots.put(e.getEntity().getUniqueId(),
                new DeathSpot(e.getEntity().getLocation(), System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player)) {
            return;
        }
        Player p = (Player) e.getEntity();
        Location at = e.getItem().getLocation();

        // always let people recover their own death drops, even inside someone else's claim
        DeathSpot spot = deathSpots.get(p.getUniqueId());
        if (spot != null && System.currentTimeMillis() - spot.time < DEATH_PICKUP_MS
                && spot.location.getWorld().equals(at.getWorld())
                && spot.location.distanceSquared(at) <= DEATH_PICKUP_RANGE * DEATH_PICKUP_RANGE) {
            return;
        }
        // silent: items sit on the ground, so a message would repeat constantly
        if (!check(p, at, false, ClaimPerm.PICKUP)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!check(e.getPlayer(), e.getPlayer().getLocation(), true, ClaimPerm.DROP)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        Projectile proj = e.getEntity();
        if (proj instanceof EnderPearl || proj instanceof FishHook) {
            return; // pearls are covered by Teleporting; fishing is harmless
        }
        Object shooter = proj.getShooter();
        if (!(shooter instanceof Player)) {
            return;
        }
        Player p = (Player) shooter;
        if (!check(p, p.getLocation(), true, ClaimPerm.PROJECTILES)) {
            e.setCancelled(true);
        }
    }

    // ------------------------------------------------------------ entities and vehicles

    private ClaimPerm permForEntity(Entity en) {
        if (en instanceof Hanging || en instanceof ArmorStand) {
            return ClaimPerm.FRAMES;
        }
        if (en instanceof Animals || en instanceof Villager) {
            return ClaimPerm.ANIMALS;
        }
        if (en instanceof Vehicle) {
            return ClaimPerm.VEHICLES;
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

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleDamage(VehicleDamageEvent e) {
        Player p = playerFrom(e.getAttacker());
        if (p != null && !check(p, e.getVehicle().getLocation(), true, ClaimPerm.VEHICLES)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent e) {
        // horses and pigs are covered by the Animals permission
        if (e.getVehicle() instanceof Animals || !(e.getEntered() instanceof Player)) {
            return;
        }
        if (!check((Player) e.getEntered(), e.getVehicle().getLocation(), true, ClaimPerm.VEHICLES)) {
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
