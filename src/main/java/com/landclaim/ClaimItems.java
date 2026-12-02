package com.landclaim;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public final class ClaimItems {

    public static final String SHOVEL_NAME = ChatColor.GOLD + "" + ChatColor.BOLD + "Claim Shovel";

    private ClaimItems() {}

    // ------------------------------------------------------------ shovel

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

    // ------------------------------------------------------------ claim block tags

    /** What a claim block tag is worth and its one-time ID. */
    public static final class TagData {
        public final String id;
        public final int amount;

        TagData(String id, int amount) {
            this.id = id;
            this.amount = amount;
        }
    }

    /**
     * Makes an enchanted name tag worth {@code amount} claim blocks. Each tag has its own random ID
     * hidden in the last lore line, so a copied tag can only be redeemed once.
     * The amount and ID live in the lore (not the name) so renaming the tag in an anvil changes nothing.
     */
    public static ItemStack createTag(int amount) {
        ItemStack item = new ItemStack(Material.NAME_TAG);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "Claim Block Tag " + ChatColor.GRAY + "(+" + amount + ")");

        String id = UUID.randomUUID().toString().replace("-", "");
        String hex = id + String.format("%04x", amount);

        List<String> lore = new ArrayList<String>();
        lore.add(ChatColor.YELLOW + "Right-click to receive " + amount + " claim blocks.");
        lore.add(ChatColor.GRAY + "Single use. You can trade it.");
        lore.add(hide(hex));
        meta.setLore(lore);

        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    /** Returns the tag's ID and value, or null if this isn't one of our tags. */
    public static TagData parseTag(ItemStack item) {
        if (item == null || item.getType() != Material.NAME_TAG || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasLore()) {
            return null;
        }
        List<String> lore = meta.getLore();
        String line = lore.get(lore.size() - 1);
        if (line.length() != 72) {
            return null;
        }
        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < line.length(); i += 2) {
            if (line.charAt(i) != ChatColor.COLOR_CHAR) {
                return null;
            }
            char c = line.charAt(i + 1);
            if (Character.digit(c, 16) < 0) {
                return null;
            }
            hex.append(c);
        }
        try {
            int amount = Integer.parseInt(hex.substring(32), 16);
            if (amount <= 0) {
                return null;
            }
            return new TagData(hex.substring(0, 32), amount);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Writes hex digits as color codes, which the client doesn't display. */
    private static String hide(String hex) {
        StringBuilder sb = new StringBuilder();
        for (char c : hex.toCharArray()) {
            sb.append(ChatColor.COLOR_CHAR).append(c);
        }
        return sb.toString();
    }
}
