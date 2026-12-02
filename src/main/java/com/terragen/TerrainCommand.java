package com.terragen;

import com.terragen.core.TerrainShaper;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** /terrain create | tp | biome | list */
public final class TerrainCommand implements CommandExecutor {
    private final TerraGenPlugin plugin;

    public TerrainCommand(TerraGenPlugin plugin) {
        this.plugin = plugin;
    }

    private static void msg(CommandSender s, String m) {
        s.sendMessage(ChatColor.GREEN + "[TerraGen] " + ChatColor.WHITE + m);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "create": {
                if (args.length < 2) {
                    msg(sender, "Usage: /terrain create <name> [seed]");
                    return true;
                }
                String name = args[1];
                if (Bukkit.getWorld(name) != null) {
                    msg(sender, "A world named '" + name + "' already exists.");
                    return true;
                }
                Long seed = null;
                if (args.length >= 3) {
                    try {
                        seed = Long.parseLong(args[2]);
                    } catch (NumberFormatException e) {
                        seed = (long) args[2].hashCode();
                    }
                }
                msg(sender, "Creating '" + name + "' - the server may lag for a moment...");
                World w = plugin.createTerraWorld(name, seed);
                if (w == null) {
                    msg(sender, ChatColor.RED + "World creation failed, check the console.");
                    return true;
                }
                plugin.rememberWorld(name);
                msg(sender, "World '" + name + "' ready (seed " + w.getSeed() + "). Use /terrain tp " + name);
                return true;
            }
            case "tp": {
                if (!(sender instanceof Player)) {
                    msg(sender, "Players only.");
                    return true;
                }
                if (args.length < 2) {
                    msg(sender, "Usage: /terrain tp <world>");
                    return true;
                }
                World w = Bukkit.getWorld(args[1]);
                if (w == null) {
                    msg(sender, "No world called '" + args[1] + "'.");
                    return true;
                }
                ((Player) sender).teleport(w.getSpawnLocation());
                return true;
            }
            case "biome": {
                if (!(sender instanceof Player)) {
                    msg(sender, "Players only.");
                    return true;
                }
                Player p = (Player) sender;
                World w = p.getWorld();
                if (!(w.getGenerator() instanceof TerraGenGenerator)) {
                    msg(sender, "This isn't a TerraGen world.");
                    return true;
                }
                TerrainShaper sh = ((TerraGenGenerator) w.getGenerator()).shaper(w);
                TerrainShaper.Column c = new TerrainShaper.Column();
                sh.sample(p.getLocation().getBlockX(), p.getLocation().getBlockZ(), c);
                msg(sender, "Biome: " + ChatColor.YELLOW + c.biome.display() + ChatColor.WHITE
                        + "  |  ground height: " + c.height);
                return true;
            }
            case "list": {
                List<String> names = new ArrayList<>();
                for (World w : Bukkit.getWorlds()) {
                    if (w.getGenerator() instanceof TerraGenGenerator) names.add(w.getName());
                }
                msg(sender, names.isEmpty() ? "No TerraGen worlds loaded." : "TerraGen worlds: " + String.join(", ", names));
                return true;
            }
            default:
                help(sender);
                return true;
        }
    }

    private void help(CommandSender s) {
        msg(s, "Commands:");
        s.sendMessage(ChatColor.GRAY + "  /terrain create <name> [seed]" + ChatColor.WHITE + " - new custom-terrain world");
        s.sendMessage(ChatColor.GRAY + "  /terrain tp <world>" + ChatColor.WHITE + " - teleport to a world's spawn");
        s.sendMessage(ChatColor.GRAY + "  /terrain biome" + ChatColor.WHITE + " - show the biome you're standing in");
        s.sendMessage(ChatColor.GRAY + "  /terrain list" + ChatColor.WHITE + " - list TerraGen worlds");
    }
}
