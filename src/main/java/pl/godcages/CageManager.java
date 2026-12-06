package pl.godcages;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class CageManager {

    private final GodCagesPlugin plugin;
    private final Map<String, Cage> cages = new LinkedHashMap<>();
    private final File file;

    private final Map<UUID, Location> lastInside = new HashMap<>();
    private final Map<UUID, Location> lastOutside = new HashMap<>();
    private Particle borderParticle = Particle.END_ROD;
    private int tickCounter = 0;

    public CageManager(GodCagesPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "cages.yml");
    }

    // ------------------------------------------------------------ storage

    public void load() {
        cages.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("cages");
        if (s != null) {
            for (String key : s.getKeys(false)) {
                ConfigurationSection cs = s.getConfigurationSection(key);
                if (cs != null) cages.put(key, Cage.load(key, cs));
            }
        }
        reloadParticle();
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Cage c : cages.values()) {
            c.save(y.createSection("cages." + c.id));
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac cages.yml: " + e.getMessage());
        }
    }

    public void reloadParticle() {
        try {
            borderParticle = Particle.valueOf(plugin.getConfig().getString("border-particle", "END_ROD"));
        } catch (IllegalArgumentException e) {
            borderParticle = Particle.END_ROD;
        }
    }

    // ------------------------------------------------------------ dostep

    public Collection<Cage> all() { return cages.values(); }

    public Cage get(String id) { return id == null ? null : cages.get(id.toLowerCase(Locale.ROOT)); }

    public Cage cageAt(Location l) {
        for (Cage c : cages.values()) {
            if (c.contains(l)) return c;
        }
        return null;
    }

    /** Zablokowana klatka, w ktorej walczy dany gracz. */
    public Cage cageOf(Player p) {
        for (Cage c : cages.values()) {
            if (c.state == Cage.State.LOCKED && c.participants.contains(p.getUniqueId())) return c;
        }
        return null;
    }

    public Cage findOverlap(Location a, Location b, Cage ignore) {
        String w = a.getWorld().getName();
        int minX = Math.min(a.getBlockX(), b.getBlockX()), maxX = Math.max(a.getBlockX(), b.getBlockX());
        int minY = Math.min(a.getBlockY(), b.getBlockY()), maxY = Math.max(a.getBlockY(), b.getBlockY());
        int minZ = Math.min(a.getBlockZ(), b.getBlockZ()), maxZ = Math.max(a.getBlockZ(), b.getBlockZ());
        for (Cage c : cages.values()) {
            if (c == ignore || !c.world.equals(w)) continue;
            if (minX <= c.maxX && maxX >= c.minX && minY <= c.maxY && maxY >= c.minY
                    && minZ <= c.maxZ && maxZ >= c.minZ) return c;
        }
        return null;
    }

    public Cage create(String name, God god, Location a, Location b) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (base.isEmpty()) base = "klatka";
        String id = base;
        int i = 2;
        while (cages.containsKey(id)) id = base + (i++);
        Cage c = new Cage(id, name, god, a, b);
        cages.put(id, c);
        save();
        return c;
    }

    public void delete(Cage c) {
        if (c.state == Cage.State.LOCKED) unlock(c, null);
        restore(c);
        cages.remove(c.id);
        save();
    }

    // ------------------------------------------------------------ task

    public void startTask() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    private boolean eligible(Player p) {
        if (!p.isOnline() || p.isDead()) return false;
        GameMode gm = p.getGameMode();
        if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE) return false;
        return !p.hasPermission("godcages.bypass");
    }

    private void tick() {
        tickCounter++;
        boolean pulse = tickCounter % 4 == 0; // co ok. 1 sekunde

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (cageAt(p.getLocation()) == null) lastOutside.put(p.getUniqueId(), p.getLocation().clone());
        }

        for (Cage c : new ArrayList<>(cages.values())) {
            World w = Bukkit.getWorld(c.world);
            if (w == null) continue;
            if (c.state == Cage.State.IDLE) tickIdle(c, w, pulse);
            else tickLocked(c, w, pulse);
        }
    }

    private void tickIdle(Cage c, World w, boolean pulse) {
        List<Player> inside = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (eligible(p) && c.contains(p.getLocation())) inside.add(p);
        }
        if (pulse && c.actionBar) {
            String m = plugin.msg("actionbar-idle", plugin.ph(c));
            for (Player p : inside) plugin.actionBar(p, m);
        }
        if (inside.size() >= c.minPlayers && System.currentTimeMillis() >= c.relockAfter) {
            lock(c, inside);
        }
    }

    private void tickLocked(Cage c, World w, boolean pulse) {
        String bar = plugin.msg("actionbar-locked", plugin.ph(c));
        for (Player p : w.getPlayers()) {
            boolean in = c.contains(p.getLocation());
            if (c.participants.contains(p.getUniqueId())) {
                if (in) {
                    lastInside.put(p.getUniqueId(), p.getLocation().clone());
                } else {
                    Location back = lastInside.get(p.getUniqueId());
                    p.teleport(back != null ? back : c.center(w));
                }
                if (pulse && c.actionBar) plugin.actionBar(p, bar);
                if (pulse && c.particles) drawBorder(c, p);
            } else if (in && !p.hasPermission("godcages.bypass")) {
                // obcy w zamknietej klatce -> wyrzuc
                Location out = lastOutside.get(p.getUniqueId());
                p.teleport(out != null && !c.contains(out) ? out : w.getSpawnLocation());
                p.sendMessage(plugin.msg("cage-closed"));
            }
        }
    }

    private void drawBorder(Cage c, Player p) {
        Location pl = p.getLocation();
        int R = 6;
        int px = pl.getBlockX(), pz = pl.getBlockZ();
        double x1 = c.minX, x2 = c.maxX + 1, z1 = c.minZ, z2 = c.maxZ + 1;
        for (int dy = 0; dy <= 2; dy++) {
            double y = pl.getY() + dy;
            for (int x = Math.max(c.minX, px - R); x <= Math.min(c.maxX + 1, px + R); x++) {
                if (Math.abs(pz - z1) <= R) p.spawnParticle(borderParticle, x, y, z1, 1, 0, 0, 0, 0);
                if (Math.abs(pz - z2) <= R) p.spawnParticle(borderParticle, x, y, z2, 1, 0, 0, 0, 0);
            }
            for (int z = Math.max(c.minZ, pz - R); z <= Math.min(c.maxZ + 1, pz + R); z++) {
                if (Math.abs(px - x1) <= R) p.spawnParticle(borderParticle, x1, y, z, 1, 0, 0, 0, 0);
                if (Math.abs(px - x2) <= R) p.spawnParticle(borderParticle, x2, y, z, 1, 0, 0, 0, 0);
            }
        }
    }

    // ------------------------------------------------------------ lock / unlock

    private void lock(Cage c, List<Player> players) {
        c.state = Cage.State.LOCKED;
        c.participants.clear();
        cancelRestore(c);

        String[] ph = plugin.ph(c);
        for (Player p : players) {
            c.participants.add(p.getUniqueId());
            lastInside.put(p.getUniqueId(), p.getLocation().clone());
            if (c.titles) {
                p.sendTitle(plugin.msg("title", ph), plugin.msg("subtitle", ph), 10, 70, 20);
            }
            p.sendMessage(plugin.prefix() + plugin.msg("locked-chat", ph));
            if (c.sounds) p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1f);
        }
    }

    /** Usuwa gracza z walki (smierc / wyjscie). Gdy zostaje <= 1 osoba, klatka sie otwiera. */
    public void removeParticipant(Player dead) {
        Cage c = cageOf(dead);
        if (c == null) return;
        c.participants.remove(dead.getUniqueId());
        lastInside.remove(dead.getUniqueId());
        if (c.participants.size() <= 1) {
            UUID winner = c.participants.isEmpty() ? null : c.participants.iterator().next();
            unlock(c, winner);
        }
    }

    public void unlock(Cage c, UUID winnerId) {
        if (c.state != Cage.State.LOCKED) return;
        c.state = Cage.State.IDLE;
        c.relockAfter = System.currentTimeMillis() + 8000;

        String[] ph = plugin.ph(c);
        Set<UUID> was = new HashSet<>(c.participants);
        c.participants.clear();

        for (UUID id : was) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            lastInside.remove(id);
            p.sendMessage(plugin.prefix() + plugin.msg("open-chat", ph));
            if (c.titles) p.sendTitle(plugin.msg("open-title", ph), plugin.msg("open-subtitle", ph), 10, 60, 20);
            if (c.sounds) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        }

        Player winner = winnerId == null ? null : Bukkit.getPlayer(winnerId);
        if (winner != null) {
            if (c.healWinner) {
                winner.setHealth(winner.getMaxHealth());
                winner.setFoodLevel(20);
            }
            if (c.rewardCommand != null && !c.rewardCommand.trim().isEmpty()) {
                String cmd = c.rewardCommand.trim().replace("%player%", winner.getName());
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }
        }

        if (c.restoreBlocks && !c.original.isEmpty()) {
            if (c.restoreDelay <= 0) {
                restore(c);
            } else {
                c.restoreTaskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    c.restoreTaskId = -1;
                    if (c.state == Cage.State.IDLE) restore(c);
                }, c.restoreDelay * 20L).getTaskId();
            }
        }
    }

    public void forceOpen(Cage c) {
        unlock(c, null);
    }

    private void cancelRestore(Cage c) {
        if (c.restoreTaskId != -1) {
            Bukkit.getScheduler().cancelTask(c.restoreTaskId);
            c.restoreTaskId = -1;
        }
    }

    public void restore(Cage c) {
        cancelRestore(c);
        for (var e : c.original.entrySet()) {
            e.getValue().update(true, false);
        }
        c.original.clear();
        c.playerPlaced.clear();
    }

    public void shutdown() {
        for (Cage c : cages.values()) {
            c.participants.clear();
            c.state = Cage.State.IDLE;
            restore(c);
        }
        save();
    }
}
