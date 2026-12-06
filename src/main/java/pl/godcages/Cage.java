package pl.godcages;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.ConfigurationSection;

import java.util.*;

public class Cage {

    public enum State { IDLE, LOCKED }

    public enum BreakMode {
        NONE("Zablokowane"), PLACED_ONLY("Tylko postawione bloki"), ALL("Wszystko");

        public final String label;

        BreakMode(String label) { this.label = label; }

        public BreakMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public final String id;
    public String name;
    public God god = God.ZEUS;
    public String world = "world";
    public int minX, minY, minZ, maxX, maxY, maxZ;

    // ---- ustawienia ----
    public int minPlayers = 2;
    public boolean allowPlace = true;
    public BreakMode breakMode = BreakMode.PLACED_ONLY;
    public boolean restoreBlocks = true;
    public int restoreDelay = 10;
    public boolean blockTeleport = true;
    public boolean blockCommands = true;
    public boolean particles = true;
    public boolean sounds = true;
    public boolean titles = true;
    public boolean actionBar = true;
    public boolean healWinner = false;
    public String rewardCommand = "";

    // ---- runtime ----
    public State state = State.IDLE;
    public final Set<UUID> participants = new HashSet<>();
    public final Map<Location, BlockState> original = new HashMap<>();
    public final Set<Location> playerPlaced = new HashSet<>();
    public long relockAfter = 0;
    public int restoreTaskId = -1;

    public Cage(String id, String name, God god, Location a, Location b) {
        this.id = id;
        this.name = name;
        this.god = god;
        setRegion(a, b);
    }

    private Cage(String id) {
        this.id = id;
        this.name = id;
    }

    public void setRegion(Location a, Location b) {
        world = a.getWorld().getName();
        minX = Math.min(a.getBlockX(), b.getBlockX());
        minY = Math.min(a.getBlockY(), b.getBlockY());
        minZ = Math.min(a.getBlockZ(), b.getBlockZ());
        maxX = Math.max(a.getBlockX(), b.getBlockX());
        maxY = Math.max(a.getBlockY(), b.getBlockY());
        maxZ = Math.max(a.getBlockZ(), b.getBlockZ());
    }

    public boolean contains(Location l) {
        if (l == null || l.getWorld() == null || !l.getWorld().getName().equals(world)) return false;
        int x = l.getBlockX(), y = l.getBlockY(), z = l.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public int sizeX() { return maxX - minX + 1; }
    public int sizeY() { return maxY - minY + 1; }
    public int sizeZ() { return maxZ - minZ + 1; }

    public Location center(World w) {
        return new Location(w, (minX + maxX + 1) / 2.0, minY + 1, (minZ + maxZ + 1) / 2.0);
    }

    public void save(ConfigurationSection s) {
        s.set("name", name);
        s.set("god", god.name());
        s.set("world", world);
        s.set("min", Arrays.asList(minX, minY, minZ));
        s.set("max", Arrays.asList(maxX, maxY, maxZ));
        s.set("min-players", minPlayers);
        s.set("allow-place", allowPlace);
        s.set("break-mode", breakMode.name());
        s.set("restore-blocks", restoreBlocks);
        s.set("restore-delay", restoreDelay);
        s.set("block-teleport", blockTeleport);
        s.set("block-commands", blockCommands);
        s.set("particles", particles);
        s.set("sounds", sounds);
        s.set("titles", titles);
        s.set("action-bar", actionBar);
        s.set("heal-winner", healWinner);
        s.set("reward-command", rewardCommand);
    }

    public static Cage load(String id, ConfigurationSection s) {
        Cage c = new Cage(id);
        c.name = s.getString("name", id);
        try {
            c.god = God.valueOf(s.getString("god", "ZEUS"));
        } catch (IllegalArgumentException ex) {
            c.god = God.ZEUS;
        }
        c.world = s.getString("world", "world");
        List<Integer> mn = s.getIntegerList("min");
        List<Integer> mx = s.getIntegerList("max");
        if (mn.size() >= 3 && mx.size() >= 3) {
            c.minX = mn.get(0); c.minY = mn.get(1); c.minZ = mn.get(2);
            c.maxX = mx.get(0); c.maxY = mx.get(1); c.maxZ = mx.get(2);
        }
        c.minPlayers = Math.max(2, s.getInt("min-players", 2));
        c.allowPlace = s.getBoolean("allow-place", true);
        try {
            c.breakMode = BreakMode.valueOf(s.getString("break-mode", "PLACED_ONLY"));
        } catch (IllegalArgumentException ex) {
            c.breakMode = BreakMode.PLACED_ONLY;
        }
        c.restoreBlocks = s.getBoolean("restore-blocks", true);
        c.restoreDelay = s.getInt("restore-delay", 10);
        c.blockTeleport = s.getBoolean("block-teleport", true);
        c.blockCommands = s.getBoolean("block-commands", true);
        c.particles = s.getBoolean("particles", true);
        c.sounds = s.getBoolean("sounds", true);
        c.titles = s.getBoolean("titles", true);
        c.actionBar = s.getBoolean("action-bar", true);
        c.healWinner = s.getBoolean("heal-winner", false);
        c.rewardCommand = s.getString("reward-command", "");
        return c;
    }
}
