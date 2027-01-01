package cashtycoon;

import cashtycoon.Settings.*;
import io.papermc.paper.command.brigadier.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class CashTycoon extends JavaPlugin implements Listener {
    private final Map<String, Base> bases = new TreeMap<>();
    private final Map<String, Velodrome> velodromes = new TreeMap<>();
    private final Bikes bikes = new Bikes(this);
    private final Map<String, TextDisplay> signs = new HashMap<>();
    private final Map<UUID, String> standingOn = new HashMap<>();
    private Settings settings;
    private boolean loaded, dirty;
    private int seconds;
    final Shop shop = new Shop(this);
    private final MyBuildings mine = new MyBuildings(this);
    final Builder builder = new Builder(this);
    private final Vehicles vehicles = new Vehicles(this);
    final OceanMine oceanMine = new OceanMine(this);
    final BaronsTable barons = new BaronsTable(this);

    private void useShop(java.util.function.Consumer<String> problem) throws Exception {
        File folder = new File(getDataFolder(), "custom");
        folder.mkdirs();
        List<Custom> custom = Custom.readAll(folder, problem);
        Buildings.use(custom);
        shop.use(Shop.read(shopFile(), custom));
    }
    @Override public void onEnable() {
        saveDefaultConfig();
        try {
            addNewSectionsToOldConfig();
            settings = readSettings();
            settings.warnings().forEach(getLogger()::warning);
            if (!shopFile().exists()) saveResource("shop.yml", false); else addNewThingsToOldShop();
            useShop(getLogger()::warning);
            loadData();
            builder.load();
            loaded = true;
        } catch (Exception e) {
            getLogger().severe("Not starting, and leaving your files untouched: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        for (Listener l : List.of(this, shop, mine, builder, vehicles, bikes, oceanMine, barons)) getServer().getPluginManager().registerEvents(l, this);
        oceanMine.start();
        barons.start();
        registerCommand("board", "Play Block Barons, a board game out at sea", new BasicCommand() {
            @Override public void execute(CommandSourceStack from, String[] a) { if (from.getSender() instanceof Player p) barons.visit(p); }
        });
        registerCommand("tycoon", "Cash Tycoon commands", new BasicCommand() {
            @Override public void execute(CommandSourceStack from, String[] a) { command(from.getSender(), a); }
            @Override public Collection<String> suggest(CommandSourceStack from, String[] a) { return complete(from.getSender(), a); }
        });
        registerCommand("shop", "Spend your cash", new BasicCommand() {
            @Override public void execute(CommandSourceStack from, String[] a) {
                if (!(from.getSender() instanceof Player p)) return;
                if (a.length > 0 && a[0].equalsIgnoreCase("mine")) mine.open(p); else shop.open(p, a.length == 0 ? null : Shop.Section.of(a[0]));
            }
            @Override public Collection<String> suggest(CommandSourceStack from, String[] a) {
                String typed = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
                return a.length > 1 ? List.of() : java.util.stream.Stream.concat(java.util.stream.Stream.of("mine"), Arrays.stream(Shop.Section.values()).map(x -> x.name().toLowerCase(Locale.ROOT))).filter(x -> x.startsWith(typed)).toList();
            }
        });
        getServer().getScheduler().runTaskTimer(this, () -> { builder.tick(); vehicles.tick(); barons.tick(); }, 1, 1);
        // Repaint pads once worlds are up, so bases from older versions get the new ones.
        getServer().getScheduler().runTask(this, () -> bases.values().forEach(b -> {
            World w = getServer().getWorld(b.world);
            if (w != null) drawPads(b, w);
        }));
        // Finish any velodrome the last shutdown interrupted.
        getServer().getScheduler().runTask(this, () -> velodromes.values().forEach(v -> { if (!v.built) build(v, getServer().getConsoleSender()); }));
        getServer().getScheduler().runTaskTimer(this, bikes::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, this::everySecond, 20, 20);
        getLogger().info("Ready: " + settings.upgrades().size() + " upgrades, " + bases.size() + " bases, " + velodromes.size() + " velodromes");
    }

    @Override public void onDisable() {
        bikes.removeAll();
        barons.removeAll();
        builder.finishAll();
        signs.values().forEach(Entity::remove);
        signs.clear();
        if (loaded) saveData();
    }

    // ---- settings and saving ----

    /** Older configs get each section they don't have yet added at the end; everything else stays as edited. */
    private void addNewSectionsToOldConfig() throws Exception {
        Path f = new File(getDataFolder(), "config.yml").toPath();
        String ours;
        try (InputStream in = getResource("config.yml")) { ours = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); }
        int levels = ours.indexOf("# --- Levels ---"), ocean = ours.indexOf("# --- Ocean mine ---");
        for (var add : List.of(Map.entry("levels", ours.substring(levels, ocean)), Map.entry("ocean-mine", ours.substring(ocean)))) {
            YamlConfiguration c = new YamlConfiguration();
            c.load(f.toFile());
            if (c.contains(add.getKey())) continue;
            Files.writeString(f, "\n\n" + add.getValue(), StandardOpenOption.APPEND);
            getLogger().info("Added the new " + add.getKey() + " section to config.yml");
        }
    }

    /** Older shops get each new thing once. After that it's up to whoever edits the file. */
    private void addNewThingsToOldShop() throws Exception {
        YamlConfiguration d = new YamlConfiguration(), ours = new YamlConfiguration();
        if (dataFile().exists()) d.load(dataFile());
        try (InputStream in = getResource("shop.yml")) { ours.loadFromString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)); }
        String text = Files.readString(shopFile().toPath());
        List<String> added = new ArrayList<>();
        for (String thing : NEW_IN_SHOP) {
            String[] at = thing.split("\\.");
            String more = d.getStringList("added-to-shop").contains(thing) || at[1].equals("velodrome") && d.getBoolean("velodrome-in-shop") ? null
                    : at[0].equals("mining") && !text.matches("(?s)(.*\\n)?mining:.*") ? text.stripTrailing() + "\n\n# Trips to places where you mine for cash. What the ores pay is in config.yml\nmining:\n  " + at[1] + ": " + ours.getLong(thing) + "\n"
                    : Shop.with(text, at[0], at[1], ours.getLong(thing));
            if (more != null) { text = more; added.add(at[1]); }
        }
        if (added.isEmpty()) return;
        new YamlConfiguration().loadFromString(text); // stops here, with the file untouched, if that would break it
        Path tmp = new File(getDataFolder(), "shop.yml.tmp").toPath();
        Files.writeString(tmp, text);
        Files.move(tmp, shopFile().toPath(), StandardCopyOption.REPLACE_EXISTING);
        getLogger().info("Added to shop.yml: " + String.join(", ", added));
    }
    private static final List<String> NEW_IN_SHOP = List.of("buildings.velodrome", "vehicles.motorcycle", "vehicles.car", "vehicles.monstertruck", "vehicles.sportscar", "buildings.emeraldmansion", "mining.oceanmine");

    private Settings readSettings() throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.load(new File(getDataFolder(), "config.yml"));
        Settings s = Settings.load(c);
        Bukkit.createBlockData(blockName(s.floor()));
        for (Upgrade u : s.upgrades().values()) {
            for (Box b : u.build()) {
                try { Bukkit.createBlockData(blockName(b.block())); }
                catch (IllegalArgumentException e) { throw new IllegalArgumentException("upgrades." + u.id() + ".build: unknown block " + b.block()); }
            }
            if (u.dropItem() != null) {
                Material m = Material.matchMaterial(u.dropItem());
                if (m == null || !m.isItem() || m.isAir()) throw new IllegalArgumentException("upgrades." + u.id() + ".drops: unknown item " + u.dropItem());
            }
        }
        Levels l = s.levels();
        List<String> blocks = new ArrayList<>(l.floors());
        blocks.add(l.walls());
        l.looks().forEach(k -> blocks.add(k.block()));
        for (String b : blocks) {
            try { Bukkit.createBlockData(blockName(b)); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("levels: unknown block " + b); }
        }
        for (Look k : l.looks()) {
            Material m = Material.matchMaterial(k.item());
            if (m == null || !m.isItem() || m.isAir()) throw new IllegalArgumentException("levels.looks: unknown item " + k.item());
        }
        List<String> mined = new ArrayList<>(List.of(s.ocean().filler()));
        s.ocean().ores().forEach(o -> mined.add(o.block()));
        for (String b : mined) {
            Material m = Material.getMaterial(b);
            if (m == null || !m.isBlock() || !m.isSolid() || m.hasGravity()) throw new IllegalArgumentException("ocean-mine: " + b + " is not a solid block that stays put");
        }
        return s;
    }
    private static String blockName(String s) { return s.toLowerCase(Locale.ROOT); }

    private File shopFile() { return new File(getDataFolder(), "shop.yml"); }
    private File dataFile() { return new File(getDataFolder(), "data.yml"); }

    private void loadData() throws Exception {
        if (!dataFile().exists()) return;
        YamlConfiguration d = new YamlConfiguration();
        d.load(dataFile());
        ConfigurationSection tracks = d.getConfigurationSection("velodromes");
        if (tracks != null) for (String id : tracks.getKeys(false)) {
            ConfigurationSection c = tracks.getConfigurationSection(id);
            Velodrome v = new Velodrome(id, c.getString("world"), c.getInt("x"), c.getInt("y"), c.getInt("z"));
            v.built = c.getBoolean("built");
            velodromes.put(id, v);
        }
        oceanMine.load(d.getConfigurationSection("ocean-mines"));
        barons.load(d.getConfigurationSection("block-barons"));
        ConfigurationSection all = d.getConfigurationSection("bases");
        if (all == null) return;
        for (String id : all.getKeys(false)) {
            ConfigurationSection c = all.getConfigurationSection(id);
            Base b = new Base(id, c.getString("world"), c.getInt("x"), c.getInt("y"), c.getInt("z"));
            if (c.isString("owner")) {
                b.owner = UUID.fromString(c.getString("owner"));
                b.ownerName = c.getString("owner-name", "?");
            }
            b.cash = c.getLong("cash");
            b.collector = c.getLong("collector");
            b.owned.addAll(c.getStringList("upgrades"));
            b.level = Math.max(1, c.getInt("level", 1));
            b.levelDroppers = Math.max(0, c.getInt("level-droppers"));
            b.boosts = Math.max(0, c.getInt("overdrives"));
            bases.put(id, b);
        }
    }

    void saveData() {
        YamlConfiguration d = new YamlConfiguration();
        for (Base b : bases.values()) {
            ConfigurationSection c = d.createSection("bases." + b.id);
            c.set("world", b.world); c.set("x", b.x); c.set("y", b.y); c.set("z", b.z);
            if (b.owner != null) { c.set("owner", b.owner.toString()); c.set("owner-name", b.ownerName); }
            c.set("cash", b.cash); c.set("collector", b.collector);
            c.set("upgrades", new ArrayList<>(b.owned));
            c.set("level", b.level); c.set("level-droppers", b.levelDroppers); c.set("overdrives", b.boosts);
        }
        d.set("added-to-shop", NEW_IN_SHOP);
        oceanMine.save(d.createSection("ocean-mines"));
        barons.save(d.createSection("block-barons"));
        for (Velodrome v : velodromes.values()) if (!v.bought) {
            ConfigurationSection c = d.createSection("velodromes." + v.id);
            c.set("world", v.world); c.set("x", v.x); c.set("y", v.y); c.set("z", v.z); c.set("built", v.built);
        }
        try {
            // Write beside the real file and swap, so a crash can't leave half a save.
            Path tmp = new File(getDataFolder(), "data.yml.tmp").toPath();
            Files.writeString(tmp, d.saveToString());
            Files.move(tmp, dataFile().toPath(), StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            getLogger().severe("Could not save progress: " + e);
        }
    }

    // ---- the game loop ----

    private void everySecond() {
        seconds++;
        for (Base b : bases.values()) {
            Player p = b.owner == null ? null : getServer().getPlayer(b.owner);
            if (p != null) {
                b.earn(settings);
                dirty = true;
                if (!bikes.riding(p) && !Builder.holdsDeed(p) && Vehicles.kindOf(p.getVehicle()) == null) p.sendActionBar(Component.text("Cash $" + money(b.cash) + "   +$" + money(b.income(settings))
                        + "/s   Collector $" + money(b.collector), NamedTextColor.GREEN));
            }
            World w = getServer().getWorld(b.world);
            if (w == null || !w.isChunkLoaded(b.x >> 4, b.z >> 4)) continue;
            updateSigns(b, w);
            if (p != null && seconds % 2 == 0) dropItems(b, w);
        }
        for (Velodrome v : velodromes.values()) {
            World w = getServer().getWorld(v.world);
            if (w != null && v.built) bikes.park(v, w);
        }
        if (dirty && seconds % 60 == 0) saveData();
    }

    private void dropItems(Base b, World w) {
        Set<Integer> near = levelsInView(b, w);
        if (near.isEmpty()) return;
        for (String id : b.owned) {
            Upgrade u = settings.upgrades().get(id);
            if (u != null && u.dropItem() != null && near.contains(1)) dropItem(b, w, 1, u.dropFrom(), u.dropItem());
        }
        for (int l : near)
            for (int i = 0; i < b.droppersOn(settings, l); i++)
                dropItem(b, w, l, Layout.dropFrom(i), settings.levels().look(l, i).item());
    }
    private void dropItem(Base b, World w, int level, Pos from, String material) {
        Location at = at(b, w, level, from).add(0.5, 0.2, 0.5);
        if (!at.isChunkLoaded()) return;
        Item item = w.dropItem(at, new ItemStack(Material.matchMaterial(material)), i -> {
            i.setPersistent(false);
            i.setCanPlayerPickup(false);
            i.setCanMobPickup(false);
            i.setVelocity(new org.bukkit.util.Vector());
        });
        getServer().getScheduler().runTaskLater(this, item::remove, 15);
    }
    /** Levels someone is on or next to. Only these drop items, so tall towers don't cause lag. */
    private static Set<Integer> levelsInView(Base b, World w) {
        Set<Integer> out = new HashSet<>();
        for (Player p : w.getPlayers()) {
            Location at = p.getLocation();
            if (Math.abs(at.getX() - b.x) > 40 || Math.abs(at.getZ() - b.z) > 40) continue;
            int l = 1 + Math.floorDiv(at.getBlockY() - b.y - 1, Layout.LEVEL);
            for (int i = l - 1; i <= l + 1; i++) if (i >= 1 && i <= b.level) out.add(i);
        }
        return out;
    }

    private void updateSigns(Base b, World w) {
        sign(b, w, "claim", settings.claim(), b.owner == null ? "Step here to\nclaim this base" : b.ownerName + "'s base", NamedTextColor.AQUA);
        sign(b, w, "collector", settings.collector(), b.owner == null ? null : "Collect $" + money(b.collector), NamedTextColor.GREEN);
        for (Upgrade u : settings.upgrades().values())
            sign(b, w, "u:" + u.id(), u.button(), !b.available(u) ? null
                    : u.name() + "\n" + (u.price() == 0 ? "FREE" : "$" + money(u.price())) + "  (+$" + money(u.income()) + "/s)", NamedTextColor.GOLD);
        for (int l = 1; l <= b.level; l++) {
            if (l > 1) sign(b, w, l, "collector" + l, Layout.COLLECTOR, "Collect $" + money(b.collector), NamedTextColor.GREEN);
            sign(b, w, l, "elevator" + l, elevatorPad(l), b.level < 2 ? null
                    : "Elevator - Level " + l + "\nJump: up   Sneak: down", NamedTextColor.AQUA);
            sign(b, w, l, "next" + l, nextPad(l), l != b.level || !b.readyForNext(settings) ? null
                    : nextName(b, w) + "\n$" + money(b.nextPrice(settings)), NamedTextColor.LIGHT_PURPLE);
            if (l < 2) continue;
            for (int i = 0; i < settings.levels().slots().size(); i++)
                sign(b, w, l, "drop" + l + "-" + i, Layout.dropperPad(i), !forSale(b, l, i) ? null
                        : settings.levels().look(l, i).name() + " Dropper\n$" + money(Base.dropperPrice(settings, l, i))
                        + "  (+$" + money(Base.dropperIncome(settings, l, i)) + "/s)", NamedTextColor.GOLD);
        }
    }
    private Pos elevatorPad(int level) { return level == 1 ? settings.levels().elevator() : Layout.ELEVATOR; }
    private Pos nextPad(int level) { return level == 1 ? settings.levels().next() : Layout.NEXT; }
    private static int maxLevel(Base b, World w) { return Math.max(1, (w.getMaxHeight() - b.y) / Layout.LEVEL); }
    private static String nextName(Base b, World w) {
        return b.level < maxLevel(b, w) ? "Level " + (b.level + 1) : "Overdrive " + (b.boosts + 1) + " (+10% cash)";
    }
    private boolean forSale(Base b, int level, int i) {
        return b.owner != null && level == b.level && i == b.levelDroppers && i < settings.levels().slots().size();
    }

    private void sign(Base b, World w, String key, Pos pos, String text, NamedTextColor color) { sign(b, w, 1, key, pos, text, color); }
    private void sign(Base b, World w, int level, String key, Pos pos, String text, NamedTextColor color) {
        String k = b.id + "/" + key;
        TextDisplay d = signs.get(k);
        Location at = at(b, w, level, pos).add(0.5, 2.6, 0.5);
        if (text == null || !at.isChunkLoaded()) { if (d != null) { d.remove(); signs.remove(k); } return; }
        if (d == null || !d.isValid()) {
            d = w.spawn(at, TextDisplay.class, t -> { t.setPersistent(false); t.setBillboard(Display.Billboard.CENTER); });
            signs.put(k, d);
        }
        Component c = Component.text(text, color);
        if (!c.equals(d.text())) d.text(c);
    }
    private void removeSigns(Base b) {
        signs.entrySet().removeIf(e -> { if (!e.getKey().startsWith(b.id + "/")) return false; e.getValue().remove(); return true; });
    }

    // ---- building ----

    private static Location at(Base b, World w, int level, Pos p) { return at(b, w, p).add(0, (level - 1) * Layout.LEVEL, 0); }
    private static Location at(Base b, World w, Pos p) { return new Location(w, b.x + p.x(), b.y + p.y(), b.z + p.z()); }

    private void fill(Base b, World w, Box box) { fill(b, w, 1, box); }
    private void fill(Base b, World w, int level, Box box) {
        int up = (level - 1) * Layout.LEVEL;
        BlockData data = Bukkit.createBlockData(blockName(box.block()));
        for (int x = box.a().x(); x <= box.b().x(); x++)
            for (int y = box.a().y(); y <= box.b().y(); y++)
                for (int z = box.a().z(); z <= box.b().z(); z++)
                    w.getBlockAt(b.x + x, b.y + up + y, b.z + z).setBlockData(data, false);
    }
    private void pad(Base b, World w, Pos p, String block) { pad(b, w, 1, p, block); }
    private void pad(Base b, World w, int level, Pos p, String block) {
        fill(b, w, level, new Box(new Pos(p.x() - 1, 0, p.z() - 1), new Pos(p.x() + 1, 0, p.z() + 1), block));
    }
    private void drawPads(Base b, World w) {
        for (int l = 1; l <= b.level; l++) drawLevelPads(b, w, l);
        for (Upgrade u : settings.upgrades().values())
            pad(b, w, u.button(), b.available(u) ? "LIME_CONCRETE" : settings.floor());
        pad(b, w, settings.claim(), b.owner == null ? "LIGHT_BLUE_CONCRETE" : "BLUE_CONCRETE");
        pad(b, w, settings.collector(), "EMERALD_BLOCK");
    }
    private void drawLevelPads(Base b, World w, int l) {
        String floor = l == 1 ? settings.floor() : settings.levels().floor(l);
        pad(b, w, l, nextPad(l), l == b.level && b.readyForNext(settings) ? "MAGENTA_CONCRETE" : floor);
        pad(b, w, l, elevatorPad(l), b.level > 1 ? "IRON_BLOCK" : floor);
        if (l == 1) return;
        pad(b, w, l, Layout.COLLECTOR, "EMERALD_BLOCK");
        for (int i = 0; i < Layout.DROPPER_X.length; i++) pad(b, w, l, Layout.dropperPad(i), forSale(b, l, i) ? "LIME_CONCRETE" : floor);
    }
    private void buildLevel(Base b, World w, int l) {
        Layout.shell(settings.levels().floor(l), settings.levels().walls()).forEach(box -> fill(b, w, l, box));
        Layout.stairs().forEach(box -> fill(b, w, l - 1, box));
        for (int i = 0; i < b.droppersOn(settings, l); i++) buildDropper(b, w, l, i);
    }
    private void buildDropper(Base b, World w, int l, int i) {
        Layout.dropper(i, settings.levels().look(l, i).block()).forEach(box -> fill(b, w, l, box));
    }
    /** Blocks already standing where the next level would go. */
    private static int inTheWay(Base b, World w) {
        int from = Math.max(b.level * Layout.LEVEL, Settings.HEIGHT + 1), count = 0, h = Settings.HALF;
        for (int y = from; y < (b.level + 1) * Layout.LEVEL; y++) for (int x = -h; x <= h; x++) for (int z = -h; z <= h; z++)
            if (!w.getBlockAt(b.x + x, b.y + y, b.z + z).getType().isAir()) count++;
        return count;
    }
    private boolean redraw(Base b) { return redraw(b, b.level); }
    private boolean redraw(Base b, int oldLevel) {
        World w = getServer().getWorld(b.world);
        if (w == null) return false;
        int h = Settings.HALF;
        int top = oldLevel == 1 ? Settings.HEIGHT : Math.max(Settings.HEIGHT, oldLevel * Layout.LEVEL - 1);
        fill(b, w, new Box(new Pos(-h, 1, -h), new Pos(h, top, h), "AIR"));
        fill(b, w, new Box(new Pos(-h, 0, -h), new Pos(h, 0, h), settings.floor()));
        for (String id : b.owned) {
            Upgrade u = settings.upgrades().get(id);
            if (u != null) u.build().forEach(box -> fill(b, w, box));
        }
        for (int l = 2; l <= b.level; l++) buildLevel(b, w, l);
        drawPads(b, w);
        return true;
    }

    // ---- velodromes ----

    Velodrome velodrome(String id) { return velodromes.get(id); }
    /** One from the shop is ready to ride, or is about to be moved or deleted. */
    void openTrack(Velodrome v) { v.built = true; velodromes.put(v.id, v); }
    void closeTrack(String id) { Velodrome v = velodromes.remove(id); if (v != null) bikes.remove(v); }
    Settings.Ocean ocean() { return settings.ocean(); }
    /** Something to save within the next minute. */
    void changed() { dirty = true; }
    boolean turnCamera() { return settings.turnCamera(); }

    /** A velodrome is about 200,000 blocks, so it goes up a little each tick instead of freezing the server. */
    private boolean build(Velodrome v, CommandSender s) {
        World w = getServer().getWorld(v.world);
        if (w == null) return false;
        bikes.remove(v);
        v.built = false;
        Map<String, BlockData> made = new HashMap<>();
        new org.bukkit.scheduler.BukkitRunnable() {
            int x = -Velodrome.HX, z = -Velodrome.HZ;
            @Override public void run() {
                if (velodromes.get(v.id) != v) { cancel(); return; }
                long stop = System.nanoTime() + 15_000_000;
                while (System.nanoTime() < stop) {
                    for (int y = 0; y <= Velodrome.TOP; y++) {
                        BlockData data = made.computeIfAbsent(Velodrome.blockAt(x, y, z), Bukkit::createBlockData);
                        Block k = w.getBlockAt(v.x + x, v.y + y, v.z + z);
                        if (!k.getBlockData().equals(data)) k.setBlockData(data, false);
                    }
                    if (++z <= Velodrome.HZ) continue;
                    z = -Velodrome.HZ;
                    if (++x <= Velodrome.HX) continue;
                    cancel();
                    v.built = true;
                    saveData();
                    say(s, "Velodrome " + v.id + " is ready. Right-click a parked bike, or use /tycoon ride.", NamedTextColor.GREEN);
                    return;
                }
            }
        }.runTaskTimer(this, 1, 1);
        return true;
    }

    private void createVelodrome(CommandSender s, String[] a) {
        boolean force = a[a.length - 1].equalsIgnoreCase("force");
        Location at = place(s, a, 3, a.length - (force ? 1 : 0), "/tycoon create <name> velodrome");
        if (at == null) return;
        World w = at.getWorld();
        if (OceanMine.in(w)) { say(s, "Velodromes can't go in the ocean world.", NamedTextColor.RED); return; }
        Velodrome v = new Velodrome(a[1].toLowerCase(Locale.ROOT), w.getName(), at.getBlockX(), at.getBlockY(), at.getBlockZ());
        if (v.y < w.getMinHeight() || v.y + Velodrome.TOP >= w.getMaxHeight()) { say(s, "Too high or too low here.", NamedTextColor.RED); return; }
        if (taken(s, v.id)) return;
        String size = "A velodrome is " + (2 * Velodrome.HX + 1) + "x" + (2 * Velodrome.HZ + 1) + ".";
        for (Base o : bases.values()) if (v.overlaps(o)) { say(s, "Too close to " + o.id + ". " + size, NamedTextColor.RED); return; }
        for (Velodrome o : velodromes.values()) if (v.overlaps(o)) { say(s, "Too close to " + o.id + ". " + size, NamedTextColor.RED); return; }
        if (!force) {
            int count = 0;
            for (int x = -Velodrome.HX; x <= Velodrome.HX; x++) for (int y = 1; y <= Velodrome.TOP; y++) for (int z = -Velodrome.HZ; z <= Velodrome.HZ; z++)
                if (!w.getBlockAt(v.x + x, v.y + y, v.z + z).getType().isAir()) count++;
            if (count > 0) { say(s, size + " " + count + " blocks are in the way and would be erased. Move, or add 'force' to the end to erase them.", NamedTextColor.RED); return; }
        }
        velodromes.put(v.id, v);
        saveData();
        say(s, "Building velodrome " + v.id + ". This takes a little while.", NamedTextColor.YELLOW);
        build(v, s);
    }

    private void changeVelodrome(CommandSender s, Velodrome v, String how) {
        if (v.bought) { say(s, "A player bought " + v.id + ". Its owner can move or delete it in /shop mine.", NamedTextColor.RED); return; }
        if (how.equals("reset")) { say(s, "A velodrome has no owner or progress to reset. Use redraw to repair it.", NamedTextColor.RED); return; }
        if (how.equals("delete")) {
            velodromes.remove(v.id); bikes.remove(v); saveData();
            say(s, "Deleted " + v.id + ". Its blocks are still there.", NamedTextColor.GREEN);
        } else if (!v.built) say(s, v.id + " is still being built.", NamedTextColor.RED);
        else if (build(v, s)) say(s, "Rebuilding " + v.id + ".", NamedTextColor.YELLOW);
        else say(s, "World " + v.world + " isn't loaded.", NamedTextColor.RED);
    }

    private void rideBike(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { say(s, "Only players can ride.", NamedTextColor.RED); return; }
        if (bikes.riding(p)) { say(s, "You're already riding. Sneak to get off.", NamedTextColor.RED); return; }
        Location at = p.getLocation();
        Velodrome v = a.length > 1 ? velodromes.get(a[1].toLowerCase(Locale.ROOT)) : velodromes.values().stream()
                .filter(o -> o.built && o.world.equals(p.getWorld().getName()))
                .min(Comparator.comparingDouble(o -> Math.hypot(o.x - at.getX(), o.z - at.getZ()))).orElse(null);
        World w = v == null || !v.built ? null : getServer().getWorld(v.world);
        if (w == null) { say(s, "There's no finished velodrome " + (a.length > 1 ? "called " + a[1] : "in this world") + ".", NamedTextColor.RED); return; }
        int bike = java.util.concurrent.ThreadLocalRandom.current().nextInt(Bikes.COUNT);
        p.teleportAsync(bikes.beside(v, w, bike)).thenAccept(ok -> { if (ok) bikes.start(p, v, bike); });
    }

    // ---- stepping on pads ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!e.hasChangedBlock() || e.getPlayer().getGameMode() == GameMode.SPECTATOR) return;
        Player p = e.getPlayer();
        Location to = e.getTo();
        Base b = baseAt(to.getWorld().getName(), to.getBlockX(), to.getBlockY(), to.getBlockZ());
        int level = b == null ? 0 : levelAt(b, to);
        String pad = level == 0 ? null : padAt(b, level, to.getBlockX() - b.x, to.getBlockZ() - b.z);
        String key = pad == null ? null : b.id + "/" + level + "/" + pad;
        String before = key == null ? standingOn.remove(p.getUniqueId()) : standingOn.put(p.getUniqueId(), key);
        if (key != null && !key.equals(before)) step(p, b, level, pad);
    }
    /** Which level's floor these feet are on, or 0 for none. */
    private static int levelAt(Base b, Location at) {
        int up = at.getBlockY() - b.y - 1;
        int level = 1 + up / Layout.LEVEL;
        return up < 0 || up % Layout.LEVEL != 0 || level > b.level ? 0 : level;
    }
    private String padAt(Base b, int level, int x, int z) {
        if (level > 1) {
            if (Layout.COLLECTOR.padCovers(x, z)) return "collector";
            for (int i = 0; i < Layout.DROPPER_X.length; i++) if (Layout.dropperPad(i).padCovers(x, z)) return "drop:" + i;
        } else {
            String ground = groundPadAt(x, z);
            if (ground != null) return ground;
        }
        return nextPad(level).padCovers(x, z) ? "next" : null;
    }
    private String groundPadAt(int x, int z) {
        if (settings.claim().padCovers(x, z)) return "claim";
        if (settings.collector().padCovers(x, z)) return "collector";
        for (Upgrade u : settings.upgrades().values()) if (u.button().padCovers(x, z)) return "u:" + u.id();
        return null;
    }
    // ---- elevators ----

    @EventHandler(ignoreCancelled = true) public void onJump(com.destroystokyo.paper.event.player.PlayerJumpEvent e) { ride(e.getPlayer(), e.getFrom(), 1); }
    @EventHandler(ignoreCancelled = true) public void onSneak(PlayerToggleSneakEvent e) { if (e.isSneaking()) ride(e.getPlayer(), e.getPlayer().getLocation(), -1); }

    private void ride(Player p, Location from, int step) {
        Base b = baseAt(from.getWorld().getName(), from.getBlockX(), from.getBlockY(), from.getBlockZ());
        int level = b == null ? 0 : levelAt(b, from), to = level + step;
        if (level == 0 || to < 1 || to > b.level || !elevatorPad(level).padCovers(from.getBlockX() - b.x, from.getBlockZ() - b.z)) return;
        goTo(p, b, from.getWorld(), to);
    }
    private void goTo(Player p, Base b, World w, int level) {
        Location to = at(b, w, level, elevatorPad(level)).add(0.5, 1, 0.5);
        to.setYaw(p.getLocation().getYaw());
        to.setPitch(p.getLocation().getPitch());
        p.setFallDistance(0);
        p.teleportAsync(to);
        p.sendActionBar(Component.text("Level " + level, NamedTextColor.AQUA));
        p.playSound(to, Sound.BLOCK_NOTE_BLOCK_BELL, 1, 1);
    }

    private void step(Player p, Base b, int level, String pad) {
        World w = p.getWorld();
        if (pad.equals("claim")) {
            if (b.owner != null) return;
            Base mine = baseOf(p.getUniqueId());
            if (mine != null) { say(p, "You already own a base. Use /tycoon home to go there.", NamedTextColor.RED); return; }
            b.claim(p.getUniqueId(), p.getName(), settings.startingCash());
            redraw(b);
            say(p, "This base is yours! Step on the green pad to buy your first dropper.", NamedTextColor.GREEN);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1);
        } else if (!p.getUniqueId().equals(b.owner)) {
            return;
        } else if (pad.equals("collector")) {
            long got = b.collect();
            if (got == 0) return;
            say(p, "Collected $" + money(got) + ". You have $" + money(b.cash) + ".", NamedTextColor.GREEN);
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1, 1);
        } else if (pad.startsWith("drop:")) {
            int i = Integer.parseInt(pad.substring(5));
            if (!forSale(b, level, i)) return;
            String name = settings.levels().look(level, i).name() + " Dropper";
            long price = Base.dropperPrice(settings, level, i);
            if (b.buyDropper(settings) != Base.Buy.OK) { tooPoor(p, b, name, price); return; }
            buildDropper(b, w, level, i);
            drawLevelPads(b, w, level);
            bought(p, name + "! +$" + money(Base.dropperIncome(settings, level, i)) + "/s");
        } else if (pad.equals("next")) {
            if (level != b.level || !b.readyForNext(settings)) return;
            String name = nextName(b, w);
            long price = b.nextPrice(settings);
            int max = maxLevel(b, w);
            if (b.cash < price) { tooPoor(p, b, name, price); return; }
            if (b.level < max && inTheWay(b, w) > 0) {
                say(p, "Something is built where " + name + " goes. Clear the space above your base first.", NamedTextColor.RED);
                return;
            }
            if (b.buyNext(settings, max) != Base.Buy.OK) return;
            if (b.level > level) {
                buildLevel(b, w, b.level);
                drawLevelPads(b, w, level);
                drawLevelPads(b, w, b.level);
                bought(p, name + "! Take the stairs, or jump on the iron elevator pad.");
            } else bought(p, name + "! You now earn $" + money(b.income(settings)) + "/s");
        } else {
            Upgrade u = settings.upgrades().get(pad.substring(2));
            switch (b.buy(u)) {
                case OWNED, LOCKED -> { return; }
                case TOO_POOR -> { tooPoor(p, b, u.name(), u.price()); return; }
                case OK -> {
                    u.build().forEach(box -> fill(b, w, box));
                    drawPads(b, w);
                    bought(p, u.name() + "! +$" + money(u.income()) + "/s");
                }
            }
        }
        updateSigns(b, w);
        saveData();
    }
    private static void tooPoor(Player p, Base b, String what, long price) {
        say(p, what + " costs $" + money(price) + ". You need $" + money(price - b.cash) + " more.", NamedTextColor.RED);
    }
    private static void bought(Player p, String what) {
        say(p, "Bought " + what, NamedTextColor.GOLD);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1);
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { standingOn.remove(e.getPlayer().getUniqueId()); }

    // ---- protecting bases ----

    private boolean blocked(Player p, Block k) {
        return protectedAt(k.getLocation()) && (p == null || !p.hasPermission("tycoon.admin"));
    }
    @EventHandler(ignoreCancelled = true) public void onBreak(BlockBreakEvent e) { if (blocked(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) { if (blocked(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onEmpty(PlayerBucketEmptyEvent e) { if (blocked(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onFill(PlayerBucketFillEvent e) { if (blocked(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onFlow(BlockFromToEvent e) { if (blocked(null, e.getToBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onBurn(BlockBurnEvent e) { if (blocked(null, e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onMobEdit(EntityChangeBlockEvent e) { if (blocked(e.getEntity() instanceof Player p ? p : null, e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(k -> blocked(null, k)); }
    @EventHandler(ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(k -> blocked(null, k)); }

    @EventHandler(ignoreCancelled = true) public void onSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL && e.getEntity() instanceof Enemy && blocked(null, e.getLocation().getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void onHit(EntityDamageByEntityEvent e) {
        if (settings.pvp() || !(e.getEntity() instanceof Player victim)) return;
        Entity from = e.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Player s ? s : e.getDamager();
        Location at = victim.getLocation();
        if (from instanceof Player && protectedAt(at)) e.setCancelled(true);
    }

    // ---- commands ----

    private void command(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        boolean admin = s.hasPermission("tycoon.admin");
        if (Set.of("create", "reset", "redraw", "delete", "list", "give", "deed", "reload", "adopt").contains(sub) && !admin) {
            say(s, "That command is for admins.", NamedTextColor.RED);
            return;
        }
        switch (sub) {
            case "home" -> {
                if (s instanceof Player p) goHome(p); else say(s, "Only players can go home.", NamedTextColor.RED);
            }
            case "level" -> {
                Base b = s instanceof Player p ? baseOf(p.getUniqueId()) : null;
                World w = b == null ? null : getServer().getWorld(b.world);
                if (w == null) { say(s, "You don't have a base yet.", NamedTextColor.RED); return; }
                int n = 0;
                try { n = Integer.parseInt(a[1]); } catch (RuntimeException ignored) { }
                if (n < 1 || n > b.level) { say(s, "Use /tycoon level <1 to " + b.level + ">", NamedTextColor.RED); return; }
                goTo((Player) s, b, w, n);
            }
            case "ride" -> rideBike(s, a);
            case "ocean" -> { if (s instanceof Player p) oceanMine.visit(p); else say(s, "Only players can go there.", NamedTextColor.RED); }
            case "adopt" -> {
                if (!(s instanceof Player p)) { say(s, "Join the game and look at a building to use this.", NamedTextColor.RED); return; }
                Player owner = a.length < 2 ? p : getServer().getPlayerExact(a[1]);
                if (owner == null) say(s, a[1] + " needs to be online.", NamedTextColor.RED);
                else builder.adopt(p, owner.getUniqueId(), owner.getName());
            }
            case "create" -> create(s, a);
            case "reload" -> {
                try {
                    Settings read = readSettings();
                    useShop(t -> say(s, t, NamedTextColor.YELLOW));
                    settings = read;
                    settings.warnings().forEach(t -> say(s, t, NamedTextColor.YELLOW));
                    signs.values().forEach(Entity::remove);
                    signs.clear();
                    say(s, "Reloaded. If you moved pads or changed blocks, run /tycoon redraw <base>.", NamedTextColor.GREEN);
                } catch (Exception e) { say(s, "Kept the old settings. Problem: " + e.getMessage(), NamedTextColor.RED); }
            }
            case "list" -> {
                for (Velodrome v : velodromes.values()) say(s, v.id + ": velodrome" + (v.built ? "" : ", still building")
                        + " at " + v.x + " " + v.y + " " + v.z + " in " + v.world, NamedTextColor.YELLOW);
                if (bases.isEmpty()) say(s, "No bases yet. Stand somewhere open and run /tycoon create <name>.", NamedTextColor.YELLOW);
                for (Base b : bases.values()) say(s, b.id + ": " + (b.owner == null ? "free" : b.ownerName + ", level " + b.level + ", $" + money(b.cash))
                        + " at " + b.x + " " + b.y + " " + b.z + " in " + b.world, NamedTextColor.YELLOW);
            }
            case "give" -> {
                long n = -1;
                try { n = Long.parseLong(a[2]); } catch (RuntimeException ignored) { }
                if (n < 0) { say(s, "Use /tycoon give <player> <amount>", NamedTextColor.RED); return; }
                for (Base b : bases.values()) if (a[1].equalsIgnoreCase(b.ownerName)) {
                    b.cash = Base.add(b.cash, n); saveData();
                    say(s, "Gave " + b.ownerName + " $" + money(n), NamedTextColor.GREEN);
                    return;
                }
                say(s, a[1] + " doesn't own a base.", NamedTextColor.RED);
            }
            case "deed" -> {
                String id = a.length < 2 ? "" : a[1].toLowerCase(Locale.ROOT);
                if (!Buildings.ALL.containsKey(id)) { say(s, "Use /tycoon deed <building> [player]. Buildings: " + String.join(", ", Buildings.ALL.keySet()), NamedTextColor.RED); return; }
                Player to = a.length > 2 ? getServer().getPlayerExact(a[2]) : s instanceof Player p ? p : null;
                String name = Buildings.ALL.get(id).name();
                if (to == null) say(s, a.length > 2 ? a[2] + " needs to be online." : "From the console: /tycoon deed <building> <player>", NamedTextColor.RED);
                else if (!to.getInventory().addItem(Shop.deed(id)).isEmpty()) say(s, (to == s ? "Your" : to.getName() + "'s") + " inventory is full.", NamedTextColor.RED);
                else {
                    say(to, "You got the deed to the " + name + ". Hold it and right-click to build it.", NamedTextColor.GREEN);
                    if (to != s) say(s, "Gave " + to.getName() + " the deed to the " + name + ".", NamedTextColor.GREEN);
                }
            }
            case "reset", "redraw", "delete" -> {
                Velodrome v = a.length < 2 ? null : velodromes.get(a[1].toLowerCase(Locale.ROOT));
                if (v != null) { changeVelodrome(s, v, sub); return; }
                Base b = a.length < 2 ? null : bases.get(a[1].toLowerCase(Locale.ROOT));
                if (b == null) { say(s, "Use /tycoon " + sub + " <base>. See /tycoon list.", NamedTextColor.RED); return; }
                if (sub.equals("delete")) {
                    bases.remove(b.id); removeSigns(b); saveData();
                    say(s, "Deleted " + b.id + ". Its blocks are still there.", NamedTextColor.GREEN);
                    return;
                }
                int oldLevel = b.level;
                if (sub.equals("reset")) b.clear();
                removeSigns(b);
                boolean ok = redraw(b, oldLevel);
                saveData();
                say(s, ok ? "Done: " + sub + " " + b.id : "World " + b.world + " isn't loaded, so its blocks weren't redrawn.", ok ? NamedTextColor.GREEN : NamedTextColor.RED);
            }
            default -> {
                say(s, "/shop - buy food, weapons, blocks, houses and vehicles. It's in the pause menu too", NamedTextColor.YELLOW);
                say(s, "/shop mine - move or delete your buildings", NamedTextColor.YELLOW);
                say(s, "/tycoon home - go to your base", NamedTextColor.YELLOW);
                say(s, "/tycoon level <number> - go to one of your levels", NamedTextColor.YELLOW);
                say(s, "/tycoon ride - ride a bike at the velodrome", NamedTextColor.YELLOW);
                say(s, "/tycoon ocean - go back to your ocean mine", NamedTextColor.YELLOW);
                say(s, "/board - play Block Barons, a board game out at sea", NamedTextColor.YELLOW);
                if (admin) say(s, "Admin: create <name>, create <name> velodrome, list, reset <base>, redraw <base>, delete <base>, give <player> <amount>, deed <building> [player], adopt [player], reload", NamedTextColor.YELLOW);
            }
        }
    }

    void goHome(Player p) {
        Base b = baseOf(p.getUniqueId());
        World w = b == null ? null : getServer().getWorld(b.world);
        boolean lost = w == null && OceanMine.in(p.getWorld()); // without a base there still has to be a way off the board
        if (w == null && !lost) { say(p, "You don't have a base yet.", NamedTextColor.RED); return; }
        p.leaveVehicle();
        p.eject();
        p.setFallDistance(0);
        p.teleportAsync(lost ? getServer().getWorlds().getFirst().getSpawnLocation().add(0.5, 0, 0.5) : at(b, w, settings.claim()).add(0.5, 1, 0.5));
    }

    private void create(CommandSender s, String[] a) {
        if (a.length > 2 && a[2].equalsIgnoreCase("velodrome")) { createVelodrome(s, a); return; }
        boolean force = a[a.length - 1].equalsIgnoreCase("force");
        Location at = place(s, a, 2, a.length - (force ? 1 : 0), "/tycoon create <name>");
        if (at == null) return;
        World w = at.getWorld();
        if (OceanMine.in(w)) { say(s, "Bases can't go in the ocean world.", NamedTextColor.RED); return; }
        int x = at.getBlockX(), y = at.getBlockY(), z = at.getBlockZ();
        if (y < w.getMinHeight() || y + Settings.HEIGHT >= w.getMaxHeight()) { say(s, "Too high or too low here.", NamedTextColor.RED); return; }
        Base b = new Base(a[1].toLowerCase(Locale.ROOT), w.getName(), x, y, z);
        if (taken(s, b.id)) return;
        for (Velodrome o : velodromes.values()) if (o.overlaps(b)) { say(s, "Too close to velodrome " + o.id + ".", NamedTextColor.RED); return; }
        for (Base o : bases.values()) if (b.overlaps(o)) { say(s, "Too close to " + o.id + ". Bases are 21x21; centers must be at least 21 apart.", NamedTextColor.RED); return; }
        if (!force) {
            int h = Settings.HALF, count = 0;
            for (int i = -h; i <= h; i++) for (int j = 1; j <= Settings.HEIGHT; j++) for (int k = -h; k <= h; k++)
                if (!w.getBlockAt(x + i, y + j, z + k).getType().isAir()) count++;
            if (count > 0) { say(s, count + " blocks are in the way and would be erased. Move, or add 'force' to the end to erase them.", NamedTextColor.RED); return; }
        }
        bases.put(b.id, b);
        redraw(b);
        saveData();
        say(s, "Created base " + b.id + ". Step on the light blue pad to claim it.", NamedTextColor.GREEN);
    }

    private boolean taken(CommandSender s, String id) {
        if (!bases.containsKey(id) && !velodromes.containsKey(id)) return false;
        say(s, "There is already something called " + id + ".", NamedTextColor.RED);
        return true;
    }
    /** The floor block to build around: under the player, or from "world x y z" starting at that argument. Null if it was wrong. */
    private Location place(CommandSender s, String[] a, int from, int end, String usage) {
        if (end < 2 || !a[1].matches("[A-Za-z0-9_-]{1,20}")) { say(s, "Use " + usage + " (letters, numbers, - and _)", NamedTextColor.RED); return null; }
        if (end == from && s instanceof Player p) return p.getLocation().toBlockLocation().subtract(0, 1, 0);
        if (end != from + 4) { say(s, "From the console: " + usage + " <world> <x> <floor y> <z>", NamedTextColor.RED); return null; }
        World w = getServer().getWorld(a[from]);
        if (w == null) { say(s, "No such world.", NamedTextColor.RED); return null; }
        try { return new Location(w, Integer.parseInt(a[from + 1]), Integer.parseInt(a[from + 2]), Integer.parseInt(a[from + 3])); }
        catch (NumberFormatException e) { say(s, "Coordinates must be whole numbers.", NamedTextColor.RED); return null; }
    }

    private List<String> complete(CommandSender s, String[] a) {
        if (a.length == 0) a = new String[] {""};
        boolean admin = s.hasPermission("tycoon.admin");
        Collection<String> options = List.of();
        if (a.length == 1) options = admin ? List.of("home", "help", "level", "ride", "ocean", "create", "list", "reset", "redraw", "delete", "give", "deed", "adopt", "reload") : List.of("home", "help", "level", "ride", "ocean");
        else if (a.length == 2 && admin && Set.of("reset", "redraw", "delete").contains(a[0])) { Set<String> names = new TreeSet<>(bases.keySet()); velodromes.values().forEach(v -> { if (!v.bought) names.add(v.id); }); options = names; }
        else if (a.length == 2 && a[0].equals("ride")) options = velodromes.keySet();
        else if (a.length == 3 && admin && a[0].equals("create")) options = List.of("velodrome", "force");
        else if (a.length == 2 && admin && a[0].equals("deed")) options = Buildings.ALL.keySet();
        else if (a.length == 3 && admin && a[0].equals("deed")) options = getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        else if (a.length == 2 && admin && Set.of("give", "adopt").contains(a[0])) options = getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        String typed = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }

    // ---- helpers ----

    private boolean protectedAt(Location at) {
        String w = at.getWorld().getName();
        int x = at.getBlockX(), y = at.getBlockY(), z = at.getBlockZ();
        return baseAt(w, x, y, z) != null || velodromes.values().stream().anyMatch(v -> !v.bought && v.contains(w, x, y, z));
    }
    private Base baseAt(String w, int x, int y, int z) {
        Base found = null;
        for (Base b : bases.values()) if (b.contains(w, x, y, z) && (found == null || b.y > found.y)) found = b;
        return found;
    }
    /** Whether a box would touch any base, its own levels included, or an admin's velodrome. Bought ones are Builder's to check. */
    boolean touchesBase(String w, int x1, int z1, int x2, int z2, int top) {
        int h = Settings.HALF;
        for (Base b : bases.values()) if (b.world.equals(w) && top >= b.y && x1 <= b.x + h && x2 >= b.x - h && z1 <= b.z + h && z2 >= b.z - h) return true;
        for (Velodrome v : velodromes.values()) if (!v.bought && v.world.equals(w) && top >= v.y && x1 <= v.x + v.hx() && x2 >= v.x - v.hx() && z1 <= v.z + v.hz() && z2 >= v.z - v.hz()) return true;
        return false;
    }
    /** Outside every base, inside your own, or an admin. */
    boolean mayUse(Player p, Location l) {
        Base b = baseAt(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
        return b == null || p.getUniqueId().equals(b.owner) || p.hasPermission("tycoon.admin");
    }
    Base baseOf(UUID id) {
        for (Base b : bases.values()) if (id.equals(b.owner)) return b;
        return null;
    }
    static String money(long n) {
        if (n < 1_000_000) return String.format(Locale.US, "%,d", n);
        String[] names = {"M", "B", "T", "Qa", "Qi"};
        double v = n / 1e6;
        int i = 0;
        while (v >= 1000 && i < names.length - 1) { v /= 1000; i++; }
        return String.format(Locale.US, "%.2f", Math.floor(v * 100) / 100) + names[i];
    }
    static void say(CommandSender s, String text, NamedTextColor color) { s.sendMessage(Component.text(text, color)); }
}
