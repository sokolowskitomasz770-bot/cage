package pl.godcages;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public class GodCagesPlugin extends JavaPlugin {

    private CageManager cages;
    private WandManager wand;
    private GuiManager gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        cages = new CageManager(this);
        cages.load();
        wand = new WandManager(this);
        gui = new GuiManager(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new CageListener(this), this);
        pm.registerEvents(wand, this);
        pm.registerEvents(gui, this);

        PluginCommand cmd = getCommand("cage");
        if (cmd != null) {
            CageCommand ex = new CageCommand(this);
            cmd.setExecutor(ex);
            cmd.setTabCompleter(ex);
        }

        cages.startTask();
        getLogger().info("GodCages wlaczony. Zaladowano klatek: " + cages.all().size());
    }

    @Override
    public void onDisable() {
        if (cages != null) cages.shutdown();
    }

    public CageManager cages() { return cages; }
    public WandManager wand() { return wand; }
    public GuiManager gui() { return gui; }

    /** Pobiera wiadomosc z config.yml (messages.<key>), podmienia pary placeholderow i koloruje. */
    public String msg(String key, String... pairs) {
        String s = getConfig().getString("messages." + key, key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            s = s.replace(pairs[i], pairs[i + 1]);
        }
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    public String prefix() {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("messages.prefix", "&8[&6Klatki&8] &7"));
    }

    /** Wiadomosc z prefiksem, tekst na sztywno (dla panelu admina). */
    public void say(org.bukkit.command.CommandSender to, String text) {
        to.sendMessage(prefix() + text);
    }

    public void actionBar(Player p, String text) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(text));
    }

    /** Standardowe placeholdery dla danej klatki. */
    public String[] ph(Cage c) {
        return new String[]{
                "%name%", c.name,
                "%NAME%", c.name.toUpperCase(java.util.Locale.ROOT),
                "%color%", c.god.color().toString()
        };
    }
}
