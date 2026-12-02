package com.landclaim;

import org.bukkit.Material;

/** Things a player can be allowed to do inside someone else's claim. */
public enum ClaimPerm {
    PLACE(Material.GRASS, "Place Blocks", "place blocks in this claim"),
    BREAK(Material.IRON_PICKAXE, "Break Blocks", "break blocks in this claim"),
    CONTAINERS(Material.CHEST, "Containers", "open chests, furnaces and other containers here"),
    DOORS(Material.LEVER, "Doors & Buttons", "use doors, gates, buttons, levers and pressure plates here"),
    WORKSTATIONS(Material.WORKBENCH, "Workstations", "use crafting tables, anvils, enchanting tables and beds here"),
    ANIMALS(Material.WHEAT, "Animals", "hurt, ride and breed animals and villagers here"),
    CROPS(Material.IRON_HOE, "Crops", "plant and harvest crops and walk on farmland here"),
    BUCKETS(Material.BUCKET, "Buckets", "use water and lava buckets here"),
    FRAMES(Material.ITEM_FRAME, "Item Frames", "use item frames, paintings and armor stands here"),
    FIRE_TNT(Material.TNT, "Fire & TNT", "place TNT and light fires here"),
    TELEPORT(Material.ENDER_PEARL, "Teleporting", "teleport in with ender pearls and chorus fruit"),
    PICKUP(Material.HOPPER, "Pick Up Items", "pick up items lying on the ground here"),
    DROP(Material.DROPPER, "Drop Items", "drop items on the ground here"),
    VEHICLES(Material.MINECART, "Vehicles", "use boats and minecarts here"),
    PROJECTILES(Material.BOW, "Projectiles", "shoot arrows and throw snowballs, eggs and potions from here"),
    SIGNS(Material.SIGN, "Signs", "click signs here (shops and sign commands)"),
    ENTER(Material.WOOD_DOOR, "Enter Claim", "walk into this claim");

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
