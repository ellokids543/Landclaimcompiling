package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ClaimManager {

    private final LandClaimPlugin plugin;
    private final Map<UUID, Claim> claims = new LinkedHashMap<UUID, Claim>();
    /** Claim blocks each player still has available to spend. */
    private final Map<UUID, Integer> balances = new HashMap<UUID, Integer>();
    /** IDs of claim block tags that were already redeemed. */
    private final Set<String> usedTags = new HashSet<String>();
    /** Seconds of playtime each player has toward their next hourly claim block award. */
    private final Map<UUID, Integer> playSeconds = new HashMap<UUID, Integer>();
    private int playtimeSaveTicker = 0;
    private final File claimsFile;
    private final File playersFile;
    private final File tagsFile;
    private final File playtimeFile;

    public ClaimManager(LandClaimPlugin plugin) {
        this.plugin = plugin;
        this.claimsFile = new File(plugin.getDataFolder(), "claims.yml");
        this.playersFile = new File(plugin.getDataFolder(), "players.yml");
        this.tagsFile = new File(plugin.getDataFolder(), "usedtags.yml");
        this.playtimeFile = new File(plugin.getDataFolder(), "playtime.yml");
    }

    // ------------------------------------------------------------ storage

    public void load() {
        claims.clear();
        balances.clear();
        usedTags.clear();
        playSeconds.clear();

        YamlConfiguration cy = YamlConfiguration.loadConfiguration(claimsFile);
        ConfigurationSection sec = cy.getConfigurationSection("claims");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection c = sec.getConfigurationSection(key);
                try {
                    Claim claim = new Claim(UUID.fromString(key), UUID.fromString(c.getString("owner")),
                            c.getString("world"), c.getInt("x1"), c.getInt("z1"), c.getInt("x2"), c.getInt("z2"));
                    claim.setGreeting(c.getString("greeting"));

                    // claims saved before 1.2 had no "enter" permission and no split Place/Break
                    boolean old = c.getInt("perms.v", 0) < 2;
                    addPerms(c.getStringList("perms.default"), claim.getDefaultPerms());
                    if (old) {
                        claim.getDefaultPerms().add(ClaimPerm.ENTER);
                    }
                    ConfigurationSection players = c.getConfigurationSection("perms.players");
                    if (players != null) {
                        for (String uuid : players.getKeys(false)) {
                            List<String> saved = players.getStringList(uuid);
                            EnumSet<ClaimPerm> set = EnumSet.noneOf(ClaimPerm.class);
                            if (old && saved.size() >= 9) {
                                set.addAll(EnumSet.allOf(ClaimPerm.class)); // was "everything" in the old version
                            } else {
                                addPerms(saved, set);
                            }
                            claim.setPlayerPerms(UUID.fromString(uuid), set);
                        }
                    }
                    // claims saved by version 1.0 had a plain "trusted" list: give those players everything
                    for (String t : c.getStringList("trusted")) {
                        claim.setPlayerPerms(UUID.fromString(t), EnumSet.allOf(ClaimPerm.class));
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

        YamlConfiguration ty = YamlConfiguration.loadConfiguration(tagsFile);
        usedTags.addAll(ty.getStringList("used"));

        YamlConfiguration pt = YamlConfiguration.loadConfiguration(playtimeFile);
        for (String key : pt.getKeys(false)) {
            try {
                playSeconds.put(UUID.fromString(key), pt.getInt(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    /** Reads permission names, turning the old single "BUILD" into Place + Break. */
    private void addPerms(List<String> names, Set<ClaimPerm> out) {
        for (String name : names) {
            if (name.equalsIgnoreCase("BUILD")) {
                out.add(ClaimPerm.PLACE);
                out.add(ClaimPerm.BREAK);
                continue;
            }
            ClaimPerm perm = ClaimPerm.fromName(name);
            if (perm != null) {
                out.add(perm);
            }
        }
    }

    public void save() {
        saveClaims();
        savePlayers();
    }

    public void saveClaims() {
        YamlConfiguration cy = new YamlConfiguration();
        for (Claim c : claims.values()) {
            String p = "claims." + c.getId() + ".";
            cy.set(p + "owner", c.getOwner().toString());
            cy.set(p + "world", c.getWorld());
            cy.set(p + "x1", c.getMinX());
            cy.set(p + "z1", c.getMinZ());
            cy.set(p + "x2", c.getMaxX());
            cy.set(p + "z2", c.getMaxZ());
            cy.set(p + "greeting", c.getGreeting());
            cy.set(p + "perms.v", 2);
            cy.set(p + "perms.default", names(c.getDefaultPerms()));
            for (Map.Entry<UUID, EnumSet<ClaimPerm>> e : c.getPlayerPerms().entrySet()) {
                if (!e.getValue().isEmpty()) {
                    cy.set(p + "perms.players." + e.getKey(), names(e.getValue()));
                }
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            cy.save(claimsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save claims.yml: " + e.getMessage());
        }
    }

    private List<String> names(Collection<ClaimPerm> perms) {
        List<String> list = new ArrayList<String>();
        for (ClaimPerm perm : perms) {
            list.add(perm.name());
        }
        return list;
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

    private void saveTags() {
        YamlConfiguration ty = new YamlConfiguration();
        ty.set("used", new ArrayList<String>(usedTags));
        try {
            plugin.getDataFolder().mkdirs();
            ty.save(tagsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save usedtags.yml: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ claim block tags

    /** Marks a tag ID as used. Returns false if it was already used (a duplicate). */
    public boolean redeemTag(String id) {
        if (usedTags.contains(id)) {
            return false;
        }
        usedTags.add(id);
        saveTags();
        return true;
    }

    // ------------------------------------------------------------ playtime rewards

    /** Called every minute: adds time for every online player and pays out claim blocks per full hour. */
    public void tickPlaytime(int seconds) {
        int perHour = plugin.getConfig().getInt("playtime-blocks-per-hour", 100);
        if (perHour <= 0) {
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            Integer current = playSeconds.get(id);
            int total = (current == null ? 0 : current) + seconds;
            int hours = total / 3600;
            playSeconds.put(id, total % 3600);
            if (hours > 0) {
                int blocks = hours * perHour;
                addBalance(id, blocks);
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                LandClaimPlugin.send(p, ChatColor.GREEN + "+" + blocks + " claim blocks for playing "
                        + (hours == 1 ? "an hour" : hours + " hours") + "! You now have " + getBalance(id) + ".");
            }
        }
        if (++playtimeSaveTicker >= 5) {
            playtimeSaveTicker = 0;
            savePlaytime();
        }
    }

    public void savePlaytime() {
        YamlConfiguration pt = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> e : playSeconds.entrySet()) {
            pt.set(e.getKey().toString(), e.getValue());
        }
        try {
            plugin.getDataFolder().mkdirs();
            pt.save(playtimeFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save playtime.yml: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ claim blocks

    /** Claim blocks the player still has to spend. */
    public int getBalance(UUID id) {
        Integer b = balances.get(id);
        if (b == null) {
            b = plugin.getConfig().getInt("starting-claim-blocks", 500);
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

    public Claim getClaim(UUID id) {
        return claims.get(id);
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

    /** True if the player may do ANY of the given things at this location. */
    public boolean canAny(Player p, Location loc, ClaimPerm... perms) {
        Claim c = getClaimAt(loc);
        if (c == null) {
            return true;
        }
        UUID id = p.getUniqueId();
        if (c.getOwner().equals(id) || p.hasPermission("landclaim.bypass")) {
            return true;
        }
        for (ClaimPerm perm : perms) {
            if (c.allows(id, perm)) {
                return true;
            }
        }
        return false;
    }

    public String ownerName(Claim c) {
        String name = Bukkit.getOfflinePlayer(c.getOwner()).getName();
        return name == null ? "someone" : name;
    }

    /** Players with the most claimed land, biggest first. */
    public List<Map.Entry<UUID, Integer>> topOwners(int limit) {
        Map<UUID, Integer> totals = new HashMap<UUID, Integer>();
        for (Claim c : claims.values()) {
            Integer t = totals.get(c.getOwner());
            totals.put(c.getOwner(), (t == null ? 0 : t) + c.area());
        }
        List<Map.Entry<UUID, Integer>> list = new ArrayList<Map.Entry<UUID, Integer>>(totals.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<UUID, Integer>>() {
            @Override
            public int compare(Map.Entry<UUID, Integer> a, Map.Entry<UUID, Integer> b) {
                return b.getValue() - a.getValue();
            }
        });
        if (list.size() > limit) {
            return new ArrayList<Map.Entry<UUID, Integer>>(list.subList(0, limit));
        }
        return list;
    }

    // ------------------------------------------------------------ worlds & spawn

    public boolean isWorldEnabled(String world) {
        List<String> list = plugin.getConfig().isList("enabled-worlds")
                ? plugin.getConfig().getStringList("enabled-worlds")
                : Arrays.asList("world");
        for (String w : list) {
            if (w.equalsIgnoreCase(world)) {
                return true;
            }
        }
        return false;
    }

    private int spawnRadius() {
        return plugin.getConfig().getInt("spawn-buffer-radius", 2000);
    }

    /** True if any part of the rectangle is within the spawn buffer radius. */
    private boolean tooCloseToSpawn(World world, int x1, int z1, int x2, int z2) {
        int radius = spawnRadius();
        if (radius <= 0 || world == null) {
            return false;
        }
        Location spawn = world.getSpawnLocation();
        double nearX = Math.max(x1, Math.min(spawn.getX(), x2));
        double nearZ = Math.max(z1, Math.min(spawn.getZ(), z2));
        double dx = spawn.getX() - nearX;
        double dz = spawn.getZ() - nearZ;
        return dx * dx + dz * dz < (double) radius * radius;
    }

    // ------------------------------------------------------------ create / expand / delete

    /** Creates the claim and returns it, or returns null (after telling the player why). */
    public Claim createClaim(Player p, Location a, Location b) {
        int x1 = Math.min(a.getBlockX(), b.getBlockX());
        int x2 = Math.max(a.getBlockX(), b.getBlockX());
        int z1 = Math.min(a.getBlockZ(), b.getBlockZ());
        int z2 = Math.max(a.getBlockZ(), b.getBlockZ());
        int width = x2 - x1 + 1;
        int depth = z2 - z1 + 1;
        String world = a.getWorld().getName();
        UUID id = p.getUniqueId();
        boolean bypass = p.hasPermission("landclaim.bypass");

        if (!isWorldEnabled(world)) {
            LandClaimPlugin.send(p, ChatColor.RED + "Claims aren't enabled in this world.");
            return null;
        }

        int min = plugin.getConfig().getInt("min-claim-size", 5);
        if (width < min || depth < min) {
            LandClaimPlugin.send(p, ChatColor.RED + "That claim is too small. Minimum is " + min + "x" + min
                    + " (yours was " + width + "x" + depth + ").");
            return null;
        }

        int maxClaims = plugin.getConfig().getInt("max-claims-per-player", 5);
        if (maxClaims > 0 && claimsOf(id).size() >= maxClaims && !bypass) {
            LandClaimPlugin.send(p, ChatColor.RED + "You already own the maximum of " + maxClaims
                    + " claims. Delete one with /claim delete.");
            return null;
        }

        if (!bypass && tooCloseToSpawn(a.getWorld(), x1, z1, x2, z2)) {
            LandClaimPlugin.send(p, ChatColor.RED + "You can't claim within " + spawnRadius() + " blocks of spawn.");
            return null;
        }

        Claim over = findOverlap(world, x1, z1, x2, z2, null);
        if (over != null) {
            LandClaimPlugin.send(p, ChatColor.RED + "That area overlaps a claim owned by " + ownerName(over) + ".");
            return null;
        }

        int cost = width * depth;
        int balance = getBalance(id);
        if (cost > balance) {
            LandClaimPlugin.send(p, ChatColor.RED + "You need " + cost + " claim blocks for that claim but only have "
                    + balance + " (" + (cost - balance) + " short).");
            return null;
        }

        Claim claim = new Claim(UUID.randomUUID(), id, world, x1, z1, x2, z2);
        claim.getDefaultPerms().add(ClaimPerm.ENTER); // anyone may walk in until the owner turns this off
        claims.put(claim.getId(), claim);
        balances.put(id, balance - cost);
        save();

        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        LandClaimPlugin.send(p, ChatColor.GREEN + "Claim created! Size " + width + "x" + depth + " (cost " + cost
                + " blocks). Claim blocks remaining: " + (balance - cost) + ".");
        return claim;
    }

    /**
     * Pushes one edge of the claim outward. dirX/dirZ is the edge direction (-1, 0 or 1).
     * Returns an error message, or null on success.
     */
    public String expandClaim(Player p, Claim c, int dirX, int dirZ, int amount) {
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
        if (!p.hasPermission("landclaim.bypass") && tooCloseToSpawn(Bukkit.getWorld(c.getWorld()), x1, z1, x2, z2)) {
            return "You can't claim within " + spawnRadius() + " blocks of spawn.";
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
