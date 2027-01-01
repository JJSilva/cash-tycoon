package cashtycoon;

import java.util.*;
import java.util.Random;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.util.Transformation;
import org.joml.*;

/** Block Barons on a giant board out at sea: the spaces, the dice, the pieces and the menus. The rules are in Barons. */
final class BaronsTable implements Listener {
    // The board is 12 spaces by 8, each 5 blocks wide, around an open middle. Spaces run from the south-east corner west, then clockwise.
    static final int ACROSS = 12, DOWN = 8, TILE = 5, CX = 0, CZ = 1000, FLOOR = OceanMine.DOCK;
    private static final int X0 = CX - ACROSS * TILE / 2, Z0 = CZ - DOWN * TILE / 2, EDGE = 3, DIE = 7;
    private static final String[] COLORS = {"red", "blue", "lime", "yellow", "purple", "orange"}, DISTRICT = {"cyan", "green", "magenta", "brown", "white", "orange", "black"};
    private static final NamedTextColor[] TEXT = {NamedTextColor.RED, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.YELLOW, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD};
    private static final Material[] PIECES = {Material.OAK_BOAT, Material.SPYGLASS, Material.TURTLE_HELMET, Material.LANTERN, Material.GOLDEN_CARROT, Material.BELL};
    private static final List<String> COMPUTERS = List.of("Old Salt", "Marina", "Rusty", "Pearl", "Captain Gull");
    private static final int AWAY = 20 * 30;

    private final CashTycoon plugin;
    Barons game;
    private boolean built; // someone has been here, so the sea has to be there when the server starts
    private final String[] drawn = new String[Barons.SIZE];
    private final Map<String, Display> shown = new HashMap<>();
    private final Map<String, BlockData> made = new HashMap<>();
    private final Map<UUID, Draft> drafts = new HashMap<>();
    private int ticks, rolling, roller, walked = -1, waited;
    private String asked = "";

    BaronsTable(CashTycoon plugin) { this.plugin = plugin; use(new Barons(new Random())); }

    private void use(Barons g) {
        game = g;
        g.log = this::tell;
        g.thrower = s -> { if (rolling == 0) { roller = s; rolling = 24; } };
        rolling = 0; walked = -1; waited = 0; drafts.clear();
    }

    // ---- saving ----

    void load(ConfigurationSection c) {
        if (c == null) return;
        built = c.getBoolean("built");
        ConfigurationSection g = c.getConfigurationSection("game");
        if (g != null) use(Barons.load(g, new Random()));
    }
    void save(ConfigurationSection c) { c.set("built", built); if (!game.seats.isEmpty()) game.save(c.createSection("game")); }
    void start() { if (built) OceanMine.world(); }
    void removeAll() { shown.values().forEach(Entity::remove); shown.clear(); }

    // ---- where things are ----

    /** Which column and row of the board a space is in. */
    static int[] cell(int i) {
        int w = ACROSS - 1, h = DOWN - 1;
        return i <= w ? new int[] {w - i, h} : i <= w + h ? new int[] {0, h - (i - w)} : i <= 2 * w + h ? new int[] {i - w - h, 0} : new int[] {w, i - 2 * w - h};
    }
    /** A spot on a space. Depth counts from the outside edge of the board toward the middle. */
    static double[] spot(int i, double along, double depth) {
        int[] c = cell(i);
        double x = X0 + c[0] * TILE, z = Z0 + c[1] * TILE, far = TILE - depth;
        int w = ACROSS - 1, h = DOWN - 1;
        return i < w ? new double[] {x + along, z + far} : i < w + h ? new double[] {x + depth, z + along} : i < 2 * w + h ? new double[] {x + along, z + depth} : new double[] {x + far, z + along};
    }
    private static Block block(World w, int i, int along, int depth, int y) { double[] s = spot(i, along + 0.5, depth + 0.5); return w.getBlockAt((int) java.lang.Math.floor(s[0]), y, (int) java.lang.Math.floor(s[1])); }
    static boolean near(Location l) { return OceanMine.in(l.getWorld()) && java.lang.Math.abs(l.getX() - CX) < 45 && java.lang.Math.abs(l.getZ() - CZ) < 35; }
    private static boolean loaded(World w) {
        for (int x = X0 - EDGE >> 4; x <= X0 + ACROSS * TILE + EDGE >> 4; x++) for (int z = Z0 - EDGE >> 4; z <= Z0 + DOWN * TILE + EDGE >> 4; z++) if (!w.isChunkLoaded(x, z)) return false;
        return true;
    }

    // ---- drawing the board ----

    private void set(Block k, String block) {
        BlockData d = made.computeIfAbsent(block, Bukkit::createBlockData);
        if (!k.getBlockData().equals(d)) k.setBlockData(d, false);
    }
    static String ground(int i) {
        return switch (Barons.SPACES.get(i).kind()) {
            case PLACE -> (i & 1) == 0 ? "smooth_sandstone" : "birch_planks";
            case FERRY -> "spruce_planks"; case WORKS -> "waxed_cut_copper"; case BOTTLE -> "light_blue_concrete"; case TOLL -> "polished_andesite";
            case PORT -> "gold_block"; case BRIG -> "deepslate_tiles"; case BAY -> "sea_lantern"; case STORM -> "gray_concrete";
        };
    }
    /** What is on a space: the block for each spot that matters, or null to leave it out. Heights count up from the floor. */
    String look(int i, int along, int depth, int up) {
        Barons.Space k = Barons.SPACES.get(i);
        int o = game.owner[i], l = game.level[i];
        if (up == 0) {
            if (k.kind() == Barons.Kind.PLACE && depth == TILE - 1) return DISTRICT[k.district()] + "_concrete";
            if (k.kind() == Barons.Kind.STORM && along == depth) return "yellow_concrete";
            return ground(i);
        }
        if (k.kind() == Barons.Kind.BRIG && depth == TILE - 1 && along == TILE - 1 && up <= 3) return "chiseled_deepslate";
        if (depth == 0 && up == 1 && o >= 0) return (game.pawned[i] && (along & 1) == 1 ? "gray" : COLORS[o]) + "_carpet";
        if (depth == TILE - 1 && l > 0) {
            if (l < Barons.TOP) return along >= l ? "air" : up == 1 ? "oak_planks" : up == 2 ? "spruce_slab" : "air";
            if (along == 2) return up <= 4 ? "quartz_pillar" : up == 5 ? "gold_block" : "lantern";
            if ((along == 1 || along == 3) && up <= 2) return "stone_bricks";
        }
        return "air";
    }
    private void drawSpaces(World w) {
        for (int i = 0; i < Barons.SIZE; i++) {
            String now = game.owner[i] + "/" + game.level[i] + "/" + game.pawned[i];
            if (now.equals(drawn[i])) continue;
            for (int a = 0; a < TILE; a++) for (int d = 0; d < TILE; d++) for (int up = 0; up <= 6; up++) set(block(w, i, a, d, FLOOR + up), look(i, a, d, up));
            drawn[i] = now;
        }
    }
    private void build(World w) {
        int wide = ACROSS * TILE, deep = DOWN * TILE;
        for (int x = -EDGE; x < wide + EDGE; x++) for (int z = -EDGE; z < deep + EDGE; z++) {
            boolean edge = x < 0 || z < 0 || x >= wide || z >= deep, middle = x >= TILE && z >= TILE && x < wide - TILE && z < deep - TILE;
            if (edge) set(w.getBlockAt(X0 + x, FLOOR, Z0 + z), "dark_prismarine");
            else if (middle) set(w.getBlockAt(X0 + x, FLOOR, Z0 + z), middleAt(x, z));
        }
        Arrays.fill(drawn, null);
        drawSpaces(w);
        face(w, 0, game.d1); face(w, 1, game.d2);
    }
    static String middleAt(int x, int z) {
        double a = (x + 0.5 - ACROSS * TILE / 2.0) / 24, b = (z + 0.5 - DOWN * TILE / 2.0) / 14, r = a * a + b * b;
        return r < 0.7 ? "prismarine_bricks" : r < 0.85 ? "gold_block" : "smooth_quartz";
    }
    static int dieX(int die) { return CX + (die == 0 ? -11 : 4); }
    /** Whether a die showing this number has a dot here, 0 to 6 across and down. */
    static boolean dot(int n, int a, int b) {
        if (a % 2 == 0 || b % 2 == 0) return false;
        int x = a / 2, y = b / 2; // 0 to 2
        if (x == 1 && y == 1) return n % 2 == 1;
        if (y == 1) return n == 6;
        if (x == 1) return false;
        return n >= 4 || n >= 2 && x == y;
    }
    private void face(World w, int die, int n) {
        int x0 = dieX(die), y0 = FLOOR + 1, z0 = CZ - DIE / 2;
        for (int x = 0; x < DIE; x++) for (int y = 0; y < DIE; y++) for (int z = 0; z < DIE; z++) {
            boolean sx = x == 0 || x == DIE - 1, sy = y == 0 || y == DIE - 1, sz = z == 0 || z == DIE - 1;
            if (!sx && !sy && !sz) continue;
            boolean dot = sz && dot(n, x, y) || sx && dot(n, z, y) || sy && dot(n, x, z);
            set(w.getBlockAt(x0 + x, y0 + y, z0 + z), dot ? "black_concrete" : "white_concrete");
        }
    }

    // ---- signs and pieces ----

    private <T extends Display> T show(World w, String key, Class<T> type, Location at, java.util.function.Consumer<T> setup) {
        Display d = shown.get(key);
        if (d == null || !d.isValid()) {
            d = w.spawn(at, type, t -> { t.setPersistent(false); setup.accept(t); });
            shown.put(key, d);
        } else if (d.getLocation().distanceSquared(at) > 1e-4) d.teleport(at);
        return type.cast(d);
    }
    private void sign(World w, String key, Location at, Component text, float size) {
        TextDisplay t = show(w, key, TextDisplay.class, at, d -> {
            d.setBillboard(Display.Billboard.CENTER);
            d.setTeleportDuration(4);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size), new Quaternionf()));
        });
        if (!text.equals(t.text())) t.text(text);
    }
    private void drawSigns(World w) {
        for (int i = 0; i < Barons.SIZE; i++) {
            Barons.Space k = Barons.SPACES.get(i);
            int o = game.owner[i];
            String more = o >= 0 ? "\n" + game.seats.get(o).name + (game.pawned[i] ? "\nPawned" : k.kind() == Barons.Kind.WORKS ? "" : "\nRent $" + game.rent(i)) : k.forSale() ? "\n$" + k.price() : k.kind() == Barons.Kind.TOLL ? "\nPay $" + k.price() : "";
            double[] s = spot(i, 2.5, 0.5);
            sign(w, "space" + i, new Location(w, s[0], FLOOR + 2.3, s[1]), Component.text(k.name() + more, o >= 0 ? TEXT[o] : NamedTextColor.WHITE), 0.9f);
        }
        for (int s = 0; s < Barons.MOST; s++) {
            if (s >= game.seats.size() || game.seats.get(s).out) { for (String part : List.of("base", "piece", "name")) { Display d = shown.remove(part + s); if (d != null) d.remove(); } continue; }
            Barons.Seat p = game.seats.get(s);
            int at = s == game.turn && walked >= 0 ? (p.at + walked) % Barons.SIZE : p.at, n = s;
            double[] on = spot(at, 1 + 1.5 * (s % 3), 1.6 + 1.3 * (s / 3));
            Location l = new Location(w, on[0], FLOOR + 1, on[1]);
            show(w, "base" + s, BlockDisplay.class, l, d -> {
                d.setBlock(Bukkit.createBlockData(COLORS[n] + "_concrete")); d.setTeleportDuration(4);
                d.setTransformation(new Transformation(new Vector3f(-0.45f, 0, -0.45f), new Quaternionf(), new Vector3f(0.9f, 0.4f, 0.9f), new Quaternionf()));
            });
            show(w, "piece" + s, ItemDisplay.class, l.clone().add(0, 0.95, 0), d -> {
                d.setItemStack(new ItemStack(PIECES[n])); d.setTeleportDuration(4); d.setBillboard(Display.Billboard.VERTICAL);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.1f), new Quaternionf()));
            });
            sign(w, "name" + s, l.clone().add(0, 1.6, 0), Component.text(p.name + (p.brig > 0 ? " (Brig)" : ""), TEXT[s]), 0.8f);
        }
        Component score = Component.text("BLOCK BARONS\n", NamedTextColor.GOLD).append(Component.text(status(), NamedTextColor.WHITE));
        for (int s = 0; s < game.seats.size(); s++) { Barons.Seat p = game.seats.get(s); score = score.append(Component.text("\n" + p.name + (p.out ? "  out" : "  $" + p.cash), p.out ? NamedTextColor.GRAY : TEXT[s])); }
        sign(w, "score", new Location(w, CX + 0.5, FLOOR + 9.5, CZ + 0.5), score, 4);
    }
    private String status() {
        if (game.phase == Barons.Phase.LOBBY) return "Right-click to join";
        if (game.phase == Barons.Phase.OVER) return game.now().name + " wins!";
        String who = game.seats.get(game.waitingFor()).name;
        if (game.offer != null) return who + " is thinking about a trade";
        return switch (game.phase) {
            case ROLL -> who + (rolling > 0 ? " rolls..." : " to roll"); case MOVING -> who + " rolled " + (game.d1 + game.d2);
            case BUY -> who + ": buy " + Barons.SPACES.get(game.now().at).name() + "?";
            case AUCTION -> "Auction: " + Barons.SPACES.get(game.now().at).name() + ", $" + game.high + "\n" + who + " to bid";
            case DEBT -> who + " owes $" + game.debt; default -> who + " to finish the turn";
        };
    }

    // ---- going there ----

    /** At the board already, this opens the menu. */
    void visit(Player p) {
        if (near(p.getLocation())) { open(p, Page.MAIN, 0); return; }
        World w = OceanMine.world();
        CashTycoon.say(p, "Sailing to the Block Barons board...", NamedTextColor.AQUA);
        w.getChunksAtAsync(X0 - EDGE >> 4, Z0 - EDGE >> 4, X0 + ACROSS * TILE + EDGE >> 4, Z0 + DOWN * TILE + EDGE >> 4, true, () -> {
            build(w);
            built = true;
            plugin.changed();
            if (!p.isOnline()) return;
            p.leaveVehicle(); p.eject(); p.setFallDistance(0);
            p.teleportAsync(new Location(w, CX + 0.5, FLOOR + 1, CZ + 11.5, 180, 0)).thenAccept(ok -> {
                if (!ok) { CashTycoon.say(p, "Something stopped the trip. Try again.", NamedTextColor.RED); return; }
                CashTycoon.say(p, "Right-click the board any time to open the game menu, or type /board.", NamedTextColor.GREEN);
                asked = ""; // so it asks again if it's their move
            });
        });
    }

    // ---- keeping the game going ----

    private List<Player> people() {
        Set<Player> out = new LinkedHashSet<>();
        for (Barons.Seat s : game.seats) { Player p = s.id == null ? null : Bukkit.getPlayer(s.id); if (p != null) out.add(p); }
        for (Player p : Bukkit.getOnlinePlayers()) if (near(p.getLocation())) out.add(p);
        return new ArrayList<>(out);
    }
    private void tell(String text) { for (Player p : people()) p.sendMessage(Component.text("[Barons] ", NamedTextColor.GOLD).append(Component.text(text, NamedTextColor.WHITE))); }
    private void sound(Sound s, float pitch) { for (Player p : people()) if (near(p.getLocation())) p.playSound(p, s, 0.7f, pitch); }

    /** Does something in the game, telling this player if the rules don't allow it. */
    private void act(Player p, Runnable r) {
        try {
            if (rolling > 0 || game.phase == Barons.Phase.MOVING) throw new Barons.No("Wait for the dice.");
            r.run();
        } catch (Barons.No e) { CashTycoon.say(p, e.getMessage(), NamedTextColor.RED); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 0.7f, 1); }
        changed();
    }
    private void changed() {
        plugin.changed();
        waited = 0;
        World w = Bukkit.getWorld(OceanMine.WORLD);
        if (w != null && loaded(w)) { drawSpaces(w); drawSigns(w); if (rolling == 0) { face(w, 0, game.d1); face(w, 1, game.d2); } }
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu m) fill(p, m);
    }
    void tick() {
        ticks++;
        World w = built ? Bukkit.getWorld(OceanMine.WORLD) : null;
        if (w == null) return;
        boolean here = loaded(w);
        if (here && ticks % 20 == 0) { drawSpaces(w); drawSigns(w); }
        if (!game.playing() || game.seats.stream().noneMatch(s -> s.id != null && Bukkit.getPlayer(s.id) != null)) return; // waits for someone to come back
        if (rolling > 0) {
            if (--rolling > 0) {
                if (rolling % 3 == 0) { if (here) { face(w, 0, 1 + game.random.nextInt(6)); face(w, 1, 1 + game.random.nextInt(6)); } sound(Sound.BLOCK_NOTE_BLOCK_HAT, 1 + rolling / 30f); }
                return;
            }
            try { game.roll(roller); } catch (Barons.No e) { /* the turn moved on */ }
            if (here) { face(w, 0, game.d1); face(w, 1, game.d2); }
            sound(Sound.BLOCK_NOTE_BLOCK_BELL, 1);
            changed();
        } else if (game.phase == Barons.Phase.MOVING) {
            if (walked < 0) walked = 0;
            if (ticks % 4 != 0) return;
            if (walked < game.d1 + game.d2) { walked++; sound(Sound.BLOCK_WOOD_STEP, 1.4f); if (here) drawSigns(w); return; }
            walked = -1;
            game.land();
            changed();
        } else {
            Barons.Seat s = game.seats.get(game.waitingFor());
            Player p = s.id == null ? null : Bukkit.getPlayer(s.id);
            waited++;
            if (p != null) { ask(p); return; }
            if (waited < (s.id == null ? 25 : AWAY)) return;
            if (s.id != null) tell(s.name + " is away, so the computer plays for them.");
            game.think();
            if (rolling == 0) changed();
            if (s.id != null) waited = AWAY - 40;
        }
    }
    /** Lets a player know, once, that the game is waiting for them. */
    private void ask(Player p) {
        String now = game.waitingFor() + "/" + game.phase + "/" + game.turns + "/" + game.now().at + "/" + game.high + "/" + game.offer + "/" + game.doubles;
        if (now.equals(asked)) return;
        asked = now;
        if (!near(p.getLocation())) { CashTycoon.say(p, "Block Barons is waiting for you. Type /board to go there.", NamedTextColor.GOLD); return; }
        p.playSound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 1.2f);
        InventoryType open = p.getOpenInventory().getType();
        if (open == InventoryType.CRAFTING || open == InventoryType.CREATIVE) open(p, Page.MAIN, 0);
    }

    // ---- menus ----

    private enum Page { MAIN, SPACES, SPACE, PARTNER, TRADE }
    private static final class Menu implements InventoryHolder {
        final Page page; final int about; Inventory inv; String armed; final Map<Integer, Runnable> does = new HashMap<>();
        Menu(Page page, int about) { this.page = page; this.about = about; }
        @Override public Inventory getInventory() { return inv; }
    }
    /** A trade being put together. */
    private static final class Draft { final Set<Integer> give = new TreeSet<>(), get = new TreeSet<>(); int cash; }

    private void open(Player p, Page page, int about) {
        Menu m = new Menu(page, about);
        m.inv = Bukkit.createInventory(m, 54, Component.text(switch (page) { case MAIN -> "Block Barons"; case SPACES -> "All spaces"; case SPACE -> Barons.SPACES.get(about).name(); case PARTNER -> "Trade with..."; case TRADE -> "Trade with " + game.seats.get(about).name; }));
        fill(p, m);
        p.openInventory(m.inv);
    }
    private static void put(Menu m, int slot, Material icon, String name, NamedTextColor color, List<String> lore, Runnable does) {
        m.inv.setItem(slot, Shop.icon(new ItemStack(icon), name, color, lore));
        if (does != null) m.does.put(slot, does);
    }
    /** A button that needs a second click. */
    private void sure(Player p, Menu m, int slot, Material icon, String name, List<String> lore, Runnable does) {
        boolean armed = name.equals(m.armed);
        put(m, slot, icon, armed ? "Click again: " + name : name, armed ? NamedTextColor.YELLOW : NamedTextColor.RED, lore, () -> { if (armed) { m.armed = null; does.run(); } else { m.armed = name; fill(p, m); } });
    }
    private void fill(Player p, Menu m) {
        m.inv.clear();
        m.does.clear();
        int me = game.seatOf(p.getUniqueId());
        switch (m.page) {
            case MAIN -> main(p, m, me);
            case SPACES -> {
                for (int i = 0; i < Barons.SIZE; i++) { int k = i; put(m, i, icon(i), Barons.SPACES.get(i).name(), game.owner[i] >= 0 ? TEXT[game.owner[i]] : NamedTextColor.WHITE, about(i), Barons.SPACES.get(i).forSale() ? () -> open(p, Page.SPACE, k) : null); }
                back(p, m, Page.MAIN, 0);
            }
            case SPACE -> space(p, m, me);
            case PARTNER -> {
                int slot = 19;
                for (int s = 0; s < game.seats.size(); s++) if (s != me && !game.seats.get(s).out) { int k = s; put(m, slot++, wool(s), game.seats.get(s).name, TEXT[s], List.of("$" + game.seats.get(s).cash), () -> { drafts.put(p.getUniqueId(), new Draft()); open(p, Page.TRADE, k); }); }
                back(p, m, Page.MAIN, 0);
            }
            case TRADE -> trade(p, m, me);
        }
    }
    private void back(Player p, Menu m, Page to, int about) { put(m, 45, Material.ARROW, "Back", NamedTextColor.WHITE, List.of(), () -> open(p, to, about)); }
    private static Material wool(int s) { return Material.matchMaterial(COLORS[s] + "_wool"); }
    private static Material icon(int i) {
        Barons.Space k = Barons.SPACES.get(i);
        return switch (k.kind()) {
            case PLACE -> Material.matchMaterial(DISTRICT[k.district()] + "_concrete"); case FERRY -> Material.SPRUCE_BOAT; case WORKS -> Material.PISTON; case BOTTLE -> Material.GLASS_BOTTLE;
            case TOLL -> Material.GOLD_NUGGET; case PORT -> Material.COMPASS; case BRIG -> Material.IRON_BARS; case BAY -> Material.LILY_PAD; case STORM -> Material.LIGHTNING_ROD;
        };
    }
    private List<String> about(int i) {
        Barons.Space k = Barons.SPACES.get(i);
        List<String> out = new ArrayList<>();
        if (k.forSale()) {
            out.add(game.owner[i] < 0 ? "For sale: $" + k.price() : "Belongs to " + game.seats.get(game.owner[i]).name + (game.pawned[i] ? ", pawned" : ""));
            switch (k.kind()) {
                case FERRY -> out.add("Rent $40, $100 or $220 for 1, 2 or 3 ferries");
                case WORKS -> out.add("Rent is 5 times the dice, or 12 times with both");
                default -> {
                    out.add(Barons.DISTRICTS[k.district()] + " district. Building costs $" + Barons.buildCost(i));
                    out.add("Rent $" + Barons.rentAt(i, 0) + ", or double for the whole district");
                    for (int l = 1; l <= Barons.TOP; l++) out.add((game.level[i] == l ? "> " : "") + (l == Barons.TOP ? "Tower" : l + (l == 1 ? " cabin" : " cabins")) + ": $" + Barons.rentAt(i, l));
                }
            }
        } else out.add(switch (k.kind()) {
            case PORT -> "Collect $" + Barons.SALARY + " for passing or landing"; case BOTTLE -> "Open a bottle and see what happens"; case TOLL -> "Pay $" + k.price();
            case BRIG -> "Nothing happens if you're just visiting"; case BAY -> "A quiet rest"; default -> "Blows you to the Brig";
        });
        StringJoiner here = new StringJoiner(", ", "Here: ", "").setEmptyValue("");
        for (Barons.Seat s : game.seats) if (!s.out && s.at == i) here.add(s.name);
        if (here.length() > 0) out.add(here.toString());
        return out;
    }

    private void main(Player p, Menu m, int me) {
        List<String> scores = new ArrayList<>(List.of(status().split("\n")));
        for (Barons.Seat s : game.seats) scores.add(s.name + ": " + (s.out ? "out" : "$" + s.cash));
        put(m, 4, Material.BOOK, me >= 0 && game.playing() ? "You have $" + game.seats.get(me).cash : "Block Barons", NamedTextColor.GOLD, scores, null);
        put(m, 37, Material.FILLED_MAP, "All spaces", NamedTextColor.AQUA, List.of("See prices and rents", "Build, sell or pawn your own"), () -> open(p, Page.SPACES, 0));
        put(m, 41, Material.RED_BED, "Go home", NamedTextColor.AQUA, List.of("The game waits while you're", "offline, if everyone is"), () -> { p.closeInventory(); plugin.goHome(p); });
        if (game.phase == Barons.Phase.LOBBY) {
            if (me < 0) put(m, 20, Material.LIME_CONCRETE, "Join", NamedTextColor.GREEN, List.of(), () -> act(p, () -> game.join(p.getUniqueId(), p.getName())));
            else put(m, 20, Material.RED_CONCRETE, "Leave", NamedTextColor.RED, List.of(), () -> act(p, () -> game.leave(me)));
            put(m, 22, Material.REDSTONE, "Add a computer player", NamedTextColor.AQUA, List.of("2 to " + Barons.MOST + " players in all"), () -> act(p, () -> game.join(null, COMPUTERS.stream().filter(n -> game.seats.stream().noneMatch(s -> s.name.equals(n))).findFirst().orElse("Computer"))));
            if (game.seats.stream().anyMatch(s -> s.id == null)) put(m, 31, Material.GUNPOWDER, "Remove a computer player", NamedTextColor.GRAY, List.of(), () -> act(p, () -> { for (int s = game.seats.size() - 1; s >= 0; s--) if (game.seats.get(s).id == null) { game.leave(s); return; } }));
            put(m, 24, Material.EMERALD_BLOCK, "Start the game", NamedTextColor.GREEN, List.of(), () -> act(p, () -> { if (me < 0) throw new Barons.No("Join first."); game.start(); }));
            return;
        }
        if (game.phase == Barons.Phase.OVER) { put(m, 22, Material.EMERALD_BLOCK, "New game", NamedTextColor.GREEN, List.of(game.now().name + " won this one"), () -> act(p, () -> use(new Barons(new Random())))); return; }
        if (me < 0) return;
        Barons.Seat s = game.seats.get(me);
        if (!s.out && game.turn == me) {
            put(m, 39, Material.CHEST, "Trade", NamedTextColor.AQUA, List.of("Swap places and cash"), () -> open(p, Page.PARTNER, 0));
            sure(p, m, 42, Material.SKELETON_SKULL, "Give up", List.of("You lose everything in this game"), () -> act(p, () -> game.giveUp(me)));
        }
        sure(p, m, 43, Material.BARRIER, "End the game for everyone", List.of("Whoever is worth the most wins"), () -> act(p, game::finish));
        if (rolling > 0 || game.phase == Barons.Phase.MOVING) { put(m, 22, Material.CLOCK, "Rolling...", NamedTextColor.GRAY, List.of(), null); return; }
        if (game.offer != null && game.offer.from() == me) { put(m, 22, Material.RED_CONCRETE, "Take the offer back", NamedTextColor.RED, List.of(), () -> act(p, () -> game.answer(me, false))); return; }
        if (game.waitingFor() != me) { put(m, 22, Material.CLOCK, "Waiting for " + game.seats.get(game.waitingFor()).name, NamedTextColor.GRAY, List.of(), null); return; }
        if (game.offer != null) {
            Barons.Offer o = game.offer;
            List<String> deal = List.of("You get: " + Barons.side(o.give(), o.cash()), "You give: " + Barons.side(o.get(), -o.cash()));
            put(m, 20, Material.LIME_CONCRETE, "Accept " + game.seats.get(o.from()).name + "'s trade", NamedTextColor.GREEN, deal, () -> act(p, () -> game.answer(me, true)));
            put(m, 24, Material.RED_CONCRETE, "Say no", NamedTextColor.RED, deal, () -> act(p, () -> game.answer(me, false)));
            return;
        }
        Barons.Space here = Barons.SPACES.get(game.now().at);
        switch (game.phase) {
            case ROLL -> {
                put(m, 22, Material.QUARTZ_BLOCK, "Roll the dice", NamedTextColor.GREEN, s.brig > 0 ? List.of("Doubles get you out of the Brig", "Tries left: " + s.brig) : List.of(), () -> act(p, () -> game.thrower.accept(me)));
                if (s.brig > 0) put(m, 20, Material.GOLD_INGOT, "Pay $" + Barons.FINE + " to leave", NamedTextColor.GOLD, List.of(), () -> act(p, () -> game.payFine(me)));
                if (s.brig > 0 && s.passes > 0) put(m, 24, Material.PAPER, "Use a favor to leave", NamedTextColor.AQUA, List.of("You have " + s.passes), () -> act(p, () -> game.usePass(me)));
            }
            case BUY -> {
                put(m, 20, Material.LIME_CONCRETE, "Buy for $" + here.price(), NamedTextColor.GREEN, about(s.at), () -> act(p, () -> game.buy(me)));
                put(m, 22, icon(s.at), here.name(), NamedTextColor.WHITE, about(s.at), null);
                put(m, 24, Material.BELL, "Auction it", NamedTextColor.GOLD, List.of("Everyone can bid, you too"), () -> act(p, () -> game.auction(me)));
            }
            case AUCTION -> {
                int slot = 19;
                for (int more : new int[] {1, 10, 50, 100}) { int to = game.high + more; put(m, slot++, Material.GOLD_NUGGET, "Bid $" + to, NamedTextColor.GREEN, List.of(), () -> act(p, () -> game.bid(me, to))); }
                put(m, 4, icon(game.now().at), here.name(), NamedTextColor.WHITE, about(game.now().at), null);
                put(m, 25, Material.RED_CONCRETE, "Stop bidding", NamedTextColor.RED, List.of(game.highest < 0 ? "No bids yet" : game.seats.get(game.highest).name + " bid $" + game.high), () -> act(p, () -> game.passBid(me)));
            }
            case DEBT -> {
                boolean can = s.cash >= game.debt;
                put(m, 22, can ? Material.LIME_CONCRETE : Material.RED_CONCRETE, "Pay $" + game.debt, can ? NamedTextColor.GREEN : NamedTextColor.RED, can ? List.of() : List.of("You need $" + (game.debt - s.cash) + " more", "Sell or pawn something under All spaces,", "or give up"), () -> act(p, () -> game.pay(me)));
            }
            case END -> put(m, 22, Material.LIME_CONCRETE, game.again ? "Roll again" : "End your turn", NamedTextColor.GREEN, List.of(game.again ? "You rolled doubles" : "Build or trade first if you like"), () -> act(p, () -> { boolean more = game.again; game.endTurn(me); if (more) game.thrower.accept(me); }));
            default -> { }
        }
    }
    private void space(Player p, Menu m, int me) {
        int i = m.about;
        put(m, 13, icon(i), Barons.SPACES.get(i).name(), NamedTextColor.WHITE, about(i), null);
        back(p, m, Page.SPACES, 0);
        if (me < 0 || game.owner[i] != me) return;
        if (Barons.SPACES.get(i).kind() == Barons.Kind.PLACE) {
            put(m, 29, Material.OAK_PLANKS, "Build for $" + Barons.buildCost(i), NamedTextColor.GREEN, List.of("You need the whole district", "Cabins left: " + game.cabinsLeft() + ", towers: " + game.towersLeft()), () -> act(p, () -> game.build(me, i)));
            put(m, 30, Material.IRON_AXE, "Sell a building for $" + Barons.buildCost(i) / 2, NamedTextColor.GOLD, List.of(), () -> act(p, () -> game.sell(me, i)));
        }
        if (game.pawned[i]) put(m, 33, Material.GOLD_INGOT, "Get it back for $" + Barons.redeemCost(i), NamedTextColor.GREEN, List.of(), () -> act(p, () -> game.redeem(me, i)));
        else put(m, 33, Material.GOLD_NUGGET, "Pawn it for $" + Barons.pawnValue(i), NamedTextColor.GOLD, List.of("It earns no rent until you", "buy it back for $" + Barons.redeemCost(i)), () -> act(p, () -> game.pawn(me, i)));
    }
    private void trade(Player p, Menu m, int me) {
        int them = m.about;
        back(p, m, Page.PARTNER, 0);
        if (me < 0 || !game.playing() || them >= game.seats.size()) return;
        Draft d = drafts.computeIfAbsent(p.getUniqueId(), k -> new Draft());
        d.give.removeIf(i -> game.owner[i] != me); d.get.removeIf(i -> game.owner[i] != them);
        int mine = 0, theirs = 18;
        for (int i = 0; i < Barons.SIZE; i++) {
            int k = i;
            if (game.owner[i] != me && game.owner[i] != them) continue;
            Set<Integer> side = game.owner[i] == me ? d.give : d.get;
            int slot = game.owner[i] == me ? mine++ : theirs++;
            if (slot >= (game.owner[i] == me ? 18 : 36)) continue;
            boolean in = side.contains(i);
            List<String> lore = new ArrayList<>(List.of(in ? "In the trade. Click to take it out" : "Click to add"));
            lore.addAll(about(i));
            put(m, slot, icon(i), (game.owner[i] == me ? "Yours: " : "Theirs: ") + Barons.SPACES.get(i).name(), in ? NamedTextColor.GREEN : NamedTextColor.WHITE, lore, () -> { if (!side.remove(k)) side.add(k); fill(p, m); });
            if (in) m.inv.getItem(slot).editMeta(t -> t.setEnchantmentGlintOverride(true));
        }
        int slot = 37;
        for (int more : new int[] {-100, -10, 0, 10, 100}) {
            if (more == 0) put(m, slot++, Material.GOLD_INGOT, d.cash == 0 ? "No cash" : d.cash > 0 ? "You pay $" + d.cash : "They pay $" + -d.cash, NamedTextColor.GOLD, List.of("Use the buttons beside this"), null);
            else put(m, slot++, Material.GOLD_NUGGET, more > 0 ? "You pay $" + more + " more" : "They pay $" + -more + " more", NamedTextColor.YELLOW, List.of(), () -> { d.cash += more; fill(p, m); });
        }
        put(m, 53, Material.LIME_CONCRETE, "Send the offer", NamedTextColor.GREEN, List.of("You give: " + Barons.side(List.copyOf(d.give), d.cash), "You get: " + Barons.side(List.copyOf(d.get), -d.cash)), () -> act(p, () -> {
            game.propose(new Barons.Offer(me, them, List.copyOf(d.give), List.copyOf(d.get), d.cash));
            drafts.remove(p.getUniqueId());
            open(p, Page.MAIN, 0);
        }));
    }

    @EventHandler public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder(false) instanceof Menu) e.setCancelled(true); }
    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != m.inv || !(e.getWhoClicked() instanceof Player p) || e.getClick() == ClickType.DOUBLE_CLICK) return;
        Runnable does = m.does.get(e.getSlot());
        if (does == null) return;
        p.playSound(p, Sound.UI_BUTTON_CLICK, 0.5f, 1);
        // Menus must not be swapped in the middle of a click, and the button may be gone by then.
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder(false) == m && m.does.get(e.getSlot()) == does) does.run(); });
    }
    @EventHandler public void onUse(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!e.getAction().isRightClick() || e.getHand() != EquipmentSlot.HAND || !near(p.getLocation()) || e.getItem() != null && e.getClickedBlock() == null) return;
        if (e.getClickedBlock() != null && !near(e.getClickedBlock().getLocation())) return;
        e.setCancelled(true);
        open(p, Page.MAIN, 0);
    }
}
