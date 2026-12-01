package com.landclaim;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A rectangular claim covering every Y level between its X/Z corners. */
public class Claim {

    private final UUID id;
    private final UUID owner;
    private final String world;
    private int minX, minZ, maxX, maxZ;
    private final Set<UUID> trusted = new HashSet<UUID>();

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
    public Set<UUID> getTrusted() { return trusted; }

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

    public boolean isTrusted(UUID uuid) {
        return trusted.contains(uuid);
    }
}
