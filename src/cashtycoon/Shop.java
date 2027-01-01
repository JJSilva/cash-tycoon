package cashtycoon;

import java.io.File;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.*;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

/** The shop menus, and paying for things. */
final class Shop implements Listener {
    enum Section {
        FOOD("Food", Material.COOKED_BEEF), WEAPONS("Weapons & Armor", Material.DIAMOND_SWORD), BLOCKS("Blocks", Material.BRICKS),
        HOUSES("Houses", Material.OAK_DOOR), BUILDINGS("Forts & Mansions", Material.STONE_BRICKS), VEHICLES("Vehicles", Material.MINECART),
        MINING("Mining", Material.DIAMOND_PICKAXE);
        final String title; final Material icon;
        Section(String title, Material icon) { this.title = title; this.icon = icon; }
        static Section of(String s) { try { return valueOf(s.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return null; } }
    }
    /** What you get, or null for a trip to an ocean mine, how it looks in the menu, and whether it needs a second click because it is a big purchase. */
    record Offer(ItemStack goods, ItemStack icon, String name, long price, List<String> about, boolean confirm) {}

    private static final int MINE = 13, HOME = 20, OCEAN = 24, BOARD = 26, PAGE = 45, BACK = 45, PREVIOUS = 48, CASH = 49, NEXT = 50, CLOSE = 53;

    /** An open menu. No section means the front page. */
    private static final class Menu implements InventoryHolder {
        final Section section; final int page; Inventory inv; int armed = -1;
        Menu(Section section, int page) { this.section = section; this.page = page; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final CashTycoon plugin;
    private Map<Section, List<Offer>> offers = Map.of();

    Shop(CashTycoon plugin) { this.plugin = plugin; }

    // ---- shop.yml ----

    static Map<Section, List<Offer>> read(File file, List<Custom> custom) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.load(file);
        Map<Section, List<Offer>> out = new EnumMap<>(Section.class);
        for (Section s : Section.values()) {
            String key = s.name().toLowerCase(Locale.ROOT);
            List<Offer> list = new ArrayList<>();
            if (s.ordinal() < Section.HOUSES.ordinal()) {
                for (Map<?, ?> m : c.getMapList(key)) list.add(item(key, m));
            } else {
                ConfigurationSection prices = c.getConfigurationSection(key);
                if (prices != null) for (String id : prices.getKeys(false)) {
                    long price = price(prices.get(id), key + "." + id);
                    list.add(s == Section.MINING ? trip(id, price) : s == Section.VEHICLES ? vehicle(id, price) : building(id, price, key));
                }
            }
            if (s == Section.HOUSES || s == Section.BUILDINGS)
                for (Custom o : custom) if (o.plan().house() == (s == Section.HOUSES)) list.add(building(o.plan().id(), o.price(), key));
            out.put(s, List.copyOf(list));
        }
        return out;
    }
    void use(Map<Section, List<Offer>> offers) { this.offers = offers; }

    /** An older shop.yml with something new added to the end of a section, or null if it is there already or there is no list to add it to. */
    static String with(String text, String section, String id, long price) {
        List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
        int last = -1;
        String indent = null;
        boolean here = false;
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i), t = l.strip();
            if (t.isEmpty() || t.startsWith("#")) continue;
            if (!Character.isWhitespace(l.charAt(0))) { here = t.matches(section + ":\\s*(#.*)?"); continue; }
            if (!here) continue;
            if (t.startsWith(id + ":")) return null;
            if (indent == null) indent = l.substring(0, l.indexOf(t));
            last = i;
        }
        if (indent == null) return null;
        lines.add(last + 1, indent + id + ": " + price + (lines.get(last).endsWith("\r") ? "\r" : ""));
        return String.join("\n", lines);
    }
    private static long price(Object v, String where) {
        if (!(v instanceof Integer || v instanceof Long) || ((Number) v).longValue() < 0)
            throw new IllegalArgumentException("shop.yml " + where + ": the price must be a whole number, 0 or more, but got " + v);
        return ((Number) v).longValue();
    }
    private static Offer item(String key, Map<?, ?> m) {
        String where = key + ": " + m.get("item");
        Material type = Material.matchMaterial(String.valueOf(m.get("item")));
        if (type == null || !type.isItem() || type.isAir()) throw new IllegalArgumentException("shop.yml " + where + " is not an item");
        int amount = !m.containsKey("amount") ? 1 : m.get("amount") instanceof Integer n ? n : 0;
        if (amount < 1 || amount > type.getMaxStackSize()) throw new IllegalArgumentException("shop.yml " + where + ": amount must be 1 to " + type.getMaxStackSize());
        ItemStack goods = new ItemStack(type, amount);
        if (m.get("enchants") instanceof Map<?, ?> all) for (Map.Entry<?, ?> e : all.entrySet()) {
            Enchantment k = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(e.getKey().toString().toLowerCase(Locale.ROOT)));
            if (k == null || !(e.getValue() instanceof Integer level) || level < 1 || level > 255) throw new IllegalArgumentException("shop.yml " + where + ": bad enchant " + e);
            goods.addUnsafeEnchantment(k, level);
        }
        String name = m.get("name") == null ? null : m.get("name").toString();
        if (name != null) goods.editMeta(i -> i.customName(plain(name, NamedTextColor.GOLD)));
        return new Offer(goods, goods, name != null ? name : pretty(type) + (amount > 1 ? " x" + amount : ""), price(m.get("price"), where), List.of(), false);
    }
    private static Offer building(String id, long price, String key) {
        Buildings.Plan p = Buildings.ALL.get(id);
        if (p == null) throw new IllegalArgumentException("shop.yml " + key + ": there is no building called " + id);
        Canvas c = Buildings.draw(id);
        String size = size(c);
        return new Offer(deed(id),
                new ItemStack(Material.matchMaterial(p.icon())), p.name(), price, switch (id) {
            case "velodrome" -> List.of(size, "A cycling track with bikes to ride");
            case "emeraldmansion" -> List.of(size, "Made of exactly 1,000,000 blocks", "29 lit beacons on top");
            default -> List.of(size);
        }, true);
    }
    private static String size(Canvas c) { return c.width + " x " + c.depth + " blocks, " + c.height() + " tall"; }
    /** The paper that builds something when you right-click. */
    static ItemStack deed(String id) {
        return token(Material.PAPER, Buildings.ALL.get(id).name(), Builder.DEED, id, "Hold it to see where it goes.", "Right-click to build it.", size(Buildings.draw(id)));
    }
    private static Offer vehicle(String id, long price) {
        Vehicles.Kind k = Vehicles.Kind.of(id);
        if (k == null) throw new IllegalArgumentException("shop.yml vehicles: there is no vehicle called " + id);
        return new Offer(Vehicles.item(k), new ItemStack(k.icon), k.title, price, k.help, true);
    }
    private static Offer trip(String id, long price) {
        if (!id.equals("oceanmine")) throw new IllegalArgumentException("shop.yml mining: there is no trip called " + id);
        return new Offer(null, new ItemStack(Material.DIAMOND_ORE), "Ocean Ore Mine", price, List.of("Takes you to a 20 x 20 x 20 block of ore", "in the middle of the ocean", "Every ore you mine pays cash",
                "Bring a pickaxe!", "Buying again replaces your old one"), true);
    }
    /** An item that stands for something bigger. */
    static ItemStack token(Material type, String name, NamespacedKey key, String value, String... lore) {
        ItemStack i = new ItemStack(type);
        i.editMeta(m -> {
            m.customName(plain(name, NamedTextColor.GOLD));
            m.lore(Arrays.stream(lore).map(l -> plain(l, NamedTextColor.GRAY)).toList());
            m.setEnchantmentGlintOverride(true);
            m.setMaxStackSize(1);
            m.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
        });
        return i;
    }
    static String tokenOf(ItemStack i, NamespacedKey key) {
        return i == null || !i.hasItemMeta() ? null : i.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    // ---- menus ----

    void open(Player p, Section section) { open(p, section, 0); }
    private void open(Player p, Section section, int page) {
        Menu m = new Menu(section, page);
        m.inv = Bukkit.createInventory(m, section == null ? 27 : 54, Component.text(section == null ? "Shop" : "Shop: " + section.title));
        draw(p, m);
        p.openInventory(m.inv);
    }
    private void draw(Player p, Menu m) {
        m.inv.clear();
        Base b = plugin.baseOf(p.getUniqueId());
        ItemStack cash = icon(new ItemStack(Material.EMERALD), b == null ? "No base yet" : "You have $" + CashTycoon.money(b.cash), NamedTextColor.GREEN,
                b == null ? List.of("Claim a base to start earning") : List.of("Collect more at your base"));
        if (m.section == null) {
            for (Section s : Section.values()) m.inv.setItem(frontSlot(s), icon(new ItemStack(s.icon), s.title, NamedTextColor.GOLD, List.of("Click to look")));
            m.inv.setItem(MINE, icon(new ItemStack(Material.CHEST), "My Buildings", NamedTextColor.AQUA, List.of("Move or delete one")));
            m.inv.setItem(HOME, icon(new ItemStack(Material.RED_BED), "Go to My Base", NamedTextColor.AQUA, List.of(b == null ? "Claim a base first" : "Click to go home")));
            m.inv.setItem(OCEAN, icon(new ItemStack(Material.HEART_OF_THE_SEA), "Go to My Ocean Mine", NamedTextColor.AQUA, List.of(plugin.oceanMine.has(p) ? "Click to go back to it, free" : "Buy one under Mining first")));
            m.inv.setItem(BOARD, icon(new ItemStack(Material.FILLED_MAP), "Play Block Barons", NamedTextColor.AQUA, List.of("A board game out at sea, free")));
            m.inv.setItem(22, cash);
            return;
        }
        List<Offer> all = offers.get(m.section);
        for (int i = 0; i < PAGE && m.page * PAGE + i < all.size(); i++) {
            boolean armed = m.armed == i;
            Offer o = all.get(m.page * PAGE + i);
            List<Component> lore = new ArrayList<>();
            boolean can = b != null && b.cash >= o.price;
            lore.add(plain("$" + CashTycoon.money(o.price), can ? NamedTextColor.GREEN : NamedTextColor.RED));
            o.about.forEach(l -> lore.add(plain(l, NamedTextColor.GRAY)));
            if (armed) lore.add(plain("Click again to buy!", NamedTextColor.YELLOW));
            ItemStack icon = o.icon.clone();
            icon.editMeta(t -> { t.customName(plain(o.name, NamedTextColor.GOLD)); t.lore(lore); t.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); if (armed) t.setEnchantmentGlintOverride(true); });
            m.inv.setItem(i, icon);
        }
        m.inv.setItem(BACK, icon(new ItemStack(Material.ARROW), "Back", NamedTextColor.WHITE, List.of()));
        m.inv.setItem(CASH, cash);
        m.inv.setItem(CLOSE, icon(new ItemStack(Material.BARRIER), "Close", NamedTextColor.RED, List.of()));
        if (m.page > 0) m.inv.setItem(PREVIOUS, icon(new ItemStack(Material.SPECTRAL_ARROW), "Previous page", NamedTextColor.WHITE, List.of()));
        if ((m.page + 1) * PAGE < all.size()) m.inv.setItem(NEXT, icon(new ItemStack(Material.SPECTRAL_ARROW), "Next page", NamedTextColor.WHITE, List.of()));
    }
    private static int frontSlot(Section s) { return s == Section.MINING ? 4 : 10 + s.ordinal() + (s.ordinal() > 2 ? 1 : 0); }

    @EventHandler public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder(false) instanceof Menu) e.setCancelled(true); }
    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != m.inv || !(e.getWhoClicked() instanceof Player p) || e.getClick() == ClickType.DOUBLE_CLICK) return;
        int slot = e.getSlot();
        if (m.section == null) {
            for (Section s : Section.values()) if (slot == frontSlot(s)) later(p, m, () -> open(p, s));
            if (slot == MINE) later(p, m, () -> p.performCommand("shop mine"));
            if (slot == HOME) later(p, m, () -> { p.closeInventory(); plugin.goHome(p); });
            if (slot == BOARD) later(p, m, () -> { p.closeInventory(); plugin.barons.visit(p); });
            if (slot == OCEAN) later(p, m, () -> { p.closeInventory(); plugin.oceanMine.visit(p); });
            return;
        }
        List<Offer> all = offers.get(m.section);
        int at = m.page * PAGE + slot;
        if (slot == BACK) later(p, m, () -> open(p, null));
        else if (slot == CLOSE) later(p, m, p::closeInventory);
        else if (slot == PREVIOUS && m.page > 0) later(p, m, () -> open(p, m.section, m.page - 1));
        else if (slot == NEXT && (m.page + 1) * PAGE < all.size()) later(p, m, () -> open(p, m.section, m.page + 1));
        else if (slot < PAGE && at < all.size()) {
            Offer o = all.get(at);
            if (o.confirm && m.armed != slot && canBuy(p, o)) { m.armed = slot; p.playSound(p, Sound.UI_BUTTON_CLICK, 0.5f, 1.4f); }
            else { if (!o.confirm || m.armed == slot) buy(p, o); m.armed = -1; }
            draw(p, m);
        }
    }
    /** Menus must not be swapped in the middle of a click. */
    private void later(Player p, Menu from, Runnable r) {
        p.playSound(p, Sound.UI_BUTTON_CLICK, 0.5f, 1);
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder(false) == from) r.run(); });
    }

    // ---- buying ----

    private boolean canBuy(Player p, Offer o) {
        Base b = plugin.baseOf(p.getUniqueId());
        String no = b == null ? "Claim a base first, so you can earn some cash."
                : b.cash < o.price ? o.name + " costs $" + CashTycoon.money(o.price) + ". You need $" + CashTycoon.money(o.price - b.cash) + " more."
                : o.goods == null ? plugin.oceanMine.busy(p) ? "You're already on your way." : null
                : !fits(p, o.goods) ? "Your inventory is full." : null;
        if (no == null) return true;
        CashTycoon.say(p, no, NamedTextColor.RED);
        p.playSound(p, Sound.ENTITY_VILLAGER_NO, 0.7f, 1);
        return false;
    }
    private static boolean fits(Player p, ItemStack goods) {
        int room = 0;
        for (ItemStack i : p.getInventory().getStorageContents())
            room += i == null || i.isEmpty() ? goods.getMaxStackSize() : i.isSimilar(goods) ? i.getMaxStackSize() - i.getAmount() : 0;
        return room >= goods.getAmount();
    }
    private void buy(Player p, Offer o) {
        Base b = plugin.baseOf(p.getUniqueId());
        if (!canBuy(p, o) || !b.pay(o.price)) return;
        if (o.goods == null) {
            CashTycoon.say(p, "Bought " + o.name + " for $" + CashTycoon.money(o.price) + ".", NamedTextColor.GOLD);
            plugin.oceanMine.buy(p, b, o.price);
            return;
        }
        p.getInventory().addItem(o.goods.clone());
        plugin.saveData();
        CashTycoon.say(p, "Bought " + o.name + " for $" + CashTycoon.money(o.price) + "." + (o.confirm ? " Hold it and right-click to use it." : ""), NamedTextColor.GOLD);
        p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1, 1);
    }

    // ---- helpers ----

    static ItemStack icon(ItemStack i, String name, NamedTextColor color, List<String> lore) {
        i.editMeta(m -> { m.customName(plain(name, color)); m.lore(lore.stream().map(l -> plain(l, NamedTextColor.GRAY)).toList()); m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); });
        return i;
    }
    static Component plain(String s, NamedTextColor color) { return Component.text(s, color).decoration(TextDecoration.ITALIC, false); }
    static String pretty(Material m) {
        StringBuilder b = new StringBuilder();
        for (String w : m.name().toLowerCase(Locale.ROOT).split("_")) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return b.toString();
    }
}
