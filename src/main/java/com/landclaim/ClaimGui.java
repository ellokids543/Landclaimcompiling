package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Chest-style menu showing the player's claim block totals. */
public class ClaimGui implements Listener {

    private static final int SLOT_REMAINING = 10;
    private static final int SLOT_USED = 12;
    private static final int SLOT_TOTAL = 14;
    private static final int SLOT_CLAIMS = 16;
    private static final int SLOT_HELP = 22;
    private static final int SLOT_CLOSE = 26;

    private static class GuiHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final LandClaimPlugin plugin;

    public ClaimGui(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player p) {
        ClaimManager mgr = plugin.getManager();
        UUID id = p.getUniqueId();
        int remaining = mgr.getBalance(id);
        int used = mgr.getUsed(id);
        List<Claim> claims = mgr.claimsOf(id);

        GuiHolder holder = new GuiHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_GREEN + "Your Claim Blocks");
        holder.inventory = inv;

        ItemStack filler = item(Material.STAINED_GLASS_PANE, (short) 7, " ");
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, filler);
        }

        inv.setItem(SLOT_REMAINING, item(Material.EMERALD, (short) 0,
                ChatColor.GREEN + "" + ChatColor.BOLD + "Remaining: " + remaining,
                ChatColor.GRAY + "Claim blocks you can still spend",
                ChatColor.GRAY + "on new claims or expanding."));

        inv.setItem(SLOT_USED, item(Material.CLAY_BRICK, (short) 0,
                ChatColor.GOLD + "" + ChatColor.BOLD + "In use: " + used,
                ChatColor.GRAY + "Locked up in your " + claims.size() + " claim(s).",
                ChatColor.GRAY + "Deleting a claim refunds its blocks."));

        inv.setItem(SLOT_TOTAL, item(Material.GOLD_INGOT, (short) 0,
                ChatColor.YELLOW + "" + ChatColor.BOLD + "Total: " + (remaining + used),
                ChatColor.GRAY + "Remaining + in use."));

        List<String> claimLore = new ArrayList<String>();
        if (claims.isEmpty()) {
            claimLore.add(ChatColor.GRAY + "You don't own any claims yet.");
        } else {
            int shown = 0;
            for (Claim c : claims) {
                if (shown++ >= 8) {
                    claimLore.add(ChatColor.GRAY + "... and " + (claims.size() - 8) + " more (/claim list)");
                    break;
                }
                claimLore.add(ChatColor.GRAY + "" + c.getWorld() + ": " + c.getMinX() + "," + c.getMinZ()
                        + " to " + c.getMaxX() + "," + c.getMaxZ() + " (" + c.width() + "x" + c.depth() + ")");
            }
        }
        inv.setItem(SLOT_CLAIMS, item(Material.MAP, (short) 0,
                ChatColor.AQUA + "" + ChatColor.BOLD + "Your claims: " + claims.size(),
                claimLore.toArray(new String[0])));

        inv.setItem(SLOT_HELP, item(Material.GOLD_SPADE, (short) 0,
                ChatColor.WHITE + "" + ChatColor.BOLD + "How to claim",
                ChatColor.GRAY + "1. Hold a Claim Shovel",
                ChatColor.GRAY + "2. Right-click one corner",
                ChatColor.GRAY + "3. Right-click the opposite corner",
                ChatColor.GRAY + "Use /claim help for all commands."));

        inv.setItem(SLOT_CLOSE, item(Material.BARRIER, (short) 0, ChatColor.RED + "Close"));

        p.openInventory(inv);
    }

    private ItemStack item(Material type, short data, String name, String... lore) {
        ItemStack stack = new ItemStack(type, 1, data);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        if (lore != null && lore.length > 0) {
            List<String> lines = new ArrayList<String>();
            for (String l : lore) {
                lines.add(l);
            }
            meta.setLore(lines);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof GuiHolder) {
            e.setCancelled(true);
            if (e.getRawSlot() == SLOT_CLOSE) {
                e.getWhoClicked().closeInventory();
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof GuiHolder) {
            e.setCancelled(true);
        }
    }
}
