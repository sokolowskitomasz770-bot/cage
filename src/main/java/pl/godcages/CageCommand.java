package pl.godcages;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class CageCommand implements CommandExecutor, TabCompleter {

    private final GodCagesPlugin plugin;

    public CageCommand(GodCagesPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("godcages.admin")) {
            sender.sendMessage("§cBrak uprawnień.");
            return true;
        }

        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Tylko dla graczy. Użyj: /cage list | open <id> | reload");
                return true;
            }
            plugin.gui().openMain(p, 0);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "wand" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Tylko dla graczy.");
                    return true;
                }
                p.getInventory().addItem(plugin.wand().create());
                plugin.say(p, "Otrzymałeś §6Różdżkę Klatek§7.");
            }
            case "list" -> {
                plugin.say(sender, "Klatki (" + plugin.cages().all().size() + "):");
                for (Cage c : plugin.cages().all()) {
                    sender.sendMessage(" §8- " + c.god.color() + c.id + " §7(" + c.name + ") "
                            + (c.state == Cage.State.LOCKED ? "§c[WALKA]" : "§a[wolna]"));
                }
            }
            case "open" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUżycie: /cage open <id>");
                    return true;
                }
                Cage c = plugin.cages().get(args[1]);
                if (c == null) {
                    plugin.say(sender, "§cNie ma takiej klatki.");
                    return true;
                }
                plugin.cages().forceOpen(c);
                plugin.say(sender, "Klatka §f" + c.name + " §7otwarta.");
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.cages().reloadParticle();
                plugin.say(sender, "Config przeładowany.");
            }
            default -> sender.sendMessage("§cUżycie: /cage [wand|list|open <id>|reload]");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("godcages.admin")) return out;
        if (args.length == 1) {
            for (String s : Arrays.asList("wand", "list", "open", "reload")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("open")) {
            for (Cage c : plugin.cages().all()) {
                if (c.id.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(c.id);
            }
        }
        return out;
    }
}
