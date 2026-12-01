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
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class ClaimCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER_SUBS = Arrays.asList(
            "help", "gui", "blocks", "list", "info", "delete", "trust", "untrust", "expand", "cancel");
    private static final List<String> ADMIN_SUBS = Arrays.asList(
            "shovel", "addblocks", "takeblocks", "setblocks");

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
                plugin.getListener().clearSelection(p.getUniqueId());
                LandClaimPlugin.send(p, ChatColor.YELLOW + "Corner selection cleared.");
            }
        } else if (sub.equals("shovel")) {
            shovel(sender, args);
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

    // ------------------------------------------------------------ help

    private void help(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "=== LandClaim Help ===");
        line(s, "/claim help", "Show this list");
        line(s, "/claim gui", "Open the menu showing your claim blocks");
        line(s, "/claim blocks", "Show your claim blocks in chat");
        line(s, "/claim list", "List your claims");
        line(s, "/claim info", "Info about the claim you're standing in");
        line(s, "/claim trust <player>", "Let a player build in your claim");
        line(s, "/claim untrust <player>", "Remove a player's access");
        line(s, "/claim expand <amount>", "Push your claim edge out in the direction you face");
        line(s, "/claim delete", "Delete the claim you're standing in (refunds blocks)");
        line(s, "/claim cancel", "Clear a half-made corner selection");
        s.sendMessage(ChatColor.GRAY + "To claim land: hold a Claim Shovel, right-click one corner, then the opposite corner.");
        if (isAdmin(s)) {
            s.sendMessage(ChatColor.RED + "--- Admin ---");
            line(s, "/claim shovel [player]", "Get (or give) the golden Claim Shovel");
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
        List<String> names = new ArrayList<String>();
        for (UUID u : c.getTrusted()) {
            String n = Bukkit.getOfflinePlayer(u).getName();
            names.add(n == null ? u.toString() : n);
        }
        p.sendMessage(ChatColor.GOLD + "Claim owned by " + ChatColor.YELLOW + mgr().ownerName(c));
        p.sendMessage(ChatColor.GRAY + "Size: " + c.width() + "x" + c.depth() + " (" + c.area() + " blocks)");
        p.sendMessage(ChatColor.GRAY + "Trusted: " + (names.isEmpty() ? "nobody" : String.join(", ", names)));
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
            c.getTrusted().add(t.getUniqueId());
        } else {
            c.getTrusted().remove(t.getUniqueId());
        }
        mgr().save();
        LandClaimPlugin.send(p, ChatColor.GREEN + t.getName() + (add ? " can now build in" : " can no longer build in")
                + " this claim.");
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

        String error = mgr().expandClaim(c, dx, dz, amount);
        if (error != null) {
            LandClaimPlugin.send(p, ChatColor.RED + error);
            return;
        }
        LandClaimPlugin.send(p, ChatColor.GREEN + "Claim expanded " + amount + " block(s) " + dirName + ". Now "
                + c.width() + "x" + c.depth() + ". Claim blocks remaining: " + mgr().getBalance(p.getUniqueId()) + ".");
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
        HashMap<Integer, ItemStack> leftover = target.getInventory().addItem(ClaimItems.createShovel());
        for (ItemStack extra : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), extra);
        }
        LandClaimPlugin.send(target, ChatColor.GREEN + "You received a " + ClaimItems.SHOVEL_NAME + ChatColor.GREEN
                + ". Right-click two corners to claim land.");
        if (!target.equals(sender)) {
            LandClaimPlugin.send(sender, ChatColor.GREEN + "Gave a Claim Shovel to " + target.getName() + ".");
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
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase();
            boolean wantsPlayer = sub.equals("trust") || sub.equals("untrust")
                    || (isAdmin(sender) && (sub.equals("shovel") || sub.equals("addblocks")
                    || sub.equals("takeblocks") || sub.equals("setblocks") || sub.equals("blocks")));
            if (wantsPlayer) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        out.add(p.getName());
                    }
                }
            }
        }
        return out;
    }

    private void addMatches(List<String> out, List<String> options, String typed) {
        for (String o : options) {
            if (o.startsWith(typed.toLowerCase())) {
                out.add(o);
            }
        }
    }
}
