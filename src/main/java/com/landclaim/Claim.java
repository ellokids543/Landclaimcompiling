package com.landclaim;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A rectangular claim covering every Y level between its X/Z corners. */
public class Claim {

    private final UUID id;
    private final UUID owner;
    private final String world;
    private int minX, minZ, maxX, maxZ;

    /** Message shown to players who enter (uses & color codes). Null = none. */
    private String greeting;

    /** Permissions every non-owner has in this claim. */
    private final EnumSet<ClaimPerm> defaultPerms = EnumSet.noneOf(ClaimPerm.class);
    /** Extra permissions for specific players (on top of the default ones). */
    private final Map<UUID, EnumSet<ClaimPerm>> playerPerms = new HashMap<UUID, EnumSet<ClaimPerm>>();

    public Claim(UUID id, UUID owner, String world, int x1, int z1, int x2, int z2) {
        this.id = id;
        this.owner = owner;
        this.world = world;
        setBounds(x1, z1, x2, z2);
    }

    public void setBounds(int x1, int z1, int x2, int z2) {
        this.minX = Math.min(x1, x2);
        this.maxX = Math.max(x1, x2);
        this.minZ = Math.min(z1, z2);
        this.maxZ = Math.max(z1, z2);
    }

    public UUID getId() { return id; }
    public UUID getOwner() { return owner; }
    public String getWorld() { return world; }
    public int getMinX() { return minX; }
    public int getMinZ() { return minZ; }
    public int getMaxX() { return maxX; }
    public int getMaxZ() { return maxZ; }

    public String getGreeting() { return greeting; }
    public void setGreeting(String greeting) {
        this.greeting = (greeting == null || greeting.trim().isEmpty()) ? null : greeting;
    }

    public int width() { return maxX - minX + 1; }
    public int depth() { return maxZ - minZ + 1; }
    public int area() { return width() * depth(); }

    public boolean contains(String w, int x, int z) {
        return world.equals(w) && x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /** Bounds passed in must already be normalized (min <= max). */
    public boolean overlaps(String w, int x1, int z1, int x2, int z2) {
        return world.equals(w) && x1 <= maxX && x2 >= minX && z1 <= maxZ && z2 >= minZ;
    }

    // ------------------------------------------------------------ permissions

    public EnumSet<ClaimPerm> getDefaultPerms() {
        return defaultPerms;
    }

    public Map<UUID, EnumSet<ClaimPerm>> getPlayerPerms() {
        return playerPerms;
    }

    /** Editable permission set for one player (created if missing). */
    public EnumSet<ClaimPerm> permsOf(UUID player) {
        EnumSet<ClaimPerm> set = playerPerms.get(player);
        if (set == null) {
            set = EnumSet.noneOf(ClaimPerm.class);
            playerPerms.put(player, set);
        }
        return set;
    }

    /** Replaces a player's permissions. An empty set removes their entry. */
    public void setPlayerPerms(UUID player, Set<ClaimPerm> perms) {
        if (perms.isEmpty()) {
            playerPerms.remove(player);
        } else {
            EnumSet<ClaimPerm> copy = EnumSet.noneOf(ClaimPerm.class);
            copy.addAll(perms);
            playerPerms.put(player, copy);
        }
    }

    public boolean allows(UUID player, ClaimPerm perm) {
        if (owner.equals(player)) {
            return true;
        }
        if (defaultPerms.contains(perm)) {
            return true;
        }
        EnumSet<ClaimPerm> set = playerPerms.get(player);
        return set != null && set.contains(perm);
    }
}
