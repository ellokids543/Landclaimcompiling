package com.landclaim;

import org.bukkit.Material;

/** Things a player can be allowed to do inside someone else's claim. */
public enum ClaimPerm {
    BUILD(Material.GRASS, "Build", "place and break blocks"),
    CONTAINERS(Material.CHEST, "Containers", "open chests, furnaces and other containers"),
    DOORS(Material.LEVER, "Doors & Buttons", "use doors, gates, buttons, levers and pressure plates"),
    ANIMALS(Material.WHEAT, "Animals", "hurt, ride and breed animals and villagers"),
    CROPS(Material.IRON_HOE, "Crops", "plant and harvest crops and walk on farmland"),
    BUCKETS(Material.BUCKET, "Buckets", "use water and lava buckets"),
    FRAMES(Material.ITEM_FRAME, "Item Frames", "use item frames, paintings and armor stands"),
    FIRE_TNT(Material.TNT, "Fire & TNT", "place TNT and light fires"),
    TELEPORT(Material.ENDER_PEARL, "Teleporting", "teleport in with ender pearls and chorus fruit");

    private final Material icon;
    private final String label;
    private final String description;

    ClaimPerm(Material icon, String label, String description) {
        this.icon = icon;
        this.label = label;
        this.description = description;
    }

    public Material getIcon() { return icon; }
    public String getLabel() { return label; }
    public String getDescription() { return description; }

    public static ClaimPerm fromName(String name) {
        try {
            return valueOf(name.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
