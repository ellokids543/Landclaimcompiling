package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ClaimManager {

    private final LandClaimPlugin plugin;
    private final Map<UUID, Claim> claims = new LinkedHashMap<UUID, Claim>();
    /** Claim blocks each player still has available to spend. */
    private final Map<UUID, Integer> balances = new HashMap<UUID, Integer>();
    private final File claimsFile;
    private final File playersFile;

    public ClaimManager(LandClaimPlugin plugin) {
        this.plugin = plugin;
        this.claimsFile = new File(plugin.getDataFolder(), "claims.yml");
        this.playersFile = new File(plugin.getDataFolder(), "players.yml");
    }

    // ------------------------------------------------------------ storage

    public void load() {
        claims.clear();
        balances.clear();

        YamlConfiguration cy = YamlConfiguration.loadConfiguration(claimsFile);
        ConfigurationSection sec = cy.getConfigurationSection("claims");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection c = sec.getConfigurationSection(key);
                try {
                    Claim claim = new Claim(UUID.fromString(key), UUID.fromString(c.getString("owner")),
                            c.getString("world"), c.getInt("x1"), c.getInt("z1"), c.getInt("x2"), c.getInt("z2"));
                    for (String t : c.getStringList("trusted")) {
                        claim.getTrusted().add(UUID.fromString(t));
                    }
                    claims.put(claim.getId(), claim);
                } catch (Exception ex) {
                    plugin.getLogger().warning("Skipping unreadable claim " + key);
                }
            }
        }

        YamlConfiguration py = YamlConfiguration.loadConfiguration(playersFile);
        for (String key : py.getKeys(false)) {
            try {
                balances.put(UUID.fromString(key), py.getInt(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        saveClaims();
        savePlayers();
    }

    private void saveClaims() {
        YamlConfiguration cy = new YamlConfiguration();
        for (Claim c : claims.values()) {
            String p = "claims." + c.getId() + ".";
            cy.set(p + "owner", c.getOwner().toString());
            cy.set(p + "world", c.getWorld());
            cy.set(p + "x1", c.getMinX());
            cy.set(p + "z1", c.getMinZ());
            cy.set(p + "x2", c.getMaxX());
            cy.set(p + "z2", c.getMaxZ());
            List<String> trusted = new ArrayList<String>();
            for (UUID u : c.getTrusted()) {
                trusted.add(u.toString());
            }
            cy.set(p + "trusted", trusted);
        }
        try {
            plugin.getDataFolder().mkdirs();
            cy.save(claimsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save claims.yml: " + e.getMessage());
        }
    }

    private void savePlayers() {
        YamlConfiguration py = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> e : balances.entrySet()) {
            py.set(e.getKey().toString(), e.getValue());
        }
        try {
            plugin.getDataFolder().mkdirs();
            py.save(playersFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save players.yml: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ claim blocks

    /** Claim blocks the player still has to spend. */
    public int getBalance(UUID id) {
        Integer b = balances.get(id);
        if (b == null) {
            b = plugin.getConfig().getInt("starting-claim-blocks", 100);
            balances.put(id, b);
            savePlayers();
        }
        return b;
    }

    public void setBalance(UUID id, int value) {
        balances.put(id, Math.max(0, value));
        savePlayers();
    }

    public void addBalance(UUID id, int amount) {
        setBalance(id, getBalance(id) + amount);
    }

    /** Claim blocks currently locked up in the player's claims. */
    public int getUsed(UUID owner) {
        int used = 0;
        for (Claim c : claimsOf(owner)) {
            used += c.area();
        }
        return used;
    }

    // ------------------------------------------------------------ lookups

    public Collection<Claim> getAllClaims() {
        return claims.values();
    }

    public List<Claim> claimsOf(UUID owner) {
        List<Claim> list = new ArrayList<Claim>();
        for (Claim c : claims.values()) {
            if (c.getOwner().equals(owner)) {
                list.add(c);
            }
        }
        return list;
    }

    public Claim getClaimAt(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return null;
        }
        String world = loc.getWorld().getName();
        int x = loc.getBlockX();
        int z = loc.getBlockZ();
        for (Claim c : claims.values()) {
            if (c.contains(world, x, z)) {
                return c;
            }
        }
        return null;
    }

    private Claim findOverlap(String world, int x1, int z1, int x2, int z2, Claim ignore) {
        for (Claim c : claims.values()) {
            if (c != ignore && c.overlaps(world, x1, z1, x2, z2)) {
                return c;
            }
        }
        return null;
    }

    public boolean canBuild(Player p, Location loc) {
        Claim c = getClaimAt(loc);
        if (c == null) {
            return true;
        }
        UUID id = p.getUniqueId();
        if (c.getOwner().equals(id) || c.isTrusted(id)) {
            return true;
        }
        return p.hasPermission("landclaim.bypass");
    }

    public String ownerName(Claim c) {
        String name = Bukkit.getOfflinePlayer(c.getOwner()).getName();
        return name == null ? "someone" : name;
    }

    // ------------------------------------------------------------ create / expand / delete

    public void createClaim(Player p, Location a, Location b) {
        int x1 = Math.min(a.getBlockX(), b.getBlockX());
        int x2 = Math.max(a.getBlockX(), b.getBlockX());
        int z1 = Math.min(a.getBlockZ(), b.getBlockZ());
        int z2 = Math.max(a.getBlockZ(), b.getBlockZ());
        int width = x2 - x1 + 1;
        int depth = z2 - z1 + 1;
        String world = a.getWorld().getName();
        UUID id = p.getUniqueId();

        int min = plugin.getConfig().getInt("min-claim-size", 5);
        if (width < min || depth < min) {
            LandClaimPlugin.send(p, ChatColor.RED + "That claim is too small. Minimum is " + min + "x" + min
                    + " (yours was " + width + "x" + depth + ").");
            return;
        }

        int maxClaims = plugin.getConfig().getInt("max-claims-per-player", 5);
        if (maxClaims > 0 && claimsOf(id).size() >= maxClaims && !p.hasPermission("landclaim.bypass")) {
            LandClaimPlugin.send(p, ChatColor.RED + "You already own the maximum of " + maxClaims
                    + " claims. Delete one with /claim delete.");
            return;
        }

        Claim over = findOverlap(world, x1, z1, x2, z2, null);
        if (over != null) {
            LandClaimPlugin.send(p, ChatColor.RED + "That area overlaps a claim owned by " + ownerName(over) + ".");
            return;
        }

        int cost = width * depth;
        int balance = getBalance(id);
        if (cost > balance) {
            LandClaimPlugin.send(p, ChatColor.RED + "You need " + cost + " claim blocks for that claim but only have "
                    + balance + " (" + (cost - balance) + " short).");
            return;
        }

        Claim claim = new Claim(UUID.randomUUID(), id, world, x1, z1, x2, z2);
        claims.put(claim.getId(), claim);
        balances.put(id, balance - cost);
        save();

        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        LandClaimPlugin.send(p, ChatColor.GREEN + "Claim created! Size " + width + "x" + depth + " (cost " + cost
                + " blocks). Claim blocks remaining: " + (balance - cost) + ".");
    }

    /**
     * Pushes one edge of the claim outward. dirX/dirZ is the edge direction (-1, 0 or 1).
     * Returns an error message, or null on success.
     */
    public String expandClaim(Claim c, int dirX, int dirZ, int amount) {
        int x1 = c.getMinX(), z1 = c.getMinZ(), x2 = c.getMaxX(), z2 = c.getMaxZ();
        if (dirX == 1) x2 += amount;
        if (dirX == -1) x1 -= amount;
        if (dirZ == 1) z2 += amount;
        if (dirZ == -1) z1 -= amount;

        int newArea = (x2 - x1 + 1) * (z2 - z1 + 1);
        int cost = newArea - c.area();
        int balance = getBalance(c.getOwner());
        if (cost > balance) {
            return "That needs " + cost + " claim blocks but you only have " + balance + ".";
        }
        Claim over = findOverlap(c.getWorld(), x1, z1, x2, z2, c);
        if (over != null) {
            return "Expanding that way would overlap a claim owned by " + ownerName(over) + ".";
        }
        c.setBounds(x1, z1, x2, z2);
        balances.put(c.getOwner(), balance - cost);
        save();
        return null;
    }

    /** Removes a claim and refunds its area to the owner (if enabled). Returns blocks refunded. */
    public int deleteClaim(Claim c) {
        claims.remove(c.getId());
        int refund = 0;
        if (plugin.getConfig().getBoolean("refund-on-delete", true)) {
            refund = c.area();
            balances.put(c.getOwner(), getBalance(c.getOwner()) + refund);
        }
        save();
        return refund;
    }
}
