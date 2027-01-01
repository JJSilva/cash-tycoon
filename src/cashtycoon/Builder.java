package cashtycoon;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;

/** Builds, moves and deletes buildings: shows the outline, checks the space, then works a bit every tick. */
final class Builder implements Listener {
    static final NamespacedKey DEED = new NamespacedKey("cashtycoon", "building"), MOVE = new NamespacedKey("cashtycoon", "move");
    private static final int PER_TICK = 2500;
    private static final long TICK_TIME = 25_000_000; // nanoseconds of a 50 ms tick that building may take

    /** A building at a spot in the world. `turn` is how many quarter turns clockwise it is rotated. */
    record Site(String id, Canvas plan, World world, int x, int y, int z, int turn) {
        int wide() { return turn % 2 == 0 ? plan.width : plan.depth; }
        int deep() { return turn % 2 == 0 ? plan.depth : plan.width; }
        Block at(int px, int py, int pz) { Canvas.Cell c = spot(px, py, pz); return world.getBlockAt(c.x(), c.y(), c.z()); }
        /** Where a part of the plan goes in the world. */
        Canvas.Cell spot(int px, int py, int pz) {
            int w = plan.width - 1, d = plan.depth - 1;
            return switch (turn) {
                case 1 -> new Canvas.Cell(x + d - pz, y + py, z + px);
                case 2 -> new Canvas.Cell(x + w - px, y + py, z + d - pz);
                case 3 -> new Canvas.Cell(x + pz, y + py, z + w - px);
                default -> new Canvas.Cell(x + px, y + py, z + pz);
            };
        }
        /** The other way round: which part of the plan a block of the world is. */
        Canvas.Cell cell(Block b) { return cell(b.getX(), b.getY(), b.getZ()); }
        Canvas.Cell cell(int bx, int by, int bz) {
            int w = plan.width - 1, d = plan.depth - 1, wx = bx - x, wy = by - y, wz = bz - z;
            return switch (turn) {
                case 1 -> new Canvas.Cell(wz, wy, d - wx);
                case 2 -> new Canvas.Cell(w - wx, wy, d - wz);
                case 3 -> new Canvas.Cell(w - wz, wy, wx);
                default -> new Canvas.Cell(wx, wy, wz);
            };
        }
        /** So big that it reaches past what players usually have loaded, and that looking at all of it at once would freeze the server. */
        boolean huge() { return plan.cells.size() > 200_000; }
        Stream<Canvas.Cell> topDown() { return topDown(plan.height(), plan.bottom()); }
        /** Every spot between two levels, from the top down. Nothing is looked up until it is asked for. */
        Stream<Canvas.Cell> topDown(int top, int bottom) {
            long layer = (long) plan.width * plan.depth, all = layer * (top - bottom + 1);
            return LongStream.range(0, all).mapToObj(i -> {
                long left = all - 1 - i;
                int flat = (int) (left % layer);
                return new Canvas.Cell(flat % plan.width, bottom + (int) (left / layer), flat / plan.width);
            });
        }
        /** The chests, signs and so on inside, as they are now. */
        List<TileState> tiles() {
            List<TileState> out = new ArrayList<>();
            for (int cx = x >> 4; cx <= x + wide() - 1 >> 4; cx++) for (int cz = z >> 4; cz <= z + deep() - 1 >> 4; cz++)
                for (BlockState t : world.getChunkAt(cx, cz).getTileEntities(this::contains, true)) if (t instanceof TileState k) out.add(k);
            return out;
        }
        /** Every chunk it touches. */
        List<Spot> chunks() {
            List<Spot> out = new ArrayList<>();
            for (int cx = x >> 4; cx <= x + wide() - 1 >> 4; cx++) for (int cz = z >> 4; cz <= z + deep() - 1 >> 4; cz++) out.add(new Spot(world, cx, cz));
            return out;
        }
        boolean contains(Block b) {
            return b.getWorld() == world && b.getX() >= x && b.getX() < x + wide() && b.getZ() >= z && b.getZ() < z + deep()
                    && b.getY() >= y + plan.bottom() && b.getY() <= y + plan.height();
        }
        boolean overlaps(Site o) {
            return o.world == world && x < o.x + o.wide() && o.x < x + wide() && z < o.z + o.deep() && o.z < z + deep()
                    && y + plan.bottom() <= o.y + o.plan.height() && o.y + o.plan.bottom() <= y + plan.height();
        }
        boolean covers(Location l) {
            return l.getWorld() == world && l.getX() >= x && l.getX() < x + wide() && l.getZ() >= z && l.getZ() < z + deep()
                    && l.getY() >= y + 1 && l.getY() <= y + plan.height() + 1;
        }
    }
    private record Spot(World world, int x, int z) {}
    private record Preview(Site site, String problem) {}
    /** What someone is holding: a new building, or one of theirs to move. */
    private record Held(String id, Placed moving) {}
    /** A block on its way to a new spot. Signs, chests and so on also bring what's written or stored in them. */
    private record Carried(Canvas.Cell cell, BlockData data, BlockState state) {}
    /** Work spread over several ticks. Each step changes one block, and `then` is worked out once the first steps are done. */
    private static final class Job {
        final Placed placed; final List<Site> sites; final Player player; final String done;
        Iterator<Runnable> steps; Supplier<Iterator<Runnable>> then;
        int finished; // steps so far
        Job(Placed placed, List<Site> sites, Player player, String done, Iterator<Runnable> steps, Supplier<Iterator<Runnable>> then) {
            this.placed = placed; this.sites = sites; this.player = player; this.done = done; this.steps = steps; this.then = then;
        }
    }

    private final CashTycoon plugin;
    private final Map<UUID, Preview> previews = new HashMap<>();
    private final List<Job> jobs = new ArrayList<>();
    private final Map<Integer, Placed> placed = new TreeMap<>();
    /** Entries whose design is missing. They are kept as they are, so putting the file back brings them back. */
    private final Map<String, ConfigurationSection> missing = new TreeMap<>();
    private int nextKey = 1;
    /** Land kept loaded for now, and the tick when it can go again. */
    private final Map<Spot, Integer> kept = new HashMap<>();

    Builder(CashTycoon plugin) { this.plugin = plugin; }

    static boolean holdsDeed(Player p) {
        ItemStack i = p.getInventory().getItemInMainHand();
        return Shop.tokenOf(i, DEED) != null || Shop.tokenOf(i, MOVE) != null;
    }
    private Held held(ItemStack i) {
        String id = Shop.tokenOf(i, DEED), key = Shop.tokenOf(i, MOVE);
        if (id != null) return Buildings.ALL.containsKey(id) ? new Held(id, null) : null;
        Placed b = key == null ? null : placed.get(Integer.parseInt(key));
        return b == null ? null : new Held(b.site.id, b);
    }

    // ---- buildings.yml ----

    private File file() { return new File(plugin.getDataFolder(), "buildings.yml"); }

    void load() throws Exception {
        if (!file().exists()) return;
        YamlConfiguration d = new YamlConfiguration();
        d.load(file());
        nextKey = d.getInt("next", 1);
        ConfigurationSection all = d.getConfigurationSection("buildings");
        if (all == null) return;
        for (String k : all.getKeys(false)) {
            ConfigurationSection c = all.getConfigurationSection(k);
            String id = c.getString("type");
            World w = Bukkit.getWorld(c.getString("world"));
            if (w == null) throw new IllegalArgumentException("buildings.yml " + k + ": world " + c.getString("world") + " is missing");
            if (!Buildings.ALL.containsKey(id)) {
                missing.put(k, c);
                plugin.getLogger().warning("A placed building can't be moved or deleted, because custom/" + id + ".yml is missing or has a mistake.");
                continue;
            }
            Placed b = new Placed(Integer.parseInt(k), UUID.fromString(c.getString("owner")),
                    new Site(id, Buildings.draw(id), w, c.getInt("x"), c.getInt("y"), c.getInt("z"), c.getInt("turn")), Placed.unpack(c.getStringList("ground")));
            placed.put(b.key, b);
            open(b);
        }
    }
    private void save() {
        YamlConfiguration d = new YamlConfiguration();
        d.set("next", nextKey);
        missing.forEach((k, c) -> d.createSection("buildings." + k, c.getValues(true)));
        for (Placed b : placed.values()) {
            ConfigurationSection c = d.createSection("buildings." + b.key);
            c.set("type", b.site.id); c.set("owner", b.owner.toString()); c.set("world", b.site.world.getName());
            c.set("x", b.site.x); c.set("y", b.site.y); c.set("z", b.site.z); c.set("turn", b.site.turn);
            c.set("ground", Placed.pack(b.ground));
        }
        try {
            Path tmp = new File(plugin.getDataFolder(), "buildings.yml.tmp").toPath();
            Files.writeString(tmp, d.saveToString());
            Files.move(tmp, file().toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { plugin.getLogger().severe("Could not save buildings: " + e); }
    }

    List<Placed> ownedBy(UUID id) { return placed.values().stream().filter(b -> b.owner.equals(id)).toList(); }
    Placed get(int key) { return placed.get(key); }

    /** The front of the building goes two blocks ahead of the player, facing them. */
    static Site siteFor(Player p, String id) {
        Canvas c = Buildings.draw(id);
        Location l = p.getLocation();
        int turn = Math.floorMod(Math.round(l.getYaw() / 90f) + 2, 4), px = l.getBlockX(), pz = l.getBlockZ(), y = l.getBlockY() - 1;
        int half = c.width / 2;
        // Looking north leaves the plan as drawn, with its front (south side) nearest the player.
        return switch (turn) {
            case 1 -> new Site(id, c, l.getWorld(), px + 2, y, pz - half, 1);
            case 2 -> new Site(id, c, l.getWorld(), px - half, y, pz + 2, 2);
            case 3 -> new Site(id, c, l.getWorld(), px - 1 - c.depth, y, pz - half, 3);
            default -> new Site(id, c, l.getWorld(), px - half, y, pz - 1 - c.depth, 0);
        };
    }

    private static final String LOADING = "Loading the land here. Give it a few seconds.";
    /** Why it can't go here, or null if it can. */
    String problem(Site s, Placed moving) {
        if (OceanMine.in(s.world)) return "You can't build out here.";
        if (s.y + s.plan.bottom() <= s.world.getMinHeight()) return "The ground isn't deep enough here.";
        if (s.y + s.plan.height() >= s.world.getMaxHeight()) return "It would be too tall here.";
        if (plugin.touchesBase(s.world.getName(), s.x, s.z, s.x + s.wide() - 1, s.z + s.deep() - 1, s.y + s.plan.height())) return "It would touch a tycoon base or velodrome.";
        if (s.huge() && !loaded(s)) return LOADING;
        for (Job j : jobs) if (j.sites.stream().anyMatch(s::overlaps)) return "Something is still being built here.";
        for (Placed o : placed.values()) if (o != moving && s.overlaps(o.site)) return "It would touch another building.";
        Site from = moving == null ? null : moving.site; // its own blocks are leaving, so they aren't in the way
        int top = s.plan.height();
        for (int x = s.x; x < s.x + s.wide(); x++) for (int z = s.z; z < s.z + s.deep(); z++) {
            int highest = s.world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
            boolean leaving = from != null && from.world == s.world && x >= from.x && x < from.x + from.wide() && z >= from.z && z < from.z + from.deep();
            for (int y = 1; y <= top && s.y + y <= highest; y++) {
                if (leaving && s.y + y > from.y && s.y + y <= from.y + from.plan.height()) continue;
                if (!clearable(s.world.getBlockAt(x, s.y + y, z))) return "Something is in the way. Find a bigger flat space.";
            }
        }
        for (Canvas.Cell c : dug(s)) {
            Block b = s.at(c.x(), c.y(), c.z());
            if (from != null && from.contains(b)) continue;
            if (b.getType().getHardness() < 0 || TILES.computeIfAbsent(b.getType(), t -> t.createBlockData().createBlockState() instanceof TileState)) return "The ground here can't be dug up.";
        }
        return null;
    }
    private static final Map<Material, Boolean> TILES = new EnumMap<>(Material.class);
    private static boolean clearable(Block b) { return b.isEmpty() || (!b.isLiquid() && b.isReplaceable()) || Tag.FLOWERS.isTagged(b.getType()); }

    /** Lets protection plugins such as WorldGuard say no, by asking about spots across the building. */
    @SuppressWarnings("removal")
    private boolean allowed(Player p, Site s) {
        for (int x = 0; ; x = Math.min(x + 6, s.wide() - 1)) {
            for (int z = 0; ; z = Math.min(z + 6, s.deep() - 1)) {
                for (int y : new int[] {0, 1, s.plan.height()}) {
                    Block b = s.world.getBlockAt(s.x + x, s.y + y, s.z + z);
                    BlockPlaceEvent e = new BlockPlaceEvent(b, b.getState(), b.getRelative(BlockFace.DOWN), p.getInventory().getItemInMainHand(), p, true, EquipmentSlot.HAND);
                    if (!e.callEvent() || !e.canBuild()) return false;
                }
                if (z == s.deep() - 1) break;
            }
            if (x == s.wide() - 1) return true;
        }
    }

    @EventHandler public void onUse(PlayerInteractEvent e) {
        if (Shop.tokenOf(e.getItem(), DEED) == null && Shop.tokenOf(e.getItem(), MOVE) == null || !e.getAction().isRightClick()) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Held h = held(e.getItem());
        if (h == null) { e.getItem().subtract(); no(p, "That building is gone."); return; }
        Site s = siteFor(p, h.id);
        String problem = h.moving != null ? cantTouch(p, h.moving) : null;
        if (problem == null) problem = problem(s, h.moving);
        if (problem == null) problem = someoneIn(s);
        if (problem == null && !allowed(p, s)) problem = "You can't build here.";
        if (problem != null) { no(p, problem); return; }
        e.getItem().subtract();
        previews.remove(p.getUniqueId());
        if (h.moving != null) move(p, h.moving, s); else build(p, s);
    }
    private static void no(Player p, String why) { CashTycoon.say(p, why, NamedTextColor.RED); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 0.7f, 1); }

    private static String someoneIn(Site s) {
        for (Player o : s.world.getPlayers()) if (o.getGameMode() != GameMode.SPECTATOR && s.covers(o.getLocation())) return o.getName() + " is standing in the way.";
        return null;
    }
    /** Why this player can't move or delete a building right now, or null if they can. */
    private String cantTouch(Player p, Placed b) {
        if (!b.owner.equals(p.getUniqueId())) return "That isn't your building.";
        if (jobs.stream().anyMatch(j -> j.placed == b)) return "It's still being worked on. Try again in a moment.";
        if (b.site.huge() && !loaded(b.site)) return "Loading the " + b.name() + ". Try again in a few seconds.";
        String who = someoneIn(b.site);
        if (who != null) return "Everyone needs to step outside the " + b.name() + " first.";
        return allowed(p, b.site) ? null : "You can't build where the " + b.name() + " is.";
    }

    // ---- velodromes, which also have bikes to put out ----

    private static final String VELODROME = "velodrome";
    private static String trackId(Placed b) { return VELODROME + "#" + b.key; } // names from /tycoon create can't have a #
    private void open(Placed b) {
        Site s = b.site;
        if (s.id.equals(VELODROME)) plugin.openTrack(new Velodrome(trackId(b), s.world.getName(), s.x + s.wide() / 2, s.y, s.z + s.deep() / 2, s.turn, true));
    }
    /** Grass and flowers don't stop you building, but they would be left growing through a floor this big. */
    private static Stream<Runnable> weed(Site s) {
        if (!s.id.equals(VELODROME) && !s.huge()) return Stream.empty();
        return s.topDown(3, 1).map(c -> s.at(c.x(), c.y(), c.z())).filter(b -> !b.isEmpty()).map(b -> () -> b.setType(Material.AIR, false));
    }

    /** The part of the building that goes into the ground. Cells come bottom first, so there's no need to go through the rest. */
    private static List<Canvas.Cell> dug(Site s) { return s.plan.cells.keySet().stream().takeWhile(c -> c.y() <= 0).toList(); }
    private static Map<Canvas.Cell, String> groundUnder(Site s) {
        Map<Canvas.Cell, String> out = new HashMap<>();
        for (Canvas.Cell c : dug(s)) {
            Block b = s.at(c.x(), c.y(), c.z());
            out.put(new Canvas.Cell(b.getX(), b.getY(), b.getZ()), b.getBlockData().getAsString());
        }
        return out;
    }
    /** What to leave behind where a building's block was. */
    private static BlockData before(Placed b, Block at) {
        String was = b.ground.get(new Canvas.Cell(at.getX(), at.getY(), at.getZ()));
        return was == null ? Material.AIR.createBlockData() : Bukkit.createBlockData(was);
    }

    private void build(Player p, Site s) {
        Placed b = new Placed(nextKey++, p.getUniqueId(), s, groundUnder(s));
        placed.put(b.key, b);
        save();
        StructureRotation turn = StructureRotation.values()[s.turn];
        Map<String, BlockData> parsed = new HashMap<>();
        Iterator<Runnable> steps = Stream.concat(weed(s), s.plan.cells.keySet().stream().<Runnable>map(c -> () -> s.at(c.x(), c.y(), c.z()).setBlockData(
                parsed.computeIfAbsent(s.plan.cells.get(c), t -> { BlockData made = Bukkit.createBlockData(t); made.rotate(turn); return made; }), false))).iterator();
        start(new Job(b, List.of(s), p, "Your " + b.name() + " is ready!" + (s.id.equals(VELODROME) ? " Right-click a bike by the track to ride." : ""), steps, null));
        CashTycoon.say(p, "Building your " + b.name() + "...", NamedTextColor.GREEN);
    }

    /** Takes everything inside along, so what the owner added or broke stays that way. */
    private void move(Player p, Placed b, Site to) {
        Site from = b.site;
        StructureRotation turn = StructureRotation.values()[Math.floorMod(to.turn - from.turn, 4)];
        List<Carried> load = new ArrayList<>();
        Set<Canvas.Cell> taken = new HashSet<>();
        for (TileState t : from.tiles()) {
            Canvas.Cell c = from.cell(t.getBlock());
            if (!belongs(from, c)) continue;
            BlockData data = t.getBlockData();
            data.rotate(turn);
            load.add(new Carried(c, data, t));
            taken.add(c);
            // Emptied right away, so nobody can take a copy out of a chest that is already on its way.
            t.getBlock().setBlockData(before(b, t.getBlock()), false);
        }
        plugin.closeTrack(trackId(b));
        Map<BlockData, BlockData> turned = new HashMap<>(); // a big building has many blocks but few kinds
        Iterator<Runnable> clear = from.topDown().filter(c -> belongs(from, c) && !(c.y() > 0 && from.at(c.x(), c.y(), c.z()).isEmpty()) && !taken.contains(c)).<Runnable>map(c -> () -> {
            Block at = from.at(c.x(), c.y(), c.z());
            load.add(new Carried(c, turned.computeIfAbsent(at.getBlockData(), was -> { BlockData made = was.clone(); made.rotate(turn); return made; }), null));
            at.setBlockData(before(b, at), false);
        }).iterator();
        start(new Job(b, List.of(from, to), p, "Your " + b.name() + " has moved!", clear, () -> {
            b.site = to;
            b.ground = groundUnder(to);
            save();
            load.sort(java.util.Comparator.comparingInt(c -> c.cell.y()));
            return Stream.concat(weed(to), load.stream().<Runnable>map(c -> () -> {
                Block at = to.at(c.cell.x(), c.cell.y(), c.cell.z());
                if (c.state == null) { at.setBlockData(c.data, false); return; }
                BlockState s = c.state.copy(at.getLocation());
                s.setBlockData(c.data);
                s.update(true, false);
            })).iterator();
        }));
        CashTycoon.say(p, "Moving your " + b.name() + "...", NamedTextColor.GREEN);
    }

    /** Underground, only what the building itself dug out belongs to it. */
    private static boolean belongs(Site s, Canvas.Cell c) { return c.y() > 0 || s.plan.cells.containsKey(c); }

    /** Removes the building's own blocks and puts the ground back. Anything its owner added stays. */
    boolean delete(Player p, Placed b) {
        String problem = placed.get(b.key) != b ? "That building is gone." : cantTouch(p, b);
        if (problem == null) for (TileState t : b.site.tiles()) {
            Block at = t.getBlock();
            String built = b.site.plan.cells.get(b.site.cell(at));
            if (built == null || !same(at.getType(), built) || !(at.getState(false) instanceof InventoryHolder h)) continue;
            if ((h instanceof Chest k ? k.getBlockInventory() : h.getInventory()).isEmpty()) continue;
            problem = "There are still things in the " + at.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ') + " at " + at.getX() + " " + at.getY() + " " + at.getZ() + ". Take them out first.";
            break;
        }
        if (problem != null) { no(p, problem); return false; }
        placed.remove(b.key);
        plugin.closeTrack(trackId(b));
        save();
        Site s = b.site;
        start(new Job(b, List.of(s), p, "Your " + b.name() + " is gone.", s.topDown().filter(c -> {
            String built = s.plan.cells.get(c);
            if (built == null) return false;
            Block at = s.at(c.x(), c.y(), c.z());
            return at.isEmpty() || same(at.getType(), built);
        }).map(c -> s.at(c.x(), c.y(), c.z())).<Runnable>map(at -> () -> at.setBlockData(before(b, at), false)).iterator(), null));
        return true;
    }
    /** Whether a block is still the one that was built, allowing for grass dying, copper aging, ice melting and coral drying out. */
    private static boolean same(Material now, String built) { return familyOf(now.getKey().getKey()).equals(familyOf(built)); }
    static String family(String block) {
        String s = block.replaceFirst("^minecraft:", "").replaceFirst("\\[.*", "").replaceFirst("^(waxed_)?(exposed_|weathered_|oxidized_|dead_)?", "");
        return switch (s) { case "grass_block", "farmland", "dirt_path", "podzol", "mycelium" -> "dirt"; case "ice", "frosted_ice" -> "water"; default -> s; };
    }

    // ---- buildings from before moving existed ----

    private static final Set<String> COMMON = Set.of("water", "dirt", "sand", "stone", "gravel");
    private static final Map<String, String> FAMILIES = new HashMap<>();
    private static String familyOf(String built) { return FAMILIES.computeIfAbsent(built, Builder::family); }

    /** Works out which building someone is looking at and adds it to the owner's list. Older versions didn't write that down. */
    void adopt(Player looker, UUID owner, String ownerName) {
        var ray = looker.rayTraceBlocks(120, FluidCollisionMode.ALWAYS);
        Block seen = ray == null ? null : ray.getHitBlock();
        if (seen == null) { no(looker, "Look straight at the building first."); return; }
        for (Placed b : placed.values()) if (b.site.contains(seen)) { no(looker, "The " + b.name() + " is already on " + (b.owner.equals(looker.getUniqueId()) ? "your" : "someone's") + " list."); return; }
        Site s = recognize(seen);
        if (s == null) { no(looker, "That doesn't look like a building from the shop. Try looking at a different part of it."); return; }
        if (jobs.stream().anyMatch(j -> j.sites.stream().anyMatch(s::overlaps)) || placed.values().stream().anyMatch(b -> b.site.overlaps(s))) { no(looker, "It's touching a building that is already on a list."); return; }
        Placed b = new Placed(nextKey++, owner, s, guessGround(s));
        placed.put(b.key, b);
        save();
        CashTycoon.say(looker, "Found it! The " + b.name() + " is on " + (owner.equals(looker.getUniqueId()) ? "your" : ownerName + "'s") + " list now. See /shop mine.", NamedTextColor.GREEN);
    }
    /** Tries every design, every way round, with each of its blocks lined up with the one being looked at. */
    private static Site recognize(Block seen) {
        String kind = family(seen.getType().getKey().getKey());
        Site best = null;
        double bestScore = 0;
        for (String id : Buildings.ALL.keySet()) {
            if (id.equals(VELODROME) || id.equals("emeraldmansion")) continue; // always written down, and slow to look for
            Canvas plan = Buildings.draw(id);
            List<Canvas.Cell> telling = new ArrayList<>(plan.cells.keySet().stream().filter(c -> c.y() > 0 && !COMMON.contains(familyOf(plan.cells.get(c)))).toList());
            Collections.shuffle(telling, new Random(1));
            for (Canvas.Cell c : plan.cells.keySet()) if (familyOf(plan.cells.get(c)).equals(kind)) for (int turn = 0; turn < 4; turn++) {
                Site s = lineUp(id, plan, seen, c, turn);
                if (!roughly(s, telling.subList(0, Math.min(40, telling.size())))) continue;
                double score = score(s);
                if (score > bestScore) { best = s; bestScore = score; }
            }
        }
        return bestScore >= 0.6 ? best : null;
    }
    private static Site lineUp(String id, Canvas plan, Block b, Canvas.Cell c, int turn) {
        int w = plan.width - 1, d = plan.depth - 1;
        int dx = switch (turn) { case 1 -> d - c.z(); case 2 -> w - c.x(); case 3 -> c.z(); default -> c.x(); };
        int dz = switch (turn) { case 1 -> c.x(); case 2 -> d - c.z(); case 3 -> w - c.x(); default -> c.z(); };
        return new Site(id, plan, b.getWorld(), b.getX() - dx, b.getY() - c.y(), b.getZ() - dz, turn);
    }
    private static boolean roughly(Site s, List<Canvas.Cell> some) {
        int wrong = 0, n = 0;
        for (Canvas.Cell c : some) {
            n++;
            if (!same(s.at(c.x(), c.y(), c.z()).getType(), s.plan.cells.get(c)) && ++wrong > 3 + n * 0.4) return false;
        }
        return wrong <= n * 0.4;
    }
    /** The share of blocks that are right, 0 to 1. Facing the right way counts too, which settles buildings that look alike from two sides. */
    private static double score(Site s) {
        StructureRotation turn = StructureRotation.values()[s.turn];
        Map<String, BlockData> parsed = new HashMap<>();
        double right = 0;
        int n = 0;
        for (Map.Entry<Canvas.Cell, String> e : s.plan.cells.entrySet()) {
            if (COMMON.contains(familyOf(e.getValue()))) continue;
            n++;
            Block b = s.at(e.getKey().x(), e.getKey().y(), e.getKey().z());
            if (!same(b.getType(), e.getValue())) continue;
            BlockData want = parsed.computeIfAbsent(e.getValue(), t -> { BlockData made = Bukkit.createBlockData(t); made.rotate(turn); return made; });
            right += b.getBlockData().equals(want) ? 1 : 0.9;
        }
        return right / Math.max(1, n);
    }
    /** Nobody wrote down what was here before, so go by the ground just outside, layer by layer. */
    private static Map<Canvas.Cell, String> guessGround(Site s) {
        Map<Integer, String> layers = new HashMap<>();
        for (int y = s.y + s.plan.bottom(); y <= s.y; y++) {
            Map<String, Integer> count = new HashMap<>();
            for (int x = s.x - 1; x <= s.x + s.wide(); x++) for (int z : new int[] {s.z - 1, s.z + s.deep()}) count.merge(s.world.getBlockAt(x, y, z).getBlockData().getAsString(), 1, Integer::sum);
            for (int z = s.z; z < s.z + s.deep(); z++) for (int x : new int[] {s.x - 1, s.x + s.wide()}) count.merge(s.world.getBlockAt(x, y, z).getBlockData().getAsString(), 1, Integer::sum);
            layers.put(y, Collections.max(count.entrySet(), Map.Entry.comparingByValue()).getKey());
        }
        Map<Canvas.Cell, String> out = groundUnder(s);
        out.replaceAll((c, now) -> layers.get(c.y()));
        return out;
    }

    private void start(Job j) {
        jobs.add(j);
        j.sites.forEach(this::keep); // so it carries on if everyone walks away
    }
    /** Keeps the land under a building loaded for the next ten seconds. If it isn't loaded yet, this starts that without waiting for it. */
    private void keep(Site s) {
        for (Spot k : s.chunks()) if (kept.put(k, Bukkit.getCurrentTick() + 200) == null) k.world.addPluginChunkTicket(k.x, k.z, plugin);
    }
    private boolean loaded(Site s) {
        keep(s);
        return s.chunks().stream().allMatch(k -> k.world.isChunkLoaded(k.x, k.z));
    }
    private void letGo() {
        for (Job j : jobs) j.sites.forEach(this::keep);
        kept.entrySet().removeIf(e -> {
            if (e.getValue() > Bukkit.getCurrentTick()) return false;
            e.getKey().world.removePluginChunkTicket(e.getKey().x, e.getKey().z, plugin);
            return true;
        });
    }

    /** Runs every tick. */
    void tick() {
        for (Iterator<Job> i = jobs.iterator(); i.hasNext(); ) {
            Job j = i.next();
            Site s = j.placed.site;
            if (!work(j, PER_TICK, TICK_TIME / jobs.size())) {
                boolean huge = s.huge();
                if (!huge || Bukkit.getCurrentTick() % 5 == 0) s.world.playSound(s.at(s.plan.width / 2, 1, s.plan.depth - 1).getLocation(), Sound.BLOCK_STONE_PLACE, 1, 0.8f);
                if (huge && j.player.isOnline() && Bukkit.getCurrentTick() % 10 == 0) j.player.sendActionBar(Component.text(j.placed.name() + ": " + CashTycoon.money(j.finished) + " blocks so far", NamedTextColor.GREEN));
                continue;
            }
            i.remove();
            if (placed.get(j.placed.key) == j.placed) open(j.placed);
            if (!j.player.isOnline()) continue;
            CashTycoon.say(j.player, j.done, NamedTextColor.GOLD);
            j.player.playSound(j.player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1);
        }
        if (Bukkit.getCurrentTick() % 20 == 0) letGo();
        if (Bukkit.getCurrentTick() % 10 == 0) for (Player p : Bukkit.getOnlinePlayers()) preview(p);
    }
    /** True when the job is done. */
    private static boolean work(Job j, int limit, long time) {
        long stop = System.nanoTime() + time;
        for (int n = 0; n < limit && System.nanoTime() < stop; n++) {
            if (!j.steps.hasNext()) {
                if (j.then == null) return true;
                j.steps = j.then.get();
                j.then = null;
            } else { j.steps.next().run(); j.finished++; }
        }
        return false;
    }
    /** The server is stopping, so don't leave half a building. */
    void finishAll() {
        for (Job j : jobs) while (!work(j, PER_TICK, Long.MAX_VALUE / 4)) { }
        jobs.clear();
    }

    // Nobody gets to change a building while it is being worked on.
    private boolean busy(Block b) { return b != null && jobs.stream().anyMatch(j -> j.sites.stream().anyMatch(s -> s.contains(b))); }
    @EventHandler(ignoreCancelled = true) public void onBreak(BlockBreakEvent e) { if (busy(e.getBlock())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) { if (busy(e.getBlock())) e.setCancelled(true); }
    @EventHandler public void onTouch(PlayerInteractEvent e) { if (busy(e.getClickedBlock())) e.setCancelled(true); }

    private void preview(Player p) {
        Held h = held(p.getInventory().getItemInMainHand());
        if (h == null) { previews.remove(p.getUniqueId()); return; }
        Site s = siteFor(p, h.id);
        Preview was = previews.get(p.getUniqueId());
        if (was == null || !was.site.equals(s) || Bukkit.getCurrentTick() % 40 == 0) previews.put(p.getUniqueId(), was = new Preview(s, problem(s, h.moving)));
        p.sendActionBar(was.problem == null ? Component.text(h.moving == null ? "Right-click to build it here" : "Right-click to move it here", NamedTextColor.GREEN) : Component.text(was.problem, NamedTextColor.RED));
        Particle.DustOptions dust = new Particle.DustOptions(was.problem == null ? Color.LIME : Color.RED, 2);
        double x1 = s.x, z1 = s.z, x2 = x1 + s.wide(), z2 = z1 + s.deep(), y1 = s.y + 1.1, y2 = s.y + 1 + s.plan.height(), step = Math.max(1, (x2 - x1 + z2 - z1) / 50);
        for (double y : new double[] {y1, y2}) {
            for (double x = x1; x <= x2; x += step) { dot(p, x, y, z1, dust); dot(p, x, y, z2, dust); }
            for (double z = z1; z <= z2; z += step) { dot(p, x1, y, z, dust); dot(p, x2, y, z, dust); }
        }
        for (double y = y1; y <= y2; y += step) for (double x : new double[] {x1, x2}) for (double z : new double[] {z1, z2}) dot(p, x, y, z, dust);
    }
    private static void dot(Player p, double x, double y, double z, Particle.DustOptions dust) { p.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust, true); }

    @EventHandler public void onQuit(PlayerQuitEvent e) { previews.remove(e.getPlayer().getUniqueId()); }
}
