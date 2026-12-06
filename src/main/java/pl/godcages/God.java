package pl.godcages;

import org.bukkit.ChatColor;
import org.bukkit.Material;

public enum God {
    ZEUS("Zeus", "Zeusa", ChatColor.YELLOW, Material.LIGHTNING_ROD),
    HADES("Hades", "Hadesa", ChatColor.DARK_RED, Material.WITHER_SKELETON_SKULL),
    POSEJDON("Posejdon", "Posejdona", ChatColor.AQUA, Material.TRIDENT),
    ATENA("Atena", "Ateny", ChatColor.WHITE, Material.SHIELD),
    ARES("Ares", "Aresa", ChatColor.RED, Material.NETHERITE_SWORD),
    APOLLO("Apollo", "Apolla", ChatColor.GOLD, Material.SUNFLOWER),
    HERMES("Hermes", "Hermesa", ChatColor.BLUE, Material.FEATHER),
    AFRODYTA("Afrodyta", "Afrodyty", ChatColor.LIGHT_PURPLE, Material.ROSE_BUSH),
    HEFAJSTOS("Hefajstos", "Hefajstosa", ChatColor.GRAY, Material.ANVIL),
    DIONIZOS("Dionizos", "Dionizosa", ChatColor.DARK_PURPLE, Material.SWEET_BERRIES),
    ARTEMIDA("Artemida", "Artemidy", ChatColor.DARK_GREEN, Material.BOW),
    DEMETER("Demeter", "Demeter", ChatColor.GREEN, Material.WHEAT);

    private final String display;
    private final String genitive;
    private final ChatColor color;
    private final Material icon;

    God(String display, String genitive, ChatColor color, Material icon) {
        this.display = display;
        this.genitive = genitive;
        this.color = color;
        this.icon = icon;
    }

    public String display() { return display; }
    public String genitive() { return genitive; }
    public ChatColor color() { return color; }
    public Material icon() { return icon; }

    public God next() { return values()[(ordinal() + 1) % values().length]; }
    public God prev() { return values()[(ordinal() + values().length - 1) % values().length]; }
}
