package pl.godcages;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class GuiManager implements Listener {

    enum Type { MAIN, GODS, EDIT, CONFIRM }

    enum Kind { NEW_CUSTOM, RENAME, REWARD }

    record Prompt(Kind kind, String cageId) {}

    static class Holder implements InventoryHolder {
        final Type type;
        final String cageId;
        final int page;
        Inventory inv;

        Holder(Type type, String cageId, int page) {
            this.type = type;
            this.cageId = cageId;
            this.page = page;
        }

        @Override
        public Inventory getInventory() { return inv; }
    }

    private static final int[] LIST = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    private static final int[] GOD_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23};

    private final GodCagesPlugin plugin;
    private final Map<UUID, Prompt> prompts = new HashMap<>();

    public GuiManager(GodCagesPlugin plugin) {
        this.plugin = plugin;
    }

    // ================================================================ helpers

    static ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(name);
        if (lore.length > 0) meta.setLore(Arrays.asList(lore));
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private static void border(Inventory inv) {
        ItemStack dark = item(Material.BLACK_STAINED_GLASS_PANE, " ");
        ItemStack gray = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            boolean edge = i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8;
            inv.setItem(i, edge ? dark : gray);
        }
    }

    private static ItemStack toggle(Material m, String name, boolean on, String... desc) {
        List<String> lore = new ArrayList<>();
        for (String d : desc) lore.add("§7" + d);
        lore.add("");
        lore.add("§7Stan: " + (on ? "§a§lWŁĄCZONE" : "§c§lWYŁĄCZONE"));
        lore.add("§eKliknij, aby przełączyć");
        return item(m, "§e" + name, lore.toArray(new String[0]));
    }

    private static String yn(boolean b) { return b ? "§aTak" : "§cNie"; }

    // ================================================================ MAIN

    public void openMain(Player p, int page) {
        List<Cage> list = new ArrayList<>(plugin.cages().all());
        int pages = Math.max(1, (int) Math.ceil(list.size() / (double) LIST.length));
        page = Math.max(0, Math.min(page, pages - 1));

        Holder h = new Holder(Type.MAIN, null, page);
        Inventory inv = Bukkit.createInventory(h, 54, "§8» §6§lKlatki Bogów");
        h.inv = inv;
        border(inv);

        long active = list.stream().filter(c -> c.state == Cage.State.LOCKED).count();
        inv.setItem(4, item(Material.NETHER_STAR, "§6§lKlatki Bogów",
                "§7Pojedynki w zamkniętych arenach.", "",
                "§7Klatek: §f" + list.size(),
                "§7Trwających walk: §c" + active,
                "§7Strona: §f" + (page + 1) + "§7/§f" + pages));

        for (int i = 0; i < LIST.length; i++) {
            int idx = page * LIST.length + i;
            if (idx >= list.size()) break;
            inv.setItem(LIST[i], cageItem(list.get(idx)));
        }

        WandManager.Selection s = plugin.wand().get(p);
        inv.setItem(45, item(Material.BLAZE_ROD, "§6Różdżka klatek",
                "§7Daje Ci różdżkę do zaznaczania terenu.", "",
                "§eKliknij, aby odebrać"));
        List<String> sel = new ArrayList<>();
        sel.add("§7Pozycja 1: " + WandManager.Selection.fmt(s.p1));
        sel.add("§7Pozycja 2: " + WandManager.Selection.fmt(s.p2));
        if (s.complete()) sel.add("§7Rozmiar: §f" + s.sx() + "x" + s.sy() + "x" + s.sz());
        sel.add("");
        sel.add("§eKliknij, aby wyczyścić zaznaczenie");
        inv.setItem(47, item(Material.MAP, "§bTwoje zaznaczenie", sel.toArray(new String[0])));

        inv.setItem(49, item(Material.EMERALD, "§a§l+ Nowa klatka",
                "§7Tworzy klatkę z Twojego zaznaczenia.", "",
                s.complete() ? "§eKliknij, aby wybrać boga" : "§cNajpierw zaznacz teren różdżką!"));

        if (page > 0) inv.setItem(48, item(Material.ARROW, "§e« Poprzednia strona"));
        if (page < pages - 1) inv.setItem(50, item(Material.ARROW, "§eNastępna strona »"));

        inv.setItem(51, item(Material.COMPARATOR, "§bPrzeładuj config", "§7Wczytuje config.yml ponownie."));
        inv.setItem(52, item(Material.LEVER, "§cOtwórz wszystkie klatki", "§7Kończy wszystkie trwające walki."));
        inv.setItem(53, item(Material.BARRIER, "§cZamknij"));

        p.openInventory(inv);
    }

    private ItemStack cageItem(Cage c) {
        boolean locked = c.state == Cage.State.LOCKED;
        return item(c.god.icon(), c.god.color() + "§lKlatka " + c.name,
                "§7Status: " + (locked ? "§c§lZAJĘTA §7(walka)" : "§a§lWOLNA"),
                "§7Gracze w walce: §f" + c.participants.size(),
                "§7Rozmiar: §f" + c.sizeX() + "x" + c.sizeY() + "x" + c.sizeZ(),
                "§7Świat: §f" + c.world,
                "§7Min. graczy: §f" + c.minPlayers,
                "",
                "§eLPM §7- edytuj",
                "§ePPM §7- teleport",
                "§eShift+PPM §7- otwórz siłą");
    }

    private void clickMain(Player p, Holder h, InventoryClickEvent e) {
        int slot = e.getRawSlot();
        List<Cage> list = new ArrayList<>(plugin.cages().all());

        for (int i = 0; i < LIST.length; i++) {
            if (LIST[i] != slot) continue;
            int idx = h.page * LIST.length + i;
            if (idx >= list.size()) return;
            Cage c = list.get(idx);
            if (e.getClick().isShiftClick() && e.isRightClick()) {
                plugin.cages().forceOpen(c);
                plugin.say(p, "Klatka §f" + c.name + " §7została otwarta.");
                openMain(p, h.page);
            } else if (e.isRightClick()) {
                teleport(p, c);
            } else {
                openEdit(p, c);
            }
            return;
        }

        switch (slot) {
            case 45 -> {
                p.getInventory().addItem(plugin.wand().create());
                plugin.say(p, "Otrzymałeś §6Różdżkę Klatek§7.");
            }
            case 47 -> {
                plugin.wand().clear(p);
                openMain(p, h.page);
            }
            case 49 -> {
                if (!plugin.wand().get(p).complete()) {
                    plugin.say(p, "§cNajpierw zaznacz teren różdżką (LPM = pozycja 1, PPM = pozycja 2).");
                    return;
                }
                openGods(p);
            }
            case 48 -> openMain(p, h.page - 1);
            case 50 -> openMain(p, h.page + 1);
            case 51 -> {
                plugin.reloadConfig();
                plugin.cages().reloadParticle();
                plugin.say(p, "Config przeładowany.");
            }
            case 52 -> {
                for (Cage c : plugin.cages().all()) plugin.cages().forceOpen(c);
                plugin.say(p, "Wszystkie klatki zostały otwarte.");
                openMain(p, h.page);
            }
            case 53 -> p.closeInventory();
            default -> { }
        }
    }

    // ================================================================ GODS

    public void openGods(Player p) {
        Holder h = new Holder(Type.GODS, null, 0);
        Inventory inv = Bukkit.createInventory(h, 45, "§8» §6§lWybierz boga");
        h.inv = inv;
        border(inv);

        God[] gods = God.values();
        for (int i = 0; i < gods.length && i < GOD_SLOTS.length; i++) {
            God g = gods[i];
            inv.setItem(GOD_SLOTS[i], item(g.icon(), g.color() + "§l" + g.display(),
                    "§7Klatka: " + g.color() + g.genitive(), "",
                    "§eKliknij, aby utworzyć klatkę"));
        }
        inv.setItem(25, item(Material.NAME_TAG, "§d§lWłasna nazwa",
                "§7Wpisz na czacie dowolną nazwę klatki.", "",
                "§eKliknij, aby wpisać"));
        inv.setItem(40, item(Material.ARROW, "§e« Wróć"));
        p.openInventory(inv);
    }

    private void clickGods(Player p, InventoryClickEvent e) {
        int slot = e.getRawSlot();
        God[] gods = God.values();
        for (int i = 0; i < gods.length && i < GOD_SLOTS.length; i++) {
            if (GOD_SLOTS[i] == slot) {
                createCage(p, gods[i], gods[i].genitive());
                return;
            }
        }
        if (slot == 25) {
            prompts.put(p.getUniqueId(), new Prompt(Kind.NEW_CUSTOM, null));
            p.closeInventory();
            plugin.say(p, "Wpisz na czacie nazwę klatki (np. §fOlimp§7) lub §fanuluj§7.");
        } else if (slot == 40) {
            openMain(p, 0);
        }
    }

    private void createCage(Player p, God god, String name) {
        WandManager.Selection s = plugin.wand().get(p);
        if (!s.complete()) {
            plugin.say(p, "§cNajpierw zaznacz teren różdżką.");
            return;
        }
        Cage ov = plugin.cages().findOverlap(s.p1, s.p2, null);
        if (ov != null) {
            plugin.say(p, "§cZaznaczenie nachodzi na klatkę §f" + ov.name + "§c.");
            return;
        }
        Cage c = plugin.cages().create(name, god, s.p1, s.p2);
        plugin.say(p, "Utworzono klatkę " + god.color() + c.name + " §7(id: §f" + c.id + "§7).");
        openEdit(p, c);
    }

    // ================================================================ EDIT

    public void openEdit(Player p, Cage c) {
        Holder h = new Holder(Type.EDIT, c.id, 0);
        Inventory inv = Bukkit.createInventory(h, 54, "§8» " + c.god.color() + "§lKlatka " + c.name);
        h.inv = inv;
        populateEdit(inv, c);
        p.openInventory(inv);
    }

    private void populateEdit(Inventory inv, Cage c) {
        border(inv);

        inv.setItem(4, item(c.god.icon(), c.god.color() + "§lKlatka " + c.name,
                "§7Id: §f" + c.id,
                "§7Status: " + (c.state == Cage.State.LOCKED ? "§c§lZAJĘTA" : "§a§lWOLNA"),
                "§7Rozmiar: §f" + c.sizeX() + "x" + c.sizeY() + "x" + c.sizeZ(),
                "§7Świat: §f" + c.world));

        // rząd 1
        inv.setItem(10, item(c.god.icon(), "§eMotyw boga: " + c.god.color() + c.god.display(),
                "§7Zmienia kolor i ikonę klatki.", "",
                "§eLPM §7- następny   §ePPM §7- poprzedni"));
        inv.setItem(11, item(Material.NAME_TAG, "§eNazwa: §f" + c.name,
                "§7Tekst w „Jesteś w klatce ...”.", "",
                "§eKliknij, aby zmienić na czacie"));
        inv.setItem(12, item(Material.PLAYER_HEAD, "§eMin. graczy: §f" + c.minPlayers,
                "§7Ilu graczy musi wejść, aby klatka się zamknęła.", "",
                "§eLPM §7- +1   §ePPM §7- -1"));
        inv.setItem(13, toggle(Material.GRASS_BLOCK, "Stawianie bloków", c.allowPlace,
                "Czy gracze mogą budować w klatce."));
        inv.setItem(14, item(Material.IRON_PICKAXE, "§eNiszczenie bloków: §f" + c.breakMode.label,
                "§7Zablokowane / tylko postawione / wszystko.", "",
                "§eKliknij, aby zmienić tryb"));
        inv.setItem(15, toggle(Material.CRAFTING_TABLE, "Przywracanie bloków", c.restoreBlocks,
                "Po walce cofa zmiany w terenie."));
        inv.setItem(16, item(Material.CLOCK, "§ePrzywrócenie po: §f" + c.restoreDelay + "s",
                "§7Opóźnienie cofania bloków po walce.", "",
                "§eLPM §7- +5s   §ePPM §7- -5s", "§eShift §7- zmiana co 1s"));

        // rząd 2
        inv.setItem(19, toggle(Material.ENDER_PEARL, "Blokada teleportów", c.blockTeleport,
                "Perły / chorus nie wyniosą z klatki."));
        inv.setItem(20, toggle(Material.COMMAND_BLOCK, "Blokada komend", c.blockCommands,
                "Gracze w walce nie użyją komend."));
        inv.setItem(21, toggle(Material.END_ROD, "Granica z cząsteczek", c.particles,
                "Pokazuje ściany klatki w trakcie walki."));
        inv.setItem(22, toggle(Material.NOTE_BLOCK, "Dźwięki", c.sounds, "Dźwięki zamknięcia i otwarcia."));
        inv.setItem(23, toggle(Material.OAK_SIGN, "Tytuły na ekranie", c.titles, "„Jesteś w klatce ...” na środku ekranu."));
        inv.setItem(24, toggle(Material.PAPER, "Action bar", c.actionBar, "Stały napis nad paskiem życia."));
        inv.setItem(25, toggle(Material.GOLDEN_APPLE, "Leczenie zwycięzcy", c.healWinner, "Pełne HP i głód po wygranej."));

        // rząd 3
        inv.setItem(28, item(Material.GOLD_INGOT, "§eKomenda nagrody",
                "§7Wykonywana z konsoli dla zwycięzcy.",
                "§7Użyj §f%player%§7 jako nazwy gracza.", "",
                "§7Aktualnie: " + (c.rewardCommand.isEmpty() ? "§cbrak" : "§f/" + c.rewardCommand), "",
                "§eLPM §7- ustaw   §ePPM §7- usuń"));
        inv.setItem(29, item(Material.GOLDEN_AXE, "§eNowy teren z różdżki",
                "§7Zastępuje teren tej klatki aktualnym", "§7zaznaczeniem.", "",
                "§eKliknij, aby zastosować"));
        inv.setItem(30, item(Material.ENDER_EYE, "§eTeleport do klatki", "§eKliknij, aby się przenieść"));
        inv.setItem(31, item(Material.LEVER, "§cWymuś otwarcie", "§7Kończy walkę bez zwycięzcy.",
                "", "§7Walka trwa: " + yn(c.state == Cage.State.LOCKED)));
        inv.setItem(32, item(Material.BRICKS, "§ePrzywróć bloki teraz",
                "§7Cofa zmiany postawione w klatce.", "§7Zapamiętanych bloków: §f" + c.original.size()));

        inv.setItem(45, item(Material.ARROW, "§e« Wróć do listy"));
        inv.setItem(53, item(Material.TNT, "§c§lUsuń klatkę", "§7Nieodwracalne!", "", "§eKliknij, aby usunąć"));
    }

    private void clickEdit(Player p, Holder h, InventoryClickEvent e) {
        Cage c = plugin.cages().get(h.cageId);
        if (c == null) {
            openMain(p, 0);
            return;
        }
        int slot = e.getRawSlot();
        boolean right = e.isRightClick();
        boolean shift = e.isShiftClick();

        switch (slot) {
            case 10 -> c.god = right ? c.god.prev() : c.god.next();
            case 11 -> {
                prompt(p, Kind.RENAME, c, "Wpisz na czacie nową nazwę klatki (np. §fHadesa§7) lub §fanuluj§7.");
                return;
            }
            case 12 -> c.minPlayers = Math.max(2, Math.min(8, c.minPlayers + (right ? -1 : 1)));
            case 13 -> c.allowPlace = !c.allowPlace;
            case 14 -> c.breakMode = c.breakMode.next();
            case 15 -> c.restoreBlocks = !c.restoreBlocks;
            case 16 -> {
                int step = shift ? 1 : 5;
                c.restoreDelay = Math.max(0, Math.min(300, c.restoreDelay + (right ? -step : step)));
            }
            case 19 -> c.blockTeleport = !c.blockTeleport;
            case 20 -> c.blockCommands = !c.blockCommands;
            case 21 -> c.particles = !c.particles;
            case 22 -> c.sounds = !c.sounds;
            case 23 -> c.titles = !c.titles;
            case 24 -> c.actionBar = !c.actionBar;
            case 25 -> c.healWinner = !c.healWinner;
            case 28 -> {
                if (right) {
                    c.rewardCommand = "";
                } else {
                    prompt(p, Kind.REWARD, c,
                            "Wpisz komendę nagrody (bez /, np. §fgive %player% diamond 5§7) lub §fanuluj§7.");
                    return;
                }
            }
            case 29 -> applySelection(p, c);
            case 30 -> {
                teleport(p, c);
                return;
            }
            case 31 -> {
                plugin.cages().forceOpen(c);
                plugin.say(p, "Klatka otwarta.");
            }
            case 32 -> {
                if (c.state == Cage.State.LOCKED) {
                    plugin.say(p, "§cNie można przywracać bloków w trakcie walki.");
                } else {
                    plugin.cages().restore(c);
                    plugin.say(p, "Bloki przywrócone.");
                }
            }
            case 45 -> {
                openMain(p, 0);
                return;
            }
            case 53 -> {
                openConfirm(p, c);
                return;
            }
            default -> {
                return;
            }
        }
        plugin.cages().save();
        populateEdit(e.getInventory(), c);
    }

    private void applySelection(Player p, Cage c) {
        if (c.state == Cage.State.LOCKED) {
            plugin.say(p, "§cNie można zmieniać terenu w trakcie walki.");
            return;
        }
        WandManager.Selection s = plugin.wand().get(p);
        if (!s.complete()) {
            plugin.say(p, "§cNajpierw zaznacz teren różdżką.");
            return;
        }
        Cage ov = plugin.cages().findOverlap(s.p1, s.p2, c);
        if (ov != null) {
            plugin.say(p, "§cZaznaczenie nachodzi na klatkę §f" + ov.name + "§c.");
            return;
        }
        plugin.cages().restore(c);
        c.setRegion(s.p1, s.p2);
        plugin.say(p, "Teren klatki zaktualizowany: §f" + c.sizeX() + "x" + c.sizeY() + "x" + c.sizeZ());
    }

    private void teleport(Player p, Cage c) {
        World w = Bukkit.getWorld(c.world);
        if (w == null) {
            plugin.say(p, "§cŚwiat §f" + c.world + " §cnie jest załadowany.");
            return;
        }
        p.closeInventory();
        p.teleport(c.center(w));
        plugin.say(p, "Przeniesiono do klatki §f" + c.name + "§7.");
    }

    private void prompt(Player p, Kind kind, Cage c, String text) {
        prompts.put(p.getUniqueId(), new Prompt(kind, c.id));
        p.closeInventory();
        plugin.say(p, text);
    }

    // ================================================================ CONFIRM

    private void openConfirm(Player p, Cage c) {
        Holder h = new Holder(Type.CONFIRM, c.id, 0);
        Inventory inv = Bukkit.createInventory(h, 27, "§8» §cUsunąć klatkę " + c.name + "?");
        h.inv = inv;
        border(inv);
        inv.setItem(11, item(Material.LIME_CONCRETE, "§a§lTAK, usuń", "§7Klatka zostanie usunięta."));
        inv.setItem(13, item(c.god.icon(), c.god.color() + "§lKlatka " + c.name));
        inv.setItem(15, item(Material.RED_CONCRETE, "§c§lNIE, wróć"));
        p.openInventory(inv);
    }

    private void clickConfirm(Player p, Holder h, InventoryClickEvent e) {
        Cage c = plugin.cages().get(h.cageId);
        if (c == null) {
            openMain(p, 0);
            return;
        }
        if (e.getRawSlot() == 11) {
            plugin.cages().delete(c);
            plugin.say(p, "Klatka §f" + c.name + " §7została usunięta.");
            openMain(p, 0);
        } else if (e.getRawSlot() == 15) {
            openEdit(p, c);
        }
    }

    // ================================================================ eventy

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!p.hasPermission("godcages.admin")) {
            p.closeInventory();
            return;
        }
        switch (h.type) {
            case MAIN -> clickMain(p, h, e);
            case GODS -> clickGods(p, e);
            case EDIT -> clickEdit(p, h, e);
            case CONFIRM -> clickConfirm(p, h, e);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        prompts.remove(e.getPlayer().getUniqueId());
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        Prompt pr = prompts.remove(e.getPlayer().getUniqueId());
        if (pr == null) return;
        e.setCancelled(true);
        String text = e.getMessage().trim();
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> handlePrompt(p, pr, text));
    }

    private void handlePrompt(Player p, Prompt pr, String text) {
        Cage c = pr.cageId() == null ? null : plugin.cages().get(pr.cageId());

        if (text.equalsIgnoreCase("anuluj")) {
            plugin.say(p, "Anulowano.");
            if (c != null) openEdit(p, c); else openMain(p, 0);
            return;
        }

        switch (pr.kind()) {
            case NEW_CUSTOM -> {
                String name = text.length() > 24 ? text.substring(0, 24) : text;
                createCage(p, God.ZEUS, name);
            }
            case RENAME -> {
                if (c == null) return;
                c.name = text.length() > 24 ? text.substring(0, 24) : text;
                plugin.cages().save();
                openEdit(p, c);
            }
            case REWARD -> {
                if (c == null) return;
                c.rewardCommand = text.startsWith("/") ? text.substring(1) : text;
                plugin.cages().save();
                plugin.say(p, "Ustawiono komendę nagrody: §f/" + c.rewardCommand);
                openEdit(p, c);
            }
        }
    }
}
