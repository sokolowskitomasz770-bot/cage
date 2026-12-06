package pl.godcages;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class WandManager implements Listener {

    public static class Selection {
        public Location p1;
        public Location p2;

        public boolean complete() {
            return p1 != null && p2 != null && p1.getWorld() != null && p1.getWorld().equals(p2.getWorld());
        }

        public int sx() { return Math.abs(p1.getBlockX() - p2.getBlockX()) + 1; }
        public int sy() { return Math.abs(p1.getBlockY() - p2.getBlockY()) + 1; }
        public int sz() { return Math.abs(p1.getBlockZ() - p2.getBlockZ()) + 1; }

        public static String fmt(Location l) {
            return l == null ? "§cbrak" : "§f" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ();
        }
    }

    private final GodCagesPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, Selection> selections = new HashMap<>();

    public WandManager(GodCagesPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "wand");
    }

    public ItemStack create() {
        ItemStack it = new ItemStack(Material.BLAZE_ROD);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName("§6§lRóżdżka Klatek");
        m.setLore(Arrays.asList(
                "§7Zaznacz teren klatki:",
                "§eLPM §7na blok - pozycja 1",
                "§ePPM §7na blok - pozycja 2",
                "",
                "§7Potem: §f/cage §7→ §aNowa klatka"));
        m.addItemFlags(ItemFlag.values());
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public boolean isWand(ItemStack it) {
        if (it == null || it.getType() != Material.BLAZE_ROD || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public Selection get(Player p) {
        return selections.computeIfAbsent(p.getUniqueId(), k -> new Selection());
    }

    public void clear(Player p) {
        selections.remove(p.getUniqueId());
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.LEFT_CLICK_BLOCK && a != Action.RIGHT_CLICK_BLOCK) return;
        if (!isWand(e.getItem())) return;

        Player p = e.getPlayer();
        if (!p.hasPermission("godcages.admin")) return;
        e.setCancelled(true);

        Selection s = get(p);
        Location l = e.getClickedBlock().getLocation();
        if (a == Action.LEFT_CLICK_BLOCK) {
            s.p1 = l;
            plugin.say(p, "Pozycja §a1 §7ustawiona: " + Selection.fmt(l));
        } else {
            s.p2 = l;
            plugin.say(p, "Pozycja §a2 §7ustawiona: " + Selection.fmt(l));
        }
        if (s.complete()) {
            plugin.say(p, "Zaznaczono: §f" + s.sx() + "x" + s.sy() + "x" + s.sz()
                    + " §7(" + (s.sx() * s.sy() * s.sz()) + " bloków). Otwórz §f/cage §7aby utworzyć klatkę.");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        selections.remove(e.getPlayer().getUniqueId());
    }
}
