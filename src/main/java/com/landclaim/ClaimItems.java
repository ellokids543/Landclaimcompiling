package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;

public final class ClaimItems {

    public static final String SHOVEL_NAME = ChatColor.GOLD + "" + ChatColor.BOLD + "Claim Shovel";

    private ClaimItems() {}

    public static ItemStack createShovel() {
        ItemStack item = new ItemStack(Material.GOLD_SPADE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(SHOVEL_NAME);
        meta.setLore(Arrays.asList(
                ChatColor.YELLOW + "Right-click one corner,",
                ChatColor.YELLOW + "then right-click the opposite corner",
                ChatColor.YELLOW + "to create a land claim."));
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isShovel(ItemStack item) {
        return item != null
                && item.getType() == Material.GOLD_SPADE
                && item.hasItemMeta()
                && SHOVEL_NAME.equals(item.getItemMeta().getDisplayName());
    }
}
