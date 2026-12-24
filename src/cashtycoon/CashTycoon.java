package cashtycoon;

import cashtycoon.Settings.*;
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

public final class CashTycoon extends JavaPlugin implements Listener, TabExecutor {
    private final Map<String, Base> bases = new TreeMap<>();
    private final Map<String, TextDisplay> signs = new HashMap<>();
    private final Map<UUID, String> standingOn = new HashMap<>();
    private Settings settings;
    private boolean loaded, dirty;
    private int seconds;

    @Override public void onEnable() {
        saveDefaultConfig();
        try {
            settings = readSettings();
            loadData();
            loaded = true;
        } catch (Exception e) {
            getLogger().severe("Not starting, and leaving your files untouched: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        getCommand("tycoon").setExecutor(this);
        getCommand("tycoon").setTabCompleter(this);
        getServer().getScheduler().runTaskTimer(this, this::everySecond, 20, 20);
        getLogger().info("Ready: " + settings.upgrades().size() + " upgrades, " + bases.size() + " bases");
    }

    @Override public void onDisable() {
        signs.values().forEach(Entity::remove);
        signs.clear();
        if (loaded) saveData();
    }

    // ---- settings and saving ----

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
        return s;
    }
    private static String blockName(String s) { return s.toLowerCase(Locale.ROOT); }

    private File dataFile() { return new File(getDataFolder(), "data.yml"); }

    private void loadData() throws Exception {
        if (!dataFile().exists()) return;
        YamlConfiguration d = new YamlConfiguration();
        d.load(dataFile());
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
            bases.put(id, b);
        }
    }

    private void saveData() {
        YamlConfiguration d = new YamlConfiguration();
        for (Base b : bases.values()) {
            ConfigurationSection c = d.createSection("bases." + b.id);
            c.set("world", b.world); c.set("x", b.x); c.set("y", b.y); c.set("z", b.z);
            if (b.owner != null) { c.set("owner", b.owner.toString()); c.set("owner-name", b.ownerName); }
            c.set("cash", b.cash); c.set("collector", b.collector);
            c.set("upgrades", new ArrayList<>(b.owned));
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
                p.sendActionBar(Component.text("Cash $" + money(b.cash) + "   +$" + money(b.income(settings))
                        + "/s   Collector $" + money(b.collector), NamedTextColor.GREEN));
            }
            World w = getServer().getWorld(b.world);
            if (w == null || !w.isChunkLoaded(b.x >> 4, b.z >> 4)) continue;
            updateSigns(b, w);
            if (p != null && seconds % 2 == 0) dropItems(b, w);
        }
        if (dirty && seconds % 60 == 0) saveData();
    }

    private void dropItems(Base b, World w) {
        for (String id : b.owned) {
            Upgrade u = settings.upgrades().get(id);
            if (u == null || u.dropItem() == null) continue;
            Location at = at(b, w, u.dropFrom()).add(0.5, 0.2, 0.5);
            if (!at.isChunkLoaded()) continue;
            Item item = w.dropItem(at, new ItemStack(Material.matchMaterial(u.dropItem())), i -> {
                i.setPersistent(false);
                i.setCanPlayerPickup(false);
                i.setCanMobPickup(false);
                i.setVelocity(new org.bukkit.util.Vector());
            });
            getServer().getScheduler().runTaskLater(this, item::remove, 15);
        }
    }

    private void updateSigns(Base b, World w) {
        sign(b, w, "claim", settings.claim(), b.owner == null ? "Step here to\nclaim this base" : b.ownerName + "'s base", NamedTextColor.AQUA);
        sign(b, w, "collector", settings.collector(), b.owner == null ? null : "Collect $" + money(b.collector), NamedTextColor.GREEN);
        for (Upgrade u : settings.upgrades().values())
            sign(b, w, "u:" + u.id(), u.button(), !b.available(u) ? null
                    : u.name() + "\n" + (u.price() == 0 ? "FREE" : "$" + money(u.price())) + "  (+$" + money(u.income()) + "/s)", NamedTextColor.GOLD);
    }

    private void sign(Base b, World w, String key, Pos pos, String text, NamedTextColor color) {
        String k = b.id + "/" + key;
        TextDisplay d = signs.get(k);
        Location at = at(b, w, pos).add(0.5, 2.6, 0.5);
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

    private static Location at(Base b, World w, Pos p) { return new Location(w, b.x + p.x(), b.y + p.y(), b.z + p.z()); }

    private void fill(Base b, World w, Box box) {
        BlockData data = Bukkit.createBlockData(blockName(box.block()));
        for (int x = box.a().x(); x <= box.b().x(); x++)
            for (int y = box.a().y(); y <= box.b().y(); y++)
                for (int z = box.a().z(); z <= box.b().z(); z++)
                    w.getBlockAt(b.x + x, b.y + y, b.z + z).setBlockData(data, false);
    }
    private void pad(Base b, World w, Pos p, String block) {
        fill(b, w, new Box(new Pos(p.x() - 1, 0, p.z() - 1), new Pos(p.x() + 1, 0, p.z() + 1), block));
    }
    private void drawPads(Base b, World w) {
        for (Upgrade u : settings.upgrades().values())
            pad(b, w, u.button(), b.available(u) ? "LIME_CONCRETE" : settings.floor());
        pad(b, w, settings.claim(), b.owner == null ? "LIGHT_BLUE_CONCRETE" : "BLUE_CONCRETE");
        pad(b, w, settings.collector(), "EMERALD_BLOCK");
    }
    private boolean redraw(Base b) {
        World w = getServer().getWorld(b.world);
        if (w == null) return false;
        int h = Settings.HALF;
        fill(b, w, new Box(new Pos(-h, 1, -h), new Pos(h, Settings.HEIGHT, h), "AIR"));
        fill(b, w, new Box(new Pos(-h, 0, -h), new Pos(h, 0, h), settings.floor()));
        for (String id : b.owned) {
            Upgrade u = settings.upgrades().get(id);
            if (u != null) u.build().forEach(box -> fill(b, w, box));
        }
        drawPads(b, w);
        return true;
    }

    // ---- stepping on pads ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!e.hasChangedBlock() || e.getPlayer().getGameMode() == GameMode.SPECTATOR) return;
        Player p = e.getPlayer();
        Location to = e.getTo();
        Base b = baseAt(to.getWorld().getName(), to.getBlockX(), to.getBlockY(), to.getBlockZ());
        String pad = b == null || to.getBlockY() != b.y + 1 ? null : padAt(b, to.getBlockX() - b.x, to.getBlockZ() - b.z);
        String key = pad == null ? null : b.id + "/" + pad;
        String before = key == null ? standingOn.remove(p.getUniqueId()) : standingOn.put(p.getUniqueId(), key);
        if (key != null && !key.equals(before)) step(p, b, pad);
    }
    private String padAt(Base b, int x, int z) {
        if (settings.claim().padCovers(x, z)) return "claim";
        if (settings.collector().padCovers(x, z)) return "collector";
        for (Upgrade u : settings.upgrades().values()) if (u.button().padCovers(x, z)) return "u:" + u.id();
        return null;
    }
    private void step(Player p, Base b, String pad) {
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
        } else {
            Upgrade u = settings.upgrades().get(pad.substring(2));
            switch (b.buy(u)) {
                case OWNED, LOCKED -> { return; }
                case TOO_POOR -> { say(p, u.name() + " costs $" + money(u.price()) + ". You need $" + money(u.price() - b.cash) + " more.", NamedTextColor.RED); return; }
                case OK -> {
                    u.build().forEach(box -> fill(b, w, box));
                    drawPads(b, w);
                    say(p, "Bought " + u.name() + "! +$" + money(u.income()) + "/s", NamedTextColor.GOLD);
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1);
                }
            }
        }
        updateSigns(b, w);
        saveData();
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { standingOn.remove(e.getPlayer().getUniqueId()); }

    // ---- protecting bases ----

    private boolean blocked(Player p, Block k) {
        return baseAt(k.getWorld().getName(), k.getX(), k.getY(), k.getZ()) != null && (p == null || !p.hasPermission("tycoon.admin"));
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

    @EventHandler(ignoreCancelled = true) public void onHit(EntityDamageByEntityEvent e) {
        if (settings.pvp() || !(e.getEntity() instanceof Player victim)) return;
        Entity from = e.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Player s ? s : e.getDamager();
        Location at = victim.getLocation();
        if (from instanceof Player && baseAt(at.getWorld().getName(), at.getBlockX(), at.getBlockY(), at.getBlockZ()) != null) e.setCancelled(true);
    }

    // ---- commands ----

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        boolean admin = s.hasPermission("tycoon.admin");
        if (Set.of("create", "reset", "redraw", "delete", "list", "give", "reload").contains(sub) && !admin) {
            say(s, "That command is for admins.", NamedTextColor.RED);
            return true;
        }
        switch (sub) {
            case "home" -> {
                Base b = s instanceof Player p ? baseOf(p.getUniqueId()) : null;
                World w = b == null ? null : getServer().getWorld(b.world);
                if (w == null) { say(s, "You don't have a base yet.", NamedTextColor.RED); return true; }
                ((Player) s).teleportAsync(at(b, w, settings.claim()).add(0.5, 1, 0.5));
            }
            case "create" -> create(s, a);
            case "reload" -> {
                try {
                    settings = readSettings();
                    signs.values().forEach(Entity::remove);
                    signs.clear();
                    say(s, "Reloaded. If you moved pads or changed blocks, run /tycoon redraw <base>.", NamedTextColor.GREEN);
                } catch (Exception e) { say(s, "Kept the old settings. Problem: " + e.getMessage(), NamedTextColor.RED); }
            }
            case "list" -> {
                if (bases.isEmpty()) say(s, "No bases yet. Stand somewhere open and run /tycoon create <name>.", NamedTextColor.YELLOW);
                for (Base b : bases.values()) say(s, b.id + ": " + (b.owner == null ? "free" : b.ownerName + ", $" + money(b.cash))
                        + " at " + b.x + " " + b.y + " " + b.z + " in " + b.world, NamedTextColor.YELLOW);
            }
            case "give" -> {
                long n = -1;
                try { n = Long.parseLong(a[2]); } catch (RuntimeException ignored) { }
                if (n < 0) { say(s, "Use /tycoon give <player> <amount>", NamedTextColor.RED); return true; }
                for (Base b : bases.values()) if (a[1].equalsIgnoreCase(b.ownerName)) {
                    b.cash = Base.add(b.cash, n); saveData();
                    say(s, "Gave " + b.ownerName + " $" + money(n), NamedTextColor.GREEN);
                    return true;
                }
                say(s, a[1] + " doesn't own a base.", NamedTextColor.RED);
            }
            case "reset", "redraw", "delete" -> {
                Base b = a.length < 2 ? null : bases.get(a[1].toLowerCase(Locale.ROOT));
                if (b == null) { say(s, "Use /tycoon " + sub + " <base>. See /tycoon list.", NamedTextColor.RED); return true; }
                if (sub.equals("delete")) {
                    bases.remove(b.id); removeSigns(b); saveData();
                    say(s, "Deleted " + b.id + ". Its blocks are still there.", NamedTextColor.GREEN);
                    return true;
                }
                if (sub.equals("reset")) b.clear();
                removeSigns(b);
                boolean ok = redraw(b);
                saveData();
                say(s, ok ? "Done: " + sub + " " + b.id : "World " + b.world + " isn't loaded, so its blocks weren't redrawn.", ok ? NamedTextColor.GREEN : NamedTextColor.RED);
            }
            default -> {
                say(s, "/tycoon home - go to your base", NamedTextColor.YELLOW);
                if (admin) say(s, "Admin: create <name>, list, reset <base>, redraw <base>, delete <base>, give <player> <amount>, reload", NamedTextColor.YELLOW);
            }
        }
        return true;
    }

    private void create(CommandSender s, String[] a) {
        World w; int x, y, z;
        boolean force = a[a.length - 1].equalsIgnoreCase("force");
        int n = a.length - (force ? 1 : 0);
        if (n < 2 || !a[1].matches("[A-Za-z0-9_-]{1,20}")) { say(s, "Use /tycoon create <name> (letters, numbers, - and _)", NamedTextColor.RED); return; }
        if (n == 6) {
            w = getServer().getWorld(a[2]);
            try { x = Integer.parseInt(a[3]); y = Integer.parseInt(a[4]); z = Integer.parseInt(a[5]); }
            catch (NumberFormatException e) { say(s, "Coordinates must be whole numbers.", NamedTextColor.RED); return; }
        } else if (n == 2 && s instanceof Player p) {
            w = p.getWorld(); x = p.getLocation().getBlockX(); y = p.getLocation().getBlockY() - 1; z = p.getLocation().getBlockZ();
        } else { say(s, "From the console: /tycoon create <name> <world> <x> <floor y> <z>", NamedTextColor.RED); return; }
        if (w == null) { say(s, "No such world.", NamedTextColor.RED); return; }
        if (y < w.getMinHeight() || y + Settings.HEIGHT >= w.getMaxHeight()) { say(s, "Too high or too low here.", NamedTextColor.RED); return; }
        Base b = new Base(a[1].toLowerCase(Locale.ROOT), w.getName(), x, y, z);
        if (bases.containsKey(b.id)) { say(s, "There is already a base called " + b.id + ".", NamedTextColor.RED); return; }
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

    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        boolean admin = s.hasPermission("tycoon.admin");
        Collection<String> options = List.of();
        if (a.length == 1) options = admin ? List.of("home", "help", "create", "list", "reset", "redraw", "delete", "give", "reload") : List.of("home", "help");
        else if (a.length == 2 && admin && Set.of("reset", "redraw", "delete").contains(a[0])) options = bases.keySet();
        else if (a.length == 2 && a[0].equals("give")) return null;
        String typed = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(typed)).toList();
    }

    // ---- helpers ----

    private Base baseAt(String w, int x, int y, int z) {
        for (Base b : bases.values()) if (b.contains(w, x, y, z)) return b;
        return null;
    }
    private Base baseOf(UUID id) {
        for (Base b : bases.values()) if (id.equals(b.owner)) return b;
        return null;
    }
    private static String money(long n) { return String.format(Locale.US, "%,d", n); }
    private static void say(CommandSender s, String text, NamedTextColor color) { s.sendMessage(Component.text(text, color)); }
}
