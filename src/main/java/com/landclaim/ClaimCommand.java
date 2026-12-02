package com.landclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ClaimCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER_SUBS = Arrays.asList(
            "help", "gui", "blocks", "list", "info", "delete", "trust", "untrust", "expand", "cancel",
            "see", "unsee", "perms", "top");
    private static final List<String> ADMIN_SUBS = Arrays.asList(
            "shovel", "addblocks", "takeblocks", "setblocks", "tag10", "tag50", "tag100");

    private final LandClaimPlugin plugin;

    public ClaimCommand(LandClaimPlugin plugin) {
        this.plugin = plugin;
    }

    private ClaimManager mgr() {
        return plugin.getManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(sender);
            return true;
        }
        String sub = args[0].toLowerCase();

        if (ADMIN_SUBS.contains(sub) && !sender.hasPermission("landclaim.admin")) {
            LandClaimPlugin.send(sender, ChatColor.RED + "You don't have permission to do that.");
            return true;
        }
        if (PLAYER_SUBS.contains(sub) && !sender.hasPermission("landclaim.use")) {
            LandClaimPlugin.send(sender, ChatColor.RED + "You don't have permission to do that.");
            return true;
        }

        if (sub.equals("gui")) {
            Player p = needPlayer(sender);
            if (p != null) plugin.getGui().open(p);
        } else if (sub.equals("blocks")) {
            blocks(sender, args);
        } else if (sub.equals("list")) {
            list(sender);
        } else if (sub.equals("info")) {
            info(sender);
        } else if (sub.equals("delete")) {
            delete(sender);
        } else if (sub.equals("trust")) {
            trust(sender, args, true);
        } else if (sub.equals("untrust")) {
            trust(sender, args, false);
        } else if (sub.equals("expand")) {
            expand(sender, args);
        } else if (sub.equals("cancel")) {
            Player p = needPlayer(sender);
            if (p != null) {
                plugin.getListener().clearSelection(p);
                LandClaimPlugin.send(p, ChatColor.YELLOW + "Corner selection cleared.");
            }
        } else if (sub.equals("see")) {
            see(sender);
        } else if (sub.equals("unsee")) {
            Player p = needPlayer(sender);
            if (p != null) {
                plugin.getVisuals().hideBorder(p);
                LandClaimPlugin.send(p, ChatColor.YELLOW + "Claim borders hidden.");
            }
        } else if (sub.equals("perms")) {
            perms(sender, args);
        } else if (sub.equals("top")) {
            top(sender);
        } else if (sub.equals("shovel")) {
            shovel(sender, args);
        } else if (sub.equals("tag10") || sub.equals("tag50") || sub.equals("tag100")) {
            giveTag(sender, args, Integer.parseInt(sub.substring(3)));
        } else if (sub.equals("addblocks") || sub.equals("takeblocks") || sub.equals("setblocks")) {
            adjustBlocks(sender, sub, args);
        } else {
            LandClaimPlugin.send(sender, ChatColor.RED + "Unknown subcommand. Try /claim help");
        }
        return true;
    }

    // ------------------------------------------------------------ helpers

    private Player needPlayer(CommandSender sender) {
        if (sender instanceof Player) {
            return (Player) sender;
        }
        LandClaimPlugin.send(sender, ChatColor.RED + "Only players can use that command.");
        return null;
    }

    @SuppressWarnings("deprecation")
    private OfflinePlayer findPlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        return off.hasPlayedBefore() ? off : null;
    }

    private boolean isAdmin(CommandSender s) {
        return s.hasPermission("landclaim.admin");
    }

    private String nameOf(UUID id) {
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? id.toString() : n;
    }

    // ------------------------------------------------------------ help

    private void help(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "=== LandClaim Help ===");
        line(s, "/claim help", "Show this list");
        line(s, "/claim gui", "Open the menu showing your claim blocks");
        line(s, "/claim blocks", "Show your claim blocks in chat");
        line(s, "/claim list", "List your claims");
        line(s, "/claim info", "Info about the claim you're standing in");
        line(s, "/claim see / unsee", "Show or hide nearby claim borders");
        line(s, "/claim perms [player]", "Open the permissions menu (no name = everyone else; also sets your greeting)");
        line(s, "/claim perms copy <from> <to>", "Give one player another player's permissions");
        line(s, "/claim trust <player>", "Give a player every permission");
        line(s, "/claim untrust <player>", "Remove a player's permissions");
        line(s, "/claim expand <amount>", "Push your claim edge out in the direction you face");
        line(s, "/claim delete", "Delete the claim you're standing in (refunds blocks)");
        line(s, "/claim top", "Who owns the most land");
        line(s, "/claim cancel", "Clear a half-made corner selection");
        s.sendMessage(ChatColor.GRAY + "To claim land: hold a Claim Shovel, right-click one corner, then the opposite corner.");
        if (isAdmin(s)) {
            s.sendMessage(ChatColor.RED + "--- Admin ---");
            line(s, "/claim shovel [player]", "Get (or give) the golden Claim Shovel");
            line(s, "/claim tag10|tag50|tag100 [player]", "Give a Claim Block Tag worth that many blocks");
            line(s, "/claim addblocks <player> <amount>", "Give claim blocks");
            line(s, "/claim takeblocks <player> <amount>", "Remove claim blocks");
            line(s, "/claim setblocks <player> <amount>", "Set remaining claim blocks");
            line(s, "/claim blocks <player>", "Check another player's blocks");
        }
    }

    private void line(CommandSender s, String cmd, String desc) {
        s.sendMessage(ChatColor.YELLOW + cmd + ChatColor.GRAY + " - " + desc);
    }

    // ------------------------------------------------------------ player commands

    private void blocks(CommandSender sender, String[] args) {
        UUID id;
        String who;
        boolean self = true;
        if (args.length >= 2) {
            if (!isAdmin(sender)) {
                LandClaimPlugin.send(sender, ChatColor.RED + "Only admins can check other players.");
                return;
            }
            OfflinePlayer t = findPlayer(args[1]);
            if (t == null) {
                LandClaimPlugin.send(sender, ChatColor.RED + "Player not found: " + args[1]);
                return;
            }
            id = t.getUniqueId();
            who = t.getName();
            self = false;
        } else {
            Player p = needPlayer(sender);
            if (p == null) return;
            id = p.getUniqueId();
            who = p.getName();
        }
        int remaining = mgr().getBalance(id);
        int used = mgr().getUsed(id);
        LandClaimPlugin.send(sender, ChatColor.GREEN + (self ? "You have " : who + " has ") + remaining
                + " claim blocks remaining " + ChatColor.GRAY + "(" + used + " in use, " + (remaining + used) + " total)");
    }

    private void list(CommandSender sender) {
        Player p = needPlayer(sender);
        if (p == null) return;
        List<Claim> claims = mgr().claimsOf(p.getUniqueId());
        if (claims.isEmpty()) {
            LandClaimPlugin.send(p, ChatColor.YELLOW + "You don't own any claims yet.");
            return;
        }
        p.sendMessage(ChatColor.GOLD + "Your claims (" + claims.size() + "):");
        int n = 1;
        for (Claim c : claims) {
            p.sendMessage(ChatColor.YELLOW + "" + n++ + ". " + ChatColor.GRAY + c.getWorld() + " "
                    + c.getMinX() + "," + c.getMinZ() + " to " + c.getMaxX() + "," + c.getMaxZ()
                    + " (" + c.width() + "x" + c.depth() + " = " + c.area() + " blocks)");
        }
    }

    private void info(CommandSender sender) {
        Player p = needPlayer(sender);
        if (p == null) return;
        Claim c = mgr().getClaimAt(p.getLocation());
        if (c == null) {
            LandClaimPlugin.send(p, ChatColor.YELLOW + "You're not standing in a claim.");
            return;
        }
        int total = ClaimPerm.values().length;
        List<String> names = new ArrayList<String>();
        for (Map.Entry<UUID, EnumSet<ClaimPerm>> e : c.getPlayerPerms().entrySet()) {
            if (!e.getValue().isEmpty()) {
                names.add(nameOf(e.getKey()) + " (" + e.getValue().size() + "/" + total + ")");
            }
        }
        p.sendMessage(ChatColor.GOLD + "Claim owned by " + ChatColor.YELLOW + mgr().ownerName(c));
        p.sendMessage(ChatColor.GRAY + "Size: " + c.width() + "x" + c.depth() + " (" + c.area() + " blocks)");
        p.sendMessage(ChatColor.GRAY + "Everyone else: " + c.getDefaultPerms().size() + "/" + total + " permissions");
        p.sendMessage(ChatColor.GRAY + "Players with extra access: " + (names.isEmpty() ? "nobody" : String.join(", ", names)));
    }

    /** Claim the player is standing in, if they may manage it. Messages the player otherwise. */
    private Claim manageable(Player p) {
        Claim c = mgr().getClaimAt(p.getLocation());
        if (c == null) {
            LandClaimPlugin.send(p, ChatColor.RED + "Stand inside the claim first.");
            return null;
        }
        if (!c.getOwner().equals(p.getUniqueId()) && !isAdmin(p)) {
            LandClaimPlugin.send(p, ChatColor.RED + "That claim belongs to " + mgr().ownerName(c) + ".");
            return null;
        }
        return c;
    }

    private void delete(CommandSender sender) {
        Player p = needPlayer(sender);
        if (p == null) return;
        Claim c = manageable(p);
        if (c == null) return;
        int refund = mgr().deleteClaim(c);
        LandClaimPlugin.send(p, ChatColor.GREEN + "Claim deleted."
                + (refund > 0 ? " " + refund + " claim blocks refunded to " + mgr().ownerName(c) + "." : ""));
    }

    private void see(CommandSender sender) {
        Player p = needPlayer(sender);
        if (p == null) return;
        int n = plugin.getVisuals().showNearby(p);
        if (n == 0) {
            LandClaimPlugin.send(p, ChatColor.YELLOW + "There are no claims near you.");
            return;
        }
        LandClaimPlugin.send(p, ChatColor.GREEN + "Showing " + n + " nearby claim(s). Diamond corners and glowstone are yours; "
                + "gold corners and redstone are other players'. Use /claim unsee to hide.");
    }

    private void perms(CommandSender sender, String[] args) {
        Player p = needPlayer(sender);
        if (p == null) return;
        Claim c = manageable(p);
        if (c == null) return;

        if (args.length >= 2 && args[1].equalsIgnoreCase("copy")) {
            if (args.length < 4) {
                LandClaimPlugin.send(p, ChatColor.RED + "Usage: /claim perms copy <from> <to>");
                return;
            }
            OfflinePlayer from = findPlayer(args[2]);
            OfflinePlayer to = findPlayer(args[3]);
            if (from == null || to == null) {
                LandClaimPlugin.send(p, ChatColor.RED + "Player not found: " + (from == null ? args[2] : args[3]));
                return;
            }
            if (to.getUniqueId().equals(c.getOwner())) {
                LandClaimPlugin.send(p, ChatColor.RED + "The owner already has every permission.");
                return;
            }
            EnumSet<ClaimPerm> source = EnumSet.noneOf(ClaimPerm.class);
            if (from.getUniqueId().equals(c.getOwner())) {
                source.addAll(EnumSet.allOf(ClaimPerm.class));
            } else if (c.getPlayerPerms().containsKey(from.getUniqueId())) {
                source.addAll(c.getPlayerPerms().get(from.getUniqueId()));
            }
            c.setPlayerPerms(to.getUniqueId(), source);
            mgr().saveClaims();
            LandClaimPlugin.send(p, ChatColor.GREEN + "Copied " + from.getName() + "'s permissions to " + to.getName()
                    + " in this claim (" + source.size() + "/" + ClaimPerm.values().length + ").");
            return;
        }

        if (args.length >= 2) {
            OfflinePlayer t = findPlayer(args[1]);
            if (t == null) {
                LandClaimPlugin.send(p, ChatColor.RED + "Player not found: " + args[1]);
                return;
            }
            if (t.getUniqueId().equals(c.getOwner())) {
                LandClaimPlugin.send(p, ChatColor.RED + "The owner always has every permission.");
                return;
            }
            plugin.getPermsGui().open(p, c, t.getUniqueId(), t.getName());
        } else {
            plugin.getPermsGui().open(p, c, null, null);
        }
    }

    private void trust(CommandSender sender, String[] args, boolean add) {
        Player p = needPlayer(sender);
        if (p == null) return;
        if (args.length < 2) {
            LandClaimPlugin.send(p, ChatColor.RED + "Usage: /claim " + (add ? "trust" : "untrust") + " <player>");
            return;
        }
        Claim c = manageable(p);
        if (c == null) return;
        OfflinePlayer t = findPlayer(args[1]);
        if (t == null) {
            LandClaimPlugin.send(p, ChatColor.RED + "Player not found: " + args[1]);
            return;
        }
        if (t.getUniqueId().equals(c.getOwner())) {
            LandClaimPlugin.send(p, ChatColor.RED + "That player already owns the claim.");
            return;
        }
        if (add) {
            c.setPlayerPerms(t.getUniqueId(), EnumSet.allOf(ClaimPerm.class));
        } else {
            c.setPlayerPerms(t.getUniqueId(), EnumSet.noneOf(ClaimPerm.class));
        }
        mgr().saveClaims();
        LandClaimPlugin.send(p, ChatColor.GREEN + t.getName() + (add ? " now has every permission in" : " has no extra permissions in")
                + " this claim. Fine-tune with /claim perms " + t.getName());
    }

    private void expand(CommandSender sender, String[] args) {
        Player p = needPlayer(sender);
        if (p == null) return;
        if (args.length < 2) {
            LandClaimPlugin.send(p, ChatColor.RED + "Usage: /claim expand <amount> (expands the way you're facing)");
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[1]);
        } catch (NumberFormatException ex) {
            LandClaimPlugin.send(p, ChatColor.RED + "'" + args[1] + "' is not a number.");
            return;
        }
        if (amount <= 0) {
            LandClaimPlugin.send(p, ChatColor.RED + "Amount must be at least 1.");
            return;
        }
        Claim c = manageable(p);
        if (c == null) return;
        if (!c.getOwner().equals(p.getUniqueId())) {
            LandClaimPlugin.send(p, ChatColor.RED + "Only the owner can expand a claim (it uses the owner's claim blocks).");
            return;
        }

        // Minecraft yaw: 0 = south (+Z), 90 = west (-X), 180 = north (-Z), 270 = east (+X)
        float yaw = (p.getLocation().getYaw() % 360 + 360) % 360;
        int dx = 0, dz = 0;
        String dirName;
        if (yaw >= 315 || yaw < 45) { dz = 1; dirName = "south"; }
        else if (yaw < 135) { dx = -1; dirName = "west"; }
        else if (yaw < 225) { dz = -1; dirName = "north"; }
        else { dx = 1; dirName = "east"; }

        String error = mgr().expandClaim(p, c, dx, dz, amount);
        if (error != null) {
            LandClaimPlugin.send(p, ChatColor.RED + error);
            return;
        }
        LandClaimPlugin.send(p, ChatColor.GREEN + "Claim expanded " + amount + " block(s) " + dirName + ". Now "
                + c.width() + "x" + c.depth() + ". Claim blocks remaining: " + mgr().getBalance(p.getUniqueId()) + ".");
        plugin.getVisuals().showBorder(p, Collections.singletonList(c), Collections.<Claim>emptyList());
    }

    private void top(CommandSender sender) {
        List<Map.Entry<UUID, Integer>> top = mgr().topOwners(10);
        if (top.isEmpty()) {
            LandClaimPlugin.send(sender, ChatColor.YELLOW + "Nobody has claimed any land yet.");
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "=== Top Land Owners ===");
        int rank = 1;
        for (Map.Entry<UUID, Integer> e : top) {
            sender.sendMessage(ChatColor.YELLOW + "#" + rank++ + " " + ChatColor.WHITE + nameOf(e.getKey())
                    + ChatColor.GRAY + " - " + e.getValue() + " blocks claimed");
        }
    }

    // ------------------------------------------------------------ admin commands

    private void shovel(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                LandClaimPlugin.send(sender, ChatColor.RED + args[1] + " is not online.");
                return;
            }
        } else {
            target = needPlayer(sender);
            if (target == null) return;
        }
        give(target, ClaimItems.createShovel());
        LandClaimPlugin.send(target, ChatColor.GREEN + "You received a " + ClaimItems.SHOVEL_NAME + ChatColor.GREEN
                + ". Right-click two corners to claim land.");
        if (!target.equals(sender)) {
            LandClaimPlugin.send(sender, ChatColor.GREEN + "Gave a Claim Shovel to " + target.getName() + ".");
        }
    }

    private void giveTag(CommandSender sender, String[] args, int amount) {
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                LandClaimPlugin.send(sender, ChatColor.RED + args[1] + " is not online.");
                return;
            }
        } else {
            target = needPlayer(sender);
            if (target == null) return;
        }
        give(target, ClaimItems.createTag(amount));
        LandClaimPlugin.send(target, ChatColor.GREEN + "You received a Claim Block Tag worth " + amount
                + " blocks. Right-click it to use it.");
        if (!target.equals(sender)) {
            LandClaimPlugin.send(sender, ChatColor.GREEN + "Gave a " + amount + "-block Claim Block Tag to " + target.getName() + ".");
        }
    }

    private void give(Player target, ItemStack item) {
        HashMap<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        for (ItemStack extra : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), extra);
        }
    }

    private void adjustBlocks(CommandSender sender, String sub, String[] args) {
        if (args.length < 3) {
            LandClaimPlugin.send(sender, ChatColor.RED + "Usage: /claim " + sub + " <player> <amount>");
            return;
        }
        OfflinePlayer t = findPlayer(args[1]);
        if (t == null) {
            LandClaimPlugin.send(sender, ChatColor.RED + "Player not found (they must have joined before): " + args[1]);
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException ex) {
            LandClaimPlugin.send(sender, ChatColor.RED + "'" + args[2] + "' is not a number.");
            return;
        }
        if (amount < 0 || (amount == 0 && !sub.equals("setblocks"))) {
            LandClaimPlugin.send(sender, ChatColor.RED + "Amount must be positive.");
            return;
        }

        UUID id = t.getUniqueId();
        if (sub.equals("addblocks")) {
            mgr().addBalance(id, amount);
        } else if (sub.equals("takeblocks")) {
            mgr().addBalance(id, -amount);
        } else {
            mgr().setBalance(id, amount);
        }
        int now = mgr().getBalance(id);
        LandClaimPlugin.send(sender, ChatColor.GREEN + t.getName() + " now has " + now + " claim blocks remaining.");
        if (t.isOnline()) {
            Player online = t.getPlayer();
            if (!online.equals(sender)) {
                LandClaimPlugin.send(online, ChatColor.GREEN + "Your claim blocks were changed. You now have "
                        + now + " remaining. (/claim gui)");
            }
        }
    }

    // ------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<String>();
        if (args.length == 1) {
            addMatches(out, PLAYER_SUBS, args[0]);
            if (isAdmin(sender)) {
                addMatches(out, ADMIN_SUBS, args[0]);
            }
            return out;
        }

        String sub = args[0].toLowerCase();
        boolean admin = isAdmin(sender);
        if (args.length == 2) {
            if (sub.equals("perms")) {
                addMatches(out, Collections.singletonList("copy"), args[1]);
                addPlayers(out, args[1]);
            } else if (sub.equals("trust") || sub.equals("untrust")
                    || (admin && (sub.equals("shovel") || sub.equals("addblocks") || sub.equals("takeblocks")
                    || sub.equals("setblocks") || sub.equals("blocks") || sub.startsWith("tag")))) {
                addPlayers(out, args[1]);
            }
        } else if (args.length == 3 || args.length == 4) {
            if (sub.equals("perms") && args[1].equalsIgnoreCase("copy")) {
                addPlayers(out, args[args.length - 1]);
            }
        }
        return out;
    }

    private void addPlayers(List<String> out, String typed) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase().startsWith(typed.toLowerCase())) {
                out.add(p.getName());
            }
        }
    }

    private void addMatches(List<String> out, List<String> options, String typed) {
        for (String o : options) {
            if (o.startsWith(typed.toLowerCase())) {
                out.add(o);
            }
        }
    }
}
