package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Click-to-toggle permissions menu for one claim and one player (or everyone else), plus the greeting. */
public class PermsGui implements Listener {

    // 17 permission icons: two rows of seven and a centered row of three
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 30, 31, 32};
    private static final int SLOT_HEAD = 4;
    private static final int SLOT_GREETING = 46;
    private static final int SLOT_ALL = 49;
    private static final int SLOT_CLOSE = 52;

    private static class Holder implements InventoryHolder {
        private Inventory inventory;
        private UUID claimId;
        private UUID target;      // null = everyone else
        private String targetName;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final LandClaimPlugin plugin;

    public PermsGui(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    /** target == null edits the rules for everyone else. */
    public void open(Player viewer, Claim claim, UUID target, String targetName) {
        Holder holder = new Holder();
        holder.claimId = claim.getId();
        holder.target = target;
        holder.targetName = targetName == null ? "Player" : targetName;

        String title = ChatColor.DARK_GREEN + "Perms: " + (target == null ? "Everyone else" : holder.targetName);
        if (title.length() > 32) {
            title = title.substring(0, 32);
        }
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.inventory = inv;
        render(holder, claim);
        viewer.openInventory(inv);
    }

    private EnumSet<ClaimPerm> editable(Claim claim, UUID target) {
        return target == null ? claim.getDefaultPerms() : claim.permsOf(target);
    }

    private void render(Holder h, Claim claim) {
        Inventory inv = h.inventory;
        EnumSet<ClaimPerm> set = editable(claim, h.target);
        ClaimPerm[] perms = ClaimPerm.values();

        ItemStack filler = plain(Material.STAINED_GLASS_PANE, (short) 7, " ");
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, filler);
        }

        if (h.target == null) {
            inv.setItem(SLOT_HEAD, plain(Material.NETHER_STAR, (short) 0,
                    ChatColor.WHITE + "" + ChatColor.BOLD + "Everyone else",
                    ChatColor.GRAY + "These rules apply to every player",
                    ChatColor.GRAY + "who isn't the owner."));
        } else {
            ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwner(h.targetName);
            meta.setDisplayName(ChatColor.WHITE + "" + ChatColor.BOLD + h.targetName);
            List<String> lore = new ArrayList<String>();
            lore.add(ChatColor.GRAY + "Editing this player's permissions.");
            meta.setLore(lore);
            head.setItemMeta(meta);
            inv.setItem(SLOT_HEAD, head);
        }

        for (int i = 0; i < perms.length && i < SLOTS.length; i++) {
            boolean on = set.contains(perms[i]);
            boolean byDefault = h.target != null && claim.getDefaultPerms().contains(perms[i]);
            inv.setItem(SLOTS[i], permItem(perms[i], on, byDefault, h.target == null));
        }

        inv.setItem(SLOT_GREETING, greetingItem(claim));

        boolean all = set.size() == perms.length;
        ItemStack allItem = new ItemStack(Material.BEDROCK);
        ItemMeta am = allItem.getItemMeta();
        am.setDisplayName((all ? ChatColor.GREEN : ChatColor.RED) + "" + ChatColor.BOLD + "All Permissions");
        List<String> alore = new ArrayList<String>();
        alore.add(ChatColor.GRAY + "Switch every permission on or off at once.");
        alore.add("");
        alore.add(all ? ChatColor.GREEN + "Currently " + ChatColor.BOLD + "ENABLED"
                : ChatColor.RED + "Currently " + ChatColor.BOLD + "DISABLED");
        alore.add("");
        alore.add(ChatColor.YELLOW + "Click to toggle");
        am.setLore(alore);
        if (all) {
            am.addEnchant(Enchantment.DURABILITY, 1, true);
            am.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        allItem.setItemMeta(am);
        inv.setItem(SLOT_ALL, allItem);

        inv.setItem(SLOT_CLOSE, plain(Material.BARRIER, (short) 0, ChatColor.RED + "Close"));
    }

    private ItemStack greetingItem(Claim claim) {
        ItemStack item = new ItemStack(Material.BOOK_AND_QUILL);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "Greeting");
        List<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "Shown to players who enter this claim.");
        lore.add("");
        String greeting = claim.getGreeting();
        lore.add(ChatColor.GRAY + "Current: " + (greeting == null
                ? ChatColor.DARK_GRAY + "none"
                : ChatColor.WHITE + ChatColor.translateAlternateColorCodes('&', greeting)));
        lore.add("");
        lore.add(ChatColor.YELLOW + "Left-click to set it (you type it in chat)");
        lore.add(ChatColor.YELLOW + "Right-click to clear it");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack permItem(ClaimPerm perm, boolean on, boolean byDefault, boolean everyone) {
        ItemStack item = new ItemStack(perm.getIcon());
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName((on ? ChatColor.GREEN : ChatColor.RED) + "" + ChatColor.BOLD + perm.getLabel());

        List<String> lore = new ArrayList<String>();
        lore.add(ChatColor.GRAY + "Lets players " + perm.getDescription() + ".");
        lore.add("");
        lore.add(on ? ChatColor.GREEN + "Currently " + ChatColor.BOLD + "ENABLED"
                : ChatColor.RED + "Currently " + ChatColor.BOLD + "DISABLED");
        if (!on && byDefault) {
            lore.add(ChatColor.GRAY + "(Allowed anyway: it's on for everyone else.)");
        }
        if (perm == ClaimPerm.ENTER && everyone) {
            lore.add(ChatColor.GRAY + "Turn off to make the claim private,");
            lore.add(ChatColor.GRAY + "then give friends Enter in their own menu.");
        }
        lore.add("");
        lore.add(ChatColor.YELLOW + "Click to toggle");
        meta.setLore(lore);

        if (on) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack plain(Material type, short data, String name, String... lore) {
        ItemStack item = new ItemStack(type, 1, data);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        if (lore.length > 0) {
            meta.setLore(Arrays.asList(lore));
        }
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player) || e.getClickedInventory() != e.getInventory()) {
            return;
        }
        Player p = (Player) e.getWhoClicked();
        Holder h = (Holder) e.getInventory().getHolder();
        int slot = e.getRawSlot();

        Claim claim = plugin.getManager().getClaim(h.claimId);
        if (claim == null
                || (!claim.getOwner().equals(p.getUniqueId()) && !p.hasPermission("landclaim.admin"))) {
            p.closeInventory();
            return;
        }
        if (slot == SLOT_CLOSE) {
            p.closeInventory();
            return;
        }

        if (slot == SLOT_GREETING) {
            if (e.isRightClick()) {
                claim.setGreeting(null);
                plugin.getManager().saveClaims();
                render(h, claim);
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1f);
            } else {
                p.closeInventory();
                plugin.getGreeting().prompt(p, claim);
            }
            return;
        }

        EnumSet<ClaimPerm> set = editable(claim, h.target);
        ClaimPerm[] perms = ClaimPerm.values();
        if (slot == SLOT_ALL) {
            if (set.size() == perms.length) {
                set.clear();
            } else {
                set.addAll(Arrays.asList(perms));
            }
        } else {
            int index = -1;
            for (int i = 0; i < SLOTS.length; i++) {
                if (SLOTS[i] == slot) {
                    index = i;
                }
            }
            if (index < 0 || index >= perms.length) {
                return;
            }
            if (!set.add(perms[index])) {
                set.remove(perms[index]);
            }
        }

        plugin.getManager().saveClaims();
        render(h, claim);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1f);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }
}
