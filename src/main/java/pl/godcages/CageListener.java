package pl.godcages;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CageListener implements Listener {

    private final GodCagesPlugin plugin;
    private final CageManager cages;
    private final Map<UUID, Long> warned = new HashMap<>();

    public CageListener(GodCagesPlugin plugin) {
        this.plugin = plugin;
        this.cages = plugin.cages();
    }

    private void warn(Player p, String key) {
        long now = System.currentTimeMillis();
        Long last = warned.get(p.getUniqueId());
        if (last != null && now - last < 1000) return;
        warned.put(p.getUniqueId(), now);
        plugin.actionBar(p, plugin.msg(key));
    }

    // ---------------------------------------------------------- ruch

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom(), to = e.getTo();
        if (to == null) return;
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) return;

        Player p = e.getPlayer();
        Cage mine = cages.cageOf(p);
        if (mine != null) {
            if (!mine.contains(to)) {
                e.setCancelled(true);
                warn(p, "cannot-leave");
            }
            return;
        }

        Cage dest = cages.cageAt(to);
        if (dest != null && dest.state == Cage.State.LOCKED && !dest.contains(from)
                && !p.hasPermission("godcages.bypass")) {
            e.setCancelled(true);
            warn(p, "cage-closed");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        Cage c = cages.cageOf(p);
        if (c == null || !c.blockTeleport || e.getTo() == null) return;
        PlayerTeleportEvent.TeleportCause cause = e.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.PLUGIN || cause == PlayerTeleportEvent.TeleportCause.COMMAND) return;
        if (!c.contains(e.getTo())) {
            e.setCancelled(true);
            warn(p, "no-teleport");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        Cage c = cages.cageOf(p);
        if (c == null || !c.blockCommands || p.hasPermission("godcages.bypass")) return;
        e.setCancelled(true);
        p.sendMessage(plugin.prefix() + plugin.msg("no-commands"));
    }

    // ---------------------------------------------------------- bloki

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        Location l = e.getBlock().getLocation();
        Cage c = cages.cageAt(l);
        if (c == null || c.state != Cage.State.LOCKED || !c.participants.contains(p.getUniqueId())) return;

        if (!c.allowPlace) {
            e.setCancelled(true);
            warn(p, "no-place");
            return;
        }
        c.original.putIfAbsent(l, e.getBlockReplacedState());
        c.playerPlaced.add(l);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        Player p = e.getPlayer();
        Location l = e.getBlock().getLocation();
        Cage c = cages.cageAt(l);
        if (c == null || c.state != Cage.State.LOCKED || !c.participants.contains(p.getUniqueId())) return;

        if (!c.allowPlace) {
            e.setCancelled(true);
            warn(p, "no-place");
            return;
        }
        c.original.putIfAbsent(l, e.getBlock().getState());
        c.playerPlaced.add(l);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Location l = e.getBlock().getLocation();
        Cage c = cages.cageAt(l);
        if (c == null || c.state != Cage.State.LOCKED || !c.participants.contains(p.getUniqueId())) return;

        if (c.breakMode == Cage.BreakMode.NONE
                || (c.breakMode == Cage.BreakMode.PLACED_ONLY && !c.playerPlaced.contains(l))) {
            e.setCancelled(true);
            warn(p, "no-break");
            return;
        }
        c.original.putIfAbsent(l, e.getBlock().getState());
        c.playerPlaced.remove(l);
    }

    // ---------------------------------------------------------- smierc / wyjscie

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        cages.removeParticipant(e.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (cages.cageOf(p) == null) return;
        cages.removeParticipant(p);
        if (plugin.getConfig().getBoolean("punish-quit", true)) {
            p.setHealth(0.0);
        }
    }
}
