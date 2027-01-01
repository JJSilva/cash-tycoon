package cashtycoon;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;

/**
 * Blocks of ore out at sea, 20 on each side, that pay cash as you mine them. The sea is a world of its own, so there is
 * always one and nothing on the main map is touched. Each buyer has their own block, far from everyone else's.
 */
final class OceanMine implements Listener {
    static final int SIDE = 20, BLOCKS = SIDE * SIDE * SIDE, DOCK = 62; // the dock is level with the water
    private static final int EDGE = 4, APART = 512;
    private static final String WORLD = "cashtycoon_ocean";

    private final CashTycoon plugin;
    /** Each buyer's place in the row of blocks. */
    private final Map<UUID, Integer> places = new LinkedHashMap<>();
    private final Set<UUID> busy = new HashSet<>();

    OceanMine(CashTycoon plugin) { this.plugin = plugin; }

    // ---- saving ----

    void load(ConfigurationSection c) { if (c != null) for (String id : c.getKeys(false)) places.put(UUID.fromString(id), c.getInt(id)); }
    void save(ConfigurationSection c) { places.forEach((id, n) -> c.set(id.toString(), n)); }
    /** Someone may have logged out here, so the sea has to be back before they join. */
    void start() { if (!places.isEmpty()) world(); }

    // ---- the sea ----

    static boolean in(World w) { return w.getName().equals(WORLD); }
    private static World world() {
        World w = Bukkit.getWorld(WORLD);
        if (w != null) return w;
        w = new WorldCreator(WORLD).type(WorldType.FLAT).generateStructures(false).generatorSettings("""
                {"biome":"minecraft:ocean","features":false,"lakes":false,"structure_overrides":[],"layers":[
                {"block":"minecraft:bedrock","height":1},{"block":"minecraft:stone","height":86},
                {"block":"minecraft:sand","height":10},{"block":"minecraft:water","height":30}]}""").createWorld();
        if (w == null) throw new IllegalStateException("the ocean world could not be made");
        w.setDifficulty(Difficulty.PEACEFUL);
        w.setPVP(false);
        w.setGameRule(GameRules.ADVANCE_TIME, false);
        w.setGameRule(GameRules.ADVANCE_WEATHER, false);
        w.setTime(6000);
        return w;
    }

    private static int west(int place) { return place * APART - SIDE / 2; }
    private static final int NORTH = -SIDE / 2;
    static boolean inside(int place, int x, int y, int z) {
        return x >= west(place) && x < west(place) + SIDE && z >= NORTH && z < NORTH + SIDE && y > DOCK && y <= DOCK + SIDE;
    }
    private static Location arrival(World w, int place) { return new Location(w, west(place) + SIDE / 2.0, DOCK + 1, NORTH + SIDE + 2.5, 180, 0); }

    /** What fills a new block, mixed up. */
    static List<String> mix(Settings.Ocean o, Random r) {
        List<String> out = new ArrayList<>(BLOCKS);
        for (Settings.Ore k : o.ores()) out.addAll(Collections.nCopies(k.amount(), k.block()));
        out.addAll(Collections.nCopies(BLOCKS - out.size(), o.filler()));
        Collections.shuffle(out, r);
        return out;
    }

    private static void build(World w, int place, Settings.Ocean o) {
        int x0 = west(place), top = DOCK + SIDE;
        BlockData dock = Material.PRISMARINE_BRICKS.createBlockData(), lamp = Material.SEA_LANTERN.createBlockData();
        for (int x = -EDGE; x < SIDE + EDGE; x++) for (int z = -EDGE; z < SIDE + EDGE; z++) {
            boolean corner = (x == -EDGE || x == SIDE + EDGE - 1) && (z == -EDGE || z == SIDE + EDGE - 1);
            w.getBlockAt(x0 + x, DOCK, NORTH + z).setBlockData(corner ? lamp : dock, false);
        }
        // A way up to the top on two sides. These stay when the ore beside them is gone.
        BlockData post = Material.DARK_PRISMARINE.createBlockData();
        for (int y = DOCK + 1; y <= top; y++) {
            w.getBlockAt(x0 + 4, y, NORTH - 1).setBlockData(post, false);
            w.getBlockAt(x0 + 4, y, NORTH - 2).setBlockData(Bukkit.createBlockData("ladder[facing=north]"), false);
            w.getBlockAt(x0 + 4, y, NORTH + SIDE).setBlockData(post, false);
            w.getBlockAt(x0 + 4, y, NORTH + SIDE + 1).setBlockData(Bukkit.createBlockData("ladder[facing=south]"), false);
        }
        Map<String, BlockData> made = new HashMap<>();
        Iterator<String> next = mix(o, new Random()).iterator();
        for (int y = DOCK + 1; y <= top; y++) for (int x = 0; x < SIDE; x++) for (int z = 0; z < SIDE; z++)
            w.getBlockAt(x0 + x, y, NORTH + z).setBlockData(made.computeIfAbsent(next.next(), b -> Material.matchMaterial(b).createBlockData()), false);
    }

    // ---- going there ----

    boolean has(Player p) { return places.containsKey(p.getUniqueId()); }
    boolean busy(Player p) { return busy.contains(p.getUniqueId()); }

    /** Puts up a fresh block for someone who has just paid, and takes them to it. They get their money back if that fails. */
    void buy(Player p, Base payer, long price) {
        UUID id = p.getUniqueId();
        busy.add(id);
        CashTycoon.say(p, "Setting sail...", NamedTextColor.AQUA);
        // Not in the middle of a menu click.
        Bukkit.getScheduler().runTask(plugin, () -> {
            p.closeInventory();
            try {
                World w = world();
                int place = places.getOrDefault(id, places.values().stream().mapToInt(n -> n + 1).max().orElse(0));
                Location to = arrival(w, place);
                int x = west(place);
                w.getChunksAtAsync(x - EDGE >> 4, NORTH - EDGE >> 4, x + SIDE + EDGE - 1 >> 4, NORTH + SIDE + EDGE - 1 >> 4, true, () -> {
                    try {
                        build(w, place, plugin.ocean());
                        places.put(id, place);
                        busy.remove(id);
                        plugin.saveData();
                    } catch (RuntimeException e) { refund(p, payer, price, e); return; }
                    if (p.isOnline()) travel(p, to);
                });
            } catch (RuntimeException e) { refund(p, payer, price, e); }
        });
    }
    private void refund(Player p, Base payer, long price, RuntimeException e) {
        busy.remove(p.getUniqueId());
        payer.cash = Base.add(payer.cash, price);
        plugin.saveData();
        plugin.getLogger().log(java.util.logging.Level.SEVERE, "Could not make an ocean mine", e);
        CashTycoon.say(p, "The trip didn't work out, so you got your $" + CashTycoon.money(price) + " back.", NamedTextColor.RED);
    }
    /** Back to the block they already have. */
    void visit(Player p) {
        Integer place = places.get(p.getUniqueId());
        if (place == null) { CashTycoon.say(p, "You don't have an ocean mine. Buy one in the Shop, under Mining.", NamedTextColor.RED); return; }
        if (!busy(p)) travel(p, arrival(world(), place));
    }
    private void travel(Player p, Location to) {
        p.leaveVehicle();
        p.eject();
        p.setFallDistance(0);
        p.teleportAsync(to).thenAccept(ok -> {
            if (!ok) { CashTycoon.say(p, "Something stopped the trip. Your ocean mine is there: use the Shop button or /tycoon ocean to try again.", NamedTextColor.RED); return; }
            CashTycoon.say(p, "Mine the ores for cash! Ladders on two sides go to the top.", NamedTextColor.GREEN);
            CashTycoon.say(p, "To go home or come back here for free, use the buttons in the Shop, or /tycoon home and /tycoon ocean.", NamedTextColor.YELLOW);
            p.playSound(to, Sound.AMBIENT_UNDERWATER_EXIT, 1, 1);
        });
    }

    // ---- mining ----

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) {
        if (!in(e.getBlock().getWorld())) return;
        Block k = e.getBlock();
        Integer place = places.get(e.getPlayer().getUniqueId());
        if (place == null || !inside(place, k.getX(), k.getY(), k.getZ())) { e.setCancelled(true); return; }
        e.setDropItems(false); // it pays cash instead
    }
    /** Last of all, so nobody is paid for a block that another plugin kept in place. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onMined(BlockBreakEvent e) {
        if (!in(e.getBlock().getWorld())) return;
        Player p = e.getPlayer();
        Base b = plugin.baseOf(p.getUniqueId());
        long pays = plugin.ocean().pays(e.getBlock().getType().name());
        if (b == null || pays == 0) return;
        b.cash = Base.add(b.cash, pays);
        plugin.changed();
        p.sendActionBar(Component.text("+$" + String.format(Locale.US, "%,d", pays) + "  " + Shop.pretty(e.getBlock().getType()) + "   Cash $" + CashTycoon.money(b.cash), NamedTextColor.GOLD));
        p.playSound(p, pays >= 1_000_000 ? Sound.ENTITY_PLAYER_LEVELUP : Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1);
    }

    // Nothing can be added, or ores from elsewhere could be put down here and mined for cash.
    @EventHandler(ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) { if (in(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onEmpty(PlayerBucketEmptyEvent e) { if (in(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onFill(PlayerBucketFillEvent e) { if (in(e.getBlock().getWorld())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { if (in(e.getLocation().getWorld())) e.blockList().clear(); }
    @EventHandler(ignoreCancelled = true) public void onFall(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player && e.getCause() == EntityDamageEvent.DamageCause.FALL && in(e.getEntity().getWorld())) e.setCancelled(true);
    }
}
