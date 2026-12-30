package cashtycoon;

import java.util.*;
import java.util.function.Supplier;

/** Every building the shop can sell. Prices are in shop.yml. */
final class Buildings {
    record Plan(String id, String name, String icon, boolean house, Supplier<Canvas> draw) {}

    static final Map<String, Plan> ALL = new LinkedHashMap<>();
    private static final Map<String, Canvas> DRAWN = new HashMap<>();

    private static final Set<String> CUSTOM = new HashSet<>();

    static boolean builtIn(String id) { return ALL.containsKey(id) && !CUSTOM.contains(id); }
    /** Ones whose file is gone stay known until a restart, because some may still be standing. */
    static void use(List<Custom> custom) {
        for (Custom c : custom) { CUSTOM.add(c.plan().id()); ALL.put(c.plan().id(), c.plan()); DRAWN.remove(c.plan().id()); }
    }
    static Canvas draw(String id) { return DRAWN.computeIfAbsent(id, i -> ALL.get(i).draw().get().finish()); }

    private static void house(String id, String name, String icon, Supplier<Canvas> draw) { ALL.put(id, new Plan(id, name, icon, true, draw)); }
    private static void big(String id, String name, String icon, Supplier<Canvas> draw) { ALL.put(id, new Plan(id, name, icon, false, draw)); }

    static {
        house("tent", "Camping Tent", "WHITE_WOOL", Buildings::tent);
        house("cabin", "Log Cabin", "SPRUCE_LOG", Buildings::cabin);
        house("cottage", "Stone Cottage", "COBBLESTONE", Buildings::cottage);
        house("igloo", "Igloo", "SNOW_BLOCK", Buildings::igloo);
        house("desert", "Desert House", "SANDSTONE", Buildings::desert);
        house("hobbit", "Hobbit Hole", "GRASS_BLOCK", Buildings::hobbit);
        house("aframe", "A-Frame", "DARK_OAK_STAIRS", Buildings::aframe);
        house("mushroom", "Mushroom House", "RED_MUSHROOM_BLOCK", Buildings::mushroom);
        house("farmhouse", "Farmhouse", "HAY_BLOCK", Buildings::farmhouse);
        house("beach", "Beach House", "JUNGLE_PLANKS", Buildings::beach);
        house("treehouse", "Treehouse", "OAK_LEAVES", Buildings::treehouse);
        house("brick", "Brick House", "BRICKS", Buildings::brick);
        house("townhouse", "Town House", "DEEPSLATE_BRICKS", Buildings::townhouse);
        house("candy", "Candy House", "PINK_CONCRETE", Buildings::candy);
        house("haunted", "Haunted House", "JACK_O_LANTERN", Buildings::haunted);
        house("lodge", "Mountain Lodge", "STRIPPED_SPRUCE_LOG", Buildings::lodge);
        house("japanese", "Japanese House", "CHERRY_PLANKS", Buildings::japanese);
        house("glass", "Glass House", "LIGHT_BLUE_STAINED_GLASS", Buildings::glass);
        house("modern", "Modern House", "WHITE_CONCRETE", Buildings::modern);
        house("villa", "Pool Villa", "QUARTZ_BLOCK", Buildings::villa);

        big("watchtower", "Watchtower", "LADDER", Buildings::watchtower);
        big("lake", "Jet Ski Lake", "WATER_BUCKET", Buildings::lake);
        big("barn", "Big Red Barn", "RED_CONCRETE", Buildings::barn);
        big("windmill", "Windmill", "WHEAT", Buildings::windmill);
        big("woodfort", "Wooden Fort", "OAK_LOG", Buildings::woodFort);
        big("lighthouse", "Lighthouse", "SEA_LANTERN", Buildings::lighthouse);
        big("ocean", "Submarine Tank", "PRISMARINE_BRICKS", Buildings::ocean);
        big("stonefort", "Stone Fort", "STONE_BRICKS", Buildings::stoneFort);
        big("pyramid", "Pyramid", "CHISELED_SANDSTONE", Buildings::pyramid);
        big("airport", "Airport", "BLACK_CONCRETE", Buildings::airport);
        big("mansion", "Mansion", "DARK_OAK_PLANKS", Buildings::mansion);
        big("rocket", "Rocket Ship", "FIREWORK_ROCKET", Buildings::rocket);
        big("castle", "Castle", "MOSSY_STONE_BRICKS", Buildings::castle);
        big("velodrome", "Velodrome", "LIGHT_BLUE_CONCRETE", Velodrome::plan);
        big("megamansion", "Mega Mansion", "GOLD_BLOCK", Buildings::megaMansion);
        big("skyscraper", "Skyscraper", "BLUE_STAINED_GLASS", Buildings::skyscraper);
        big("emeraldmansion", "Emerald Pyramid Mansion", "EMERALD_BLOCK", EmeraldMansion::plan);
    }

    // ---- shared pieces ----

    /** Bed, chest, crafting table and furnace along the north wall. x1..x2 are the inside corners. */
    private static void furnish(Canvas c, int x1, int y, int z, int x2, String bed) {
        c.bed(x1, y, z + 1, bed);
        c.set(x1 + 1, y, z, "chest[facing=south]");
        c.set(x2, y, z, "crafting_table");
        c.set(x2 - 1, y, z, "furnace[facing=south]");
    }
    private static void window(Canvas c, int x1, int y1, int z1, int x2, int y2, int z2) { c.box(x1, y1, z1, x2, y2, z2, "glass_pane"); }
    private static void flowers(Canvas c, int z, int... xs) {
        String[] kinds = {"poppy", "dandelion", "blue_orchid", "allium", "oxeye_daisy"};
        for (int i = 0; i < xs.length; i++) { c.set(xs[i], 0, z, "grass_block"); c.set(xs[i], 1, z, kinds[i % kinds.length]); }
    }

    // ---- houses ----

    private static Canvas tent() {
        Canvas c = new Canvas(9, 9);
        c.box(1, 0, 1, 7, 0, 7, "coarse_dirt");
        for (int i = 0; i < 4; i++) for (int x : new int[] {1 + i, 7 - i}) c.box(x, 1 + i, 1, x, 1 + i, 7, i % 2 == 0 ? "white_wool" : "orange_wool");
        for (int i = 0; i < 3; i++) c.box(2 + i, 1 + i, 1, 6 - i, 1 + i, 1, "white_wool");
        c.lamp(4, 3, 4);
        c.bed(3, 1, 3, "orange"); c.set(5, 1, 2, "chest[facing=south]"); c.set(5, 1, 3, "crafting_table");
        c.set(4, 0, 8, "stone"); c.set(4, 1, 8, "campfire");
        return c;
    }
    private static Canvas cabin() {
        Canvas c = new Canvas(11, 12);
        c.box(1, 0, 2, 9, 0, 8, "spruce_planks"); c.box(1, 0, 9, 9, 0, 10, "spruce_planks");
        c.walls(1, 1, 2, 9, 4, 8, "spruce_log[axis=x]");
        for (int x : new int[] {1, 9}) c.box(x, 1, 3, x, 4, 7, "spruce_log[axis=z]");
        c.posts(1, 1, 2, 9, 4, 8, "stripped_spruce_log");
        c.gable(0, 1, 10, 11, 5, "dark_oak", "dark_oak_planks", "spruce_planks");
        c.posts(1, 1, 10, 9, 4, 10, "spruce_fence"); c.box(1, 5, 10, 9, 5, 10, "dark_oak_stairs[facing=north]");
        c.door(5, 1, 8, "north", "spruce");
        window(c, 3, 2, 8, 3, 3, 8); window(c, 7, 2, 8, 7, 3, 8); window(c, 1, 2, 5, 1, 3, 5); window(c, 9, 2, 5, 9, 3, 5);
        c.box(8, 1, 1, 8, 9, 1, "cobblestone"); c.set(8, 10, 1, "campfire");
        furnish(c, 2, 1, 3, 8, "red");
        c.box(4, 1, 5, 6, 1, 6, "red_carpet"); c.set(2, 1, 7, "barrel");
        c.box(2, 5, 5, 8, 5, 5, "spruce_log[axis=x]"); c.lamp(5, 4, 5); c.lamp(3, 4, 5); c.lamp(7, 4, 5);
        return c;
    }
    private static Canvas cottage() {
        Canvas c = new Canvas(11, 11);
        c.box(1, 0, 1, 9, 0, 9, "oak_planks");
        c.walls(1, 1, 1, 9, 2, 9, "cobblestone"); c.walls(1, 3, 1, 9, 4, 9, "white_terracotta");
        c.posts(1, 1, 1, 9, 4, 9, "oak_log");
        c.gableFront(0, 0, 10, 10, 5, "spruce", "spruce_planks", "white_terracotta");
        c.door(5, 1, 9, "north", "oak");
        window(c, 3, 2, 9, 3, 3, 9); window(c, 7, 2, 9, 7, 3, 9); window(c, 1, 2, 4, 1, 3, 6); window(c, 9, 2, 4, 9, 3, 6); window(c, 5, 6, 9, 5, 7, 9);
        c.box(2, 1, 0, 2, 9, 0, "bricks");
        furnish(c, 2, 1, 2, 8, "blue");
        c.box(2, 5, 5, 8, 5, 5, "oak_log[axis=x]"); c.lamp(5, 4, 5); c.lamp(3, 4, 5); c.lamp(7, 4, 5);
        flowers(c, 10, 2, 3, 7, 8);
        c.set(5, 0, 10, "gravel");
        return c;
    }
    private static Canvas igloo() {
        Canvas c = new Canvas(13, 16);
        for (int y = 0; y <= 6; y++) for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) {
            double d = Math.sqrt((x - 6) * (x - 6) + y * y + (z - 6) * (z - 6));
            if (y == 0 ? d <= 6.3 : d <= 6.3 && d > 5.2) c.set(x, y, z, y == 0 ? "snow_block" : (x + z + y) % 5 == 0 ? "packed_ice" : "snow_block");
        }
        c.box(5, 0, 12, 7, 0, 15, "snow_block"); c.box(4, 1, 11, 8, 4, 15, "snow_block"); c.clear(5, 1, 10, 7, 3, 15); c.clear(4, 1, 10, 4, 4, 10); c.clear(8, 1, 10, 8, 4, 10);
        for (int x : new int[] {4, 8}) c.set(x, 4, 15, null);
        c.box(1, 2, 6, 1, 2, 6, "ice"); c.box(11, 2, 6, 11, 2, 6, "ice");
        c.disc(6, 1, 6, 2.3, 0, "light_blue_carpet");
        c.bed(3, 1, 4, "light_blue"); c.set(5, 1, 2, "chest[facing=south]"); c.set(6, 1, 2, "furnace[facing=south]"); c.set(7, 1, 2, "crafting_table");
        c.lamp(6, 5, 6); c.lamp(6, 3, 13);
        return c;
    }
    private static Canvas desert() {
        Canvas c = new Canvas(13, 12);
        c.box(0, 0, 0, 12, 0, 11, "sand"); c.box(1, 0, 1, 11, 0, 9, "cut_sandstone");
        c.walls(1, 1, 1, 11, 4, 9, "smooth_sandstone"); c.posts(1, 1, 1, 11, 5, 9, "chiseled_sandstone");
        c.box(1, 5, 1, 11, 5, 9, "sandstone"); c.battlements(1, 1, 11, 9, 6, "sandstone_slab");
        c.walls(1, 6, 1, 6, 8, 6, "smooth_sandstone"); c.box(1, 9, 1, 6, 9, 6, "orange_terracotta"); c.box(1, 3, 9, 11, 3, 9, "blue_terracotta");
        c.door(6, 1, 9, "north", "acacia"); c.door(4, 6, 6, "north", "acacia");
        window(c, 3, 2, 9, 4, 2, 9); window(c, 8, 2, 9, 9, 2, 9); window(c, 11, 2, 4, 11, 2, 6); window(c, 1, 7, 3, 1, 7, 4);
        furnish(c, 2, 1, 2, 10, "yellow");
        c.steps(9, 1, 7, "west", 5, 1, "sandstone"); c.clear(6, 5, 7, 8, 5, 7);
        c.set(3, 6, 2, "bookshelf"); c.set(2, 6, 2, "bookshelf"); c.bed(5, 6, 3, "orange");
        c.lamp(6, 4, 4); c.lamp(3, 4, 4); c.lamp(9, 4, 4); c.lamp(4, 8, 4);
        c.box(6, 0, 10, 6, 0, 11, "smooth_sandstone");
        c.box(1, 1, 11, 1, 3, 11, "cactus"); c.set(1, 0, 11, "sand"); c.set(11, 1, 11, "dead_bush");
        return c;
    }
    private static Canvas hobbit() {
        Canvas c = new Canvas(17, 13);
        for (int x = 0; x < 17; x++) for (int z = 0; z < 11; z++) {
            double top = 7 * (1 - Math.pow(Math.abs(x - 8) / 8.7, 4) - Math.pow(Math.max(0, 7 - z) / 7.6, 4));
            if (x >= 2 && x <= 14 && z >= 2) top = Math.max(top, 5);
            for (int y = 1; y <= top; y++) c.set(x, y, z, y + 1 > top ? "grass_block" : "dirt");
        }
        c.box(2, 0, 2, 14, 0, 10, "spruce_planks"); c.clear(3, 1, 3, 13, 3, 9); c.walls(2, 1, 2, 14, 3, 10, "stripped_oak_log"); c.box(3, 4, 3, 13, 4, 9, "oak_planks");
        c.box(3, 4, 10, 13, 4, 10, "stripped_oak_log[axis=x]"); c.box(5, 1, 10, 11, 4, 10, "cobblestone");
        c.box(7, 1, 10, 9, 3, 10, "green_terracotta"); c.door(8, 1, 10, "north", "dark_oak");
        c.set(3, 2, 10, "glass_pane"); c.set(4, 2, 10, "glass_pane"); c.set(12, 2, 10, "glass_pane"); c.set(13, 2, 10, "glass_pane");
        furnish(c, 3, 1, 3, 13, "green"); c.box(6, 1, 3, 9, 2, 3, "bookshelf"); c.box(6, 1, 6, 10, 1, 7, "green_carpet");
        c.set(13, 1, 7, "barrel"); c.set(13, 2, 7, "cake"); c.lamp(5, 3, 6); c.lamp(11, 3, 6); c.lamp(8, 3, 6);
        c.box(7, 0, 11, 9, 0, 12, "gravel"); flowers(c, 11, 2, 3, 4, 5, 11, 12, 13, 14);
        c.box(5, 5, 4, 5, 9, 4, "bricks");
        return c;
    }
    private static Canvas aframe() {
        Canvas c = new Canvas(13, 13);
        c.box(1, 0, 1, 11, 0, 11, "birch_planks");
        for (int i = 0; i < 6; i++) {
            c.box(i, 1 + 2 * i, 1, i, 2 + 2 * i, 11, "dark_oak_planks"); c.box(12 - i, 1 + 2 * i, 1, 12 - i, 2 + 2 * i, 11, "dark_oak_planks");
            if (i < 6) for (int z : new int[] {2, 10}) c.box(i + 1, 1 + 2 * i, z, 11 - i, 2 + 2 * i, z, i == 5 ? "birch_planks" : "glass");
        }
        c.box(6, 13, 1, 6, 13, 11, "dark_oak_slab");
        c.box(3, 5, 3, 9, 5, 9, "birch_planks"); c.box(2, 5, 3, 2, 5, 9, "birch_planks"); c.box(10, 5, 3, 10, 5, 9, "birch_planks");
        c.box(6, 1, 10, 6, 12, 10, "stripped_dark_oak_log"); c.box(5, 1, 10, 7, 3, 10, "stripped_dark_oak_log"); c.door(6, 1, 10, "north", "dark_oak");
        c.steps(3, 1, 7, "north", 4, 1, "birch"); c.clear(3, 5, 4, 3, 5, 6); c.set(3, 5, 3, "birch_stairs[facing=north]"); c.clear(3, 5, 4, 3, 6, 5);
        c.set(10, 1, 3, "chest[facing=west]"); c.set(9, 1, 3, "crafting_table"); c.set(8, 1, 3, "furnace[facing=south]"); c.box(5, 1, 5, 8, 1, 8, "brown_carpet");
        c.bed(7, 6, 5, "brown"); c.set(8, 6, 4, "bookshelf"); c.lamp(6, 4, 6); c.lamp(9, 4, 5); c.lamp(6, 11, 6); c.set(6, 12, 6, "dark_oak_planks");
        c.box(3, 6, 8, 9, 6, 8, "birch_fence");
        return c;
    }
    private static Canvas mushroom() {
        Canvas c = new Canvas(15, 15);
        c.disc(7, 0, 7, 4.5, 0, "birch_planks"); c.tube(7, 1, 8, 7, 4.5, "mushroom_stem");
        c.disc(7, 5, 7, 3.4, 0, "birch_planks");
        double[] r = {7.3, 7.3, 6.6, 5.4, 3.6};
        for (int i = 0; i < r.length; i++) c.disc(7, 8 + i, 7, r[i], i == 4 ? 0 : i == 0 ? 6.2 : r[i + 1] - 1.2, "red_mushroom_block");
        c.disc(7, 8, 7, 6.2, 4.5, "mushroom_stem");
        int[][] spots = {{7, 14, 9}, {1, 4, 9}, {13, 5, 9}, {3, 12, 9}, {11, 12, 9}, {7, 0, 9}, {7, 7, 12}, {8, 7, 12}, {4, 6, 11}, {10, 9, 11}, {5, 11, 11}};
        for (int[] s : spots) if (c.get(s[0], s[2], s[1]) != null) c.set(s[0], s[2], s[1], "white_wool");
        c.clear(7, 1, 11, 7, 2, 11); c.door(7, 1, 11, "north", "crimson");
        c.box(3, 2, 7, 3, 3, 7, "yellow_stained_glass"); c.box(11, 2, 7, 11, 3, 7, "yellow_stained_glass"); c.box(7, 6, 11, 7, 7, 11, "yellow_stained_glass"); c.box(7, 6, 3, 7, 7, 3, "yellow_stained_glass");
        for (int y = 1; y <= 5; y++) c.set(7, y, 4, "ladder[facing=south]");
        c.set(5, 1, 5, "chest[facing=south]"); c.set(9, 1, 5, "crafting_table"); c.set(9, 1, 9, "furnace[facing=north]"); c.set(5, 1, 9, "barrel");
        c.bed(9, 6, 7, "red"); c.set(5, 6, 5, "bookshelf"); c.lamp(7, 4, 7); c.set(7, 0, 7, "shroomlight"); c.set(7, 5, 7, "shroomlight");
        c.set(2, 0, 13, "grass_block"); c.set(2, 1, 13, "red_mushroom"); c.set(12, 0, 13, "grass_block"); c.set(12, 1, 13, "brown_mushroom");
        return c;
    }
    private static Canvas farmhouse() {
        Canvas c = new Canvas(23, 16);
        c.box(1, 0, 2, 13, 0, 13, "oak_planks");
        c.walls(1, 1, 2, 13, 8, 10, "white_concrete"); c.posts(1, 1, 2, 13, 8, 10, "oak_log"); c.box(2, 5, 3, 12, 5, 9, "oak_planks"); c.walls(1, 5, 2, 13, 5, 10, "oak_log[axis=x]");
        c.gable(0, 1, 14, 11, 9, "red_nether_brick", "red_nether_bricks", "white_concrete");
        c.posts(1, 1, 13, 13, 3, 13, "oak_fence"); c.set(5, 1, 13, "oak_fence"); c.set(5, 2, 13, "oak_fence"); c.set(5, 3, 13, "oak_fence"); c.box(9, 1, 13, 9, 3, 13, "oak_fence");
        c.box(0, 4, 11, 14, 4, 14, "oak_slab");
        c.door(7, 1, 10, "north", "oak");
        for (int y : new int[] {2, 6}) { window(c, 3, y, 10, 4, y + 1, 10); window(c, 10, y, 10, 11, y + 1, 10); window(c, 1, y, 6, 1, y + 1, 7); window(c, 13, y, 6, 13, y + 1, 7); }
        window(c, 7, 6, 10, 7, 7, 10);
        furnish(c, 8, 1, 3, 12, "white"); c.steps(3, 1, 9, "north", 5, 1, "oak"); c.box(2, 1, 9, 2, 1, 9, "barrel");
        c.bed(11, 6, 4, "red"); c.bed(9, 6, 4, "white"); c.set(12, 6, 3, "chest[facing=south]"); c.box(4, 6, 5, 4, 6, 9, "oak_fence");
        c.lamp(7, 4, 6); c.lamp(10, 4, 6); c.lamp(5, 4, 4); c.lamp(7, 8, 6); c.set(7, 9, 6, "oak_planks"); c.lamp(7, 3, 12);
        // the field
        c.walls(15, 0, 3, 22, 0, 13, "oak_log[axis=x]"); c.box(16, 0, 4, 21, 0, 12, "farmland[moisture=7]"); c.box(18, 0, 4, 19, 0, 12, "water");
        c.box(16, 1, 4, 17, 1, 12, "wheat[age=7]"); c.box(20, 1, 4, 21, 1, 12, "carrots[age=7]"); c.walls(15, 1, 3, 22, 1, 13, "oak_fence"); c.set(18, 1, 13, "oak_fence_gate[facing=south]");
        return c;
    }
    private static Canvas beach() {
        Canvas c = new Canvas(15, 17);
        c.box(0, 0, 0, 14, 0, 16, "sand");
        for (int x : new int[] {1, 7, 13}) for (int z : new int[] {1, 6, 11}) c.box(x, 1, z, x, 3, z, "stripped_jungle_log");
        c.box(0, 4, 0, 14, 4, 12, "jungle_planks"); c.walls(2, 5, 1, 12, 8, 8, "cyan_terracotta"); c.box(2, 6, 1, 12, 7, 1, "white_concrete"); c.walls(2, 8, 1, 12, 8, 8, "white_concrete");
        c.posts(2, 5, 1, 12, 8, 8, "stripped_jungle_log"); c.hip(1, 0, 13, 9, 9, 3, "bamboo", "bamboo_planks");
        c.walls(0, 5, 0, 14, 5, 12, "jungle_fence"); c.clear(3, 5, 0, 11, 5, 0);
        window(c, 3, 6, 8, 5, 7, 8); window(c, 9, 6, 8, 11, 7, 8); window(c, 2, 6, 3, 2, 7, 6); window(c, 12, 6, 3, 12, 7, 6);
        c.door(7, 5, 8, "north", "jungle");
        furnish(c, 3, 5, 2, 11, "cyan"); c.box(6, 5, 4, 8, 5, 6, "light_blue_carpet"); c.box(3, 9, 4, 11, 9, 5, "bamboo_planks"); c.lamp(5, 8, 4); c.lamp(9, 8, 4);
        c.clear(7, 4, 13, 7, 4, 13); for (int i = 0; i < 4; i++) c.box(6, 4 - i, 13 + i, 8, 4 - i, 13 + i, "jungle_stairs[facing=north]"); c.clear(6, 5, 12, 8, 5, 12);
        c.set(2, 5, 10, "jungle_stairs[facing=north]"); c.set(12, 5, 10, "jungle_stairs[facing=north]"); c.set(3, 5, 10, "barrel"); c.lamp(7, 3, 7);
        return c;
    }
    private static Canvas treehouse() {
        Canvas c = new Canvas(17, 17);
        for (int y = 17; y <= 23; y++) { double r = new double[] {5, 6.8, 7.8, 7.8, 6.8, 5, 3}[y - 17]; c.disc(8, y, 8, r, 0, "oak_leaves[persistent=true]"); }
        c.box(7, 1, 7, 9, 19, 9, "oak_log"); c.posts(6, 1, 6, 10, 2, 10, "oak_wood");
        c.box(2, 10, 2, 14, 10, 14, "oak_planks"); c.walls(2, 11, 2, 14, 11, 14, "oak_fence");
        c.walls(4, 11, 4, 12, 14, 12, "spruce_planks"); c.posts(4, 11, 4, 12, 14, 12, "stripped_oak_log"); c.hip(3, 3, 13, 13, 15, 9, "dark_oak", "dark_oak_planks");
        c.box(7, 11, 7, 9, 19, 9, "oak_log");
        c.door(10, 11, 12, "north", "oak");
        window(c, 6, 12, 12, 7, 13, 12); window(c, 4, 12, 7, 4, 13, 9); window(c, 12, 12, 7, 12, 13, 9); window(c, 7, 12, 4, 9, 13, 4);
        c.bed(5, 11, 6, "lime"); c.set(6, 11, 5, "chest[facing=south]"); c.set(11, 11, 5, "crafting_table"); c.set(10, 11, 5, "furnace[facing=south]"); c.set(11, 11, 10, "bookshelf");
        c.lamp(6, 14, 11); c.lamp(11, 14, 6); c.set(6, 15, 11, "dark_oak_planks"); c.set(11, 15, 6, "dark_oak_planks");
        c.box(8, 1, 10, 8, 10, 10, null); c.set(8, 10, 10, null); for (int y = 1; y <= 10; y++) c.set(8, y, 10, "ladder[facing=south]");
        for (int[] b : new int[][] {{3, 8, 3}, {13, 8, 13}, {3, 8, 13}, {13, 8, 3}}) { c.set(b[0], 9, b[2], "oak_fence"); c.lamp(b[0], 8, b[2]); }
        for (int x : new int[] {3, 13}) c.box(x, 9, 4, x, 9, 12, "stripped_oak_log[axis=z]");
        return c;
    }
    private static Canvas brick() {
        Canvas c = new Canvas(15, 14);
        c.box(1, 0, 1, 13, 0, 11, "oak_planks"); c.walls(1, 1, 1, 13, 8, 11, "bricks"); c.posts(1, 1, 1, 13, 8, 11, "stone_bricks");
        c.box(2, 5, 2, 12, 5, 10, "oak_planks"); c.walls(1, 5, 1, 13, 5, 11, "stone_bricks"); c.gable(0, 0, 14, 12, 9, "deepslate_tile", "deepslate_tiles", "bricks");
        c.door(7, 1, 11, "north", "dark_oak"); c.box(6, 3, 12, 8, 3, 12, "stone_brick_slab"); c.box(6, 0, 12, 8, 0, 13, "stone_bricks");
        for (int y : new int[] {2, 6}) { window(c, 3, y, 11, 4, y + 1, 11); window(c, 10, y, 11, 11, y + 1, 11); window(c, 1, y, 5, 1, y + 1, 7); window(c, 13, y, 5, 13, y + 1, 7); }
        window(c, 7, 6, 11, 7, 7, 11);
        furnish(c, 8, 1, 2, 12, "red"); c.steps(2, 1, 9, "north", 5, 1, "oak"); c.box(6, 1, 6, 9, 1, 8, "red_carpet"); c.box(5, 1, 2, 6, 2, 2, "bookshelf");
        c.bed(11, 6, 3, "red"); c.bed(7, 6, 3, "blue"); c.set(12, 6, 2, "chest[facing=south]"); c.box(3, 6, 5, 3, 6, 9, "oak_fence");
        for (int x : new int[] {4, 7, 10}) { c.lamp(x, 4, 7); c.lamp(x, 8, 7); c.box(x, 9, 1, x, 9, 11, "oak_planks"); }
        c.box(11, 9, 3, 11, 15, 3, "bricks"); flowers(c, 12, 2, 3, 4, 10, 11, 12);
        return c;
    }
    private static Canvas townhouse() {
        Canvas c = new Canvas(11, 14);
        c.box(1, 0, 1, 9, 0, 11, "polished_andesite"); String[] w = {"deepslate_bricks", "red_terracotta", "red_terracotta"};
        for (int f = 0; f < 3; f++) {
            int y = 1 + 5 * f;
            c.walls(1, y, 1, 9, y + 4, 11, w[f]); c.posts(1, y, 1, 9, y + 4, 11, "polished_deepslate"); c.walls(1, y + 4, 1, 9, y + 4, 11, "polished_deepslate");
            c.box(2, y + 4, 2, 8, y + 4, 10, "dark_oak_planks");
            window(c, 3, y + 1, 11, 4, y + 2, 11); window(c, 6, y + 1, 11, 7, y + 2, 11); window(c, 4, y + 1, 1, 6, y + 2, 1);
        }
        for (int f = 0; f < 3; f++) { int y = 1 + 5 * f; if (f % 2 == 0) c.steps(2, y, 9, "north", 5, 1, "dark_oak"); else c.steps(2, y, 3, "south", 5, 1, "dark_oak"); c.lamp(5, y + 3, 6); c.lamp(8, y + 3, 3); }
        c.box(6, 2, 11, 7, 3, 11, "deepslate_bricks"); c.door(7, 1, 11, "north", "dark_oak"); c.box(6, 0, 12, 8, 0, 13, "polished_andesite"); c.box(6, 4, 12, 8, 4, 12, "dark_oak_slab");
        c.battlements(1, 1, 9, 11, 16, "polished_deepslate"); c.box(1, 16, 1, 9, 16, 1, "polished_deepslate"); c.walls(1, 16, 1, 9, 16, 11, "iron_bars"); c.posts(1, 16, 1, 9, 17, 11, "polished_deepslate");
        c.set(4, 1, 2, "crafting_table"); c.set(5, 1, 2, "furnace[facing=south]"); c.set(6, 1, 2, "chest[facing=south]"); c.box(7, 6, 2, 8, 7, 2, "bookshelf"); c.box(5, 6, 5, 7, 6, 8, "blue_carpet");
        c.bed(7, 11, 3, "blue"); c.set(8, 11, 2, "chest[facing=south]"); c.set(7, 16, 4, "oak_leaves[persistent=true]"); c.set(8, 16, 4, "oak_leaves[persistent=true]");
        return c;
    }
    private static Canvas candy() {
        Canvas c = new Canvas(15, 15);
        c.box(0, 0, 0, 14, 0, 14, "pink_concrete"); c.box(2, 0, 2, 12, 0, 11, "white_concrete");
        for (int x = 2; x <= 12; x++) for (int z = 2; z <= 11; z++) if (x == 2 || x == 12 || z == 2 || z == 11) c.box(x, 1, z, x, 5, z, (x + z) % 2 == 0 ? "pink_concrete" : "white_concrete");
        c.posts(2, 1, 2, 12, 5, 11, "red_concrete");
        String[] roof = {"brown_concrete", "magenta_concrete", "light_blue_concrete", "yellow_concrete", "lime_concrete", "red_concrete"};
        for (int i = 0; i < 6; i++) { int a = 1 + i, b = 13 - i, n = 1 + i, s = 12 - i; if (n > s) break; c.walls(a, 6 + i, n, b, 6 + i, s, roof[i]); if (i == 5) c.box(a, 6 + i, n, b, 6 + i, s, roof[i]); }
        c.door(7, 1, 11, "north", "cherry"); c.box(6, 3, 11, 8, 3, 11, "red_concrete");
        for (int x : new int[] {4, 9}) c.box(x, 2, 11, x + 1, 3, 11, "magenta_stained_glass"); c.box(2, 2, 6, 2, 3, 7, "lime_stained_glass"); c.box(12, 2, 6, 12, 3, 7, "yellow_stained_glass");
        // lollipops
        int[][] pops = {{1, 13, 0}, {13, 13, 1}};
        for (int[] p : pops) { String k = p[2] == 0 ? "lime_wool" : "red_wool"; c.box(p[0], 1, p[1], p[0], 3, p[1], "white_concrete"); c.box(p[0] - 1, 4, p[1], p[0] + 1, 6, p[1], k); c.set(p[0], 5, p[1], "white_wool"); }
        furnish(c, 3, 1, 3, 11, "pink"); c.set(6, 1, 3, "cake"); c.box(6, 1, 6, 8, 1, 8, "yellow_carpet"); c.set(11, 1, 9, "cake"); c.set(4, 0, 7, "pearlescent_froglight"); c.set(10, 0, 7, "verdant_froglight"); c.set(7, 0, 7, "ochre_froglight"); c.set(7, 0, 4, "pearlescent_froglight");
        c.clear(6, 1, 7, 8, 1, 7);
        return c;
    }
    private static Canvas haunted() {
        Canvas c = new Canvas(17, 16);
        c.box(1, 0, 1, 15, 0, 14, "podzol"); c.box(2, 0, 2, 14, 0, 11, "dark_oak_planks");
        c.walls(2, 1, 2, 14, 9, 11, "dark_oak_planks"); c.posts(2, 1, 2, 14, 9, 11, "dark_oak_log"); c.box(3, 5, 3, 13, 5, 10, "dark_oak_planks"); c.walls(2, 5, 2, 14, 5, 11, "dark_oak_log[axis=x]");
        c.gable(1, 1, 15, 12, 10, "blackstone", "blackstone", "dark_oak_planks");
        c.walls(10, 1, 9, 15, 13, 14, "gray_terracotta"); c.posts(10, 1, 9, 15, 13, 14, "dark_oak_log"); c.clear(11, 1, 10, 14, 13, 13); c.box(11, 0, 10, 14, 0, 13, "dark_oak_planks"); c.box(11, 5, 10, 14, 5, 13, "dark_oak_planks"); c.box(11, 10, 10, 14, 10, 13, "dark_oak_planks");
        c.hip(9, 8, 16, 15, 14, 9, "blackstone", "blackstone"); c.clear(11, 1, 9, 12, 3, 9); c.clear(11, 6, 9, 12, 8, 9); c.clear(11, 10, 3, 14, 16, 8);
        c.gable(1, 1, 15, 12, 10, "blackstone", "blackstone", "dark_oak_planks"); c.walls(10, 10, 9, 15, 13, 14, "gray_terracotta"); c.clear(11, 11, 10, 14, 13, 13); c.box(11, 10, 10, 14, 10, 13, "dark_oak_planks");
        c.door(6, 1, 11, "north", "dark_oak"); c.set(5, 1, 12, "jack_o_lantern[facing=south]"); c.set(7, 1, 12, "jack_o_lantern[facing=south]");
        for (int y : new int[] {2, 7}) { c.box(4, y, 11, 4, y + 1, 11, "orange_stained_glass"); c.box(8, y, 11, 8, y + 1, 11, "orange_stained_glass"); c.box(2, y, 6, 2, y + 1, 6, "orange_stained_glass"); c.box(12, y, 14, 13, y + 1, 14, "orange_stained_glass"); }
        c.box(6, 7, 11, 6, 8, 11, "orange_stained_glass"); c.box(12, 11, 14, 13, 12, 14, "orange_stained_glass");
        c.steps(3, 1, 9, "north", 5, 1, "dark_oak"); for (int y = 6; y <= 10; y++) c.set(14, y, 12, "ladder[facing=west]");
        c.set(5, 1, 3, "crafting_table"); c.set(6, 1, 3, "furnace[facing=south]"); c.set(7, 1, 3, "chest[facing=south]"); c.box(9, 1, 3, 12, 3, 3, "bookshelf"); c.set(10, 1, 6, "enchanting_table"); c.set(13, 1, 12, "cauldron");
        c.bed(9, 6, 4, "black"); c.set(10, 6, 3, "chest[facing=south]"); c.box(4, 6, 5, 4, 6, 9, "dark_oak_fence");
        for (int[] l : new int[][] {{6, 4, 7}, {9, 4, 5}, {6, 9, 7}, {9, 9, 7}, {12, 4, 12}, {12, 9, 12}}) c.set(l[0], l[1], l[2], "soul_lantern[hanging=true]");
        c.box(3, 10, 7, 13, 10, 7, "dark_oak_planks"); c.set(12, 11, 11, "soul_lantern");
        c.set(3, 5, 12, "cobweb"); c.set(9, 9, 12, "cobweb"); c.set(8, 5, 12, "cobweb");
        c.box(1, 1, 14, 9, 1, 14, "iron_bars"); c.clear(6, 1, 14, 6, 1, 14); c.box(6, 0, 12, 6, 0, 14, "cobblestone");
        return c;
    }
    private static Canvas lodge() {
        Canvas c = new Canvas(21, 18);
        c.box(1, 0, 1, 19, 0, 15, "spruce_planks"); c.walls(2, 1, 2, 18, 3, 12, "cobblestone"); c.walls(2, 4, 2, 18, 6, 12, "stripped_spruce_log[axis=x]");
        for (int x : new int[] {2, 18}) c.box(x, 4, 3, x, 6, 11, "stripped_spruce_log[axis=z]");
        for (int x : new int[] {2, 7, 13, 18}) for (int z : new int[] {2, 12}) c.box(x, 1, z, x, 6, z, "spruce_log");
        c.gable(1, 1, 19, 13, 7, "spruce", "spruce_planks", "stripped_spruce_log[axis=z]");
        c.gableFront(6, 6, 14, 15, 7, "dark_oak", "dark_oak_planks", "glass"); c.clear(8, 7, 7, 12, 9, 11); c.clear(9, 10, 8, 11, 10, 12); c.clear(8, 7, 12, 12, 9, 12);
        c.box(7, 7, 13, 13, 7, 14, null); c.box(8, 4, 12, 12, 6, 12, "glass"); c.box(8, 7, 14, 12, 7, 14, "glass"); c.posts(7, 1, 15, 13, 7, 15, "spruce_log");
        c.doubleDoor(10, 1, 12, "spruce"); window(c, 4, 2, 12, 5, 5, 12); window(c, 15, 2, 12, 16, 5, 12); window(c, 2, 2, 5, 2, 4, 9); window(c, 18, 2, 5, 18, 4, 9);
        c.walls(1, 1, 13, 19, 1, 15, "spruce_fence"); c.clear(2, 1, 13, 18, 1, 14); c.clear(9, 1, 15, 12, 1, 15);
        c.box(8, 1, 1, 12, 13, 1, "stone_bricks"); c.box(9, 1, 2, 11, 7, 2, "stone_bricks"); c.set(10, 1, 2, "campfire"); c.set(10, 2, 2, null); c.set(10, 0, 2, "netherrack");
        c.box(7, 1, 5, 13, 1, 8, "red_carpet"); c.box(8, 1, 9, 9, 1, 9, "spruce_stairs[facing=south]"); c.box(11, 1, 9, 12, 1, 9, "spruce_stairs[facing=south]");
        c.bed(3, 1, 4, "red"); c.bed(5, 1, 4, "red"); c.set(4, 1, 3, "chest[facing=south]"); c.set(17, 1, 3, "crafting_table"); c.set(16, 1, 3, "furnace[facing=south]"); c.set(15, 1, 3, "chest[facing=south]"); c.box(14, 1, 7, 16, 1, 7, "spruce_slab[type=top]");
        c.box(3, 7, 7, 17, 7, 7, "spruce_log[axis=x]"); for (int x : new int[] {4, 7, 10, 13, 16}) c.lamp(x, 6, 7);
        c.box(9, 0, 16, 12, 0, 17, "gravel");
        return c;
    }
    private static Canvas japanese() {
        Canvas c = new Canvas(19, 19);
        c.box(0, 0, 0, 18, 0, 18, "moss_block"); c.box(1, 0, 1, 17, 0, 15, "stone_bricks"); c.box(2, 1, 2, 16, 1, 14, "cherry_planks");
        c.walls(3, 2, 3, 15, 5, 13, "white_concrete"); for (int x = 3; x <= 15; x += 3) for (int z : new int[] {3, 13}) c.box(x, 2, z, x, 5, z, "stripped_dark_oak_log"); for (int z = 3; z <= 13; z += 5) for (int x : new int[] {3, 15}) c.box(x, 2, z, x, 5, z, "stripped_dark_oak_log");
        c.hip(1, 1, 17, 15, 6, 3, "dark_prismarine", "dark_oak_planks"); c.box(4, 6, 4, 14, 6, 12, "cherry_planks");
        c.box(4, 9, 4, 14, 9, 12, "dark_oak_planks"); c.walls(6, 10, 5, 12, 12, 11, "white_concrete"); c.posts(6, 10, 5, 12, 12, 11, "stripped_dark_oak_log"); c.hip(4, 3, 14, 13, 13, 9, "dark_prismarine", "dark_prismarine");
        c.box(8, 3, 13, 10, 4, 13, "stripped_dark_oak_log"); c.doubleDoor(8, 2, 13, "cherry"); c.box(10, 2, 13, 10, 4, 13, "white_concrete"); c.set(9, 1, 15, "cherry_stairs[facing=north]"); c.set(8, 1, 15, "cherry_stairs[facing=north]");
        for (int x : new int[] {4, 13}) c.box(x, 3, 13, x + 1, 4, 13, "white_stained_glass"); for (int x : new int[] {3, 15}) c.box(x, 3, 5, x, 4, 7, "white_stained_glass"); c.box(8, 11, 11, 10, 11, 11, "white_stained_glass"); c.box(8, 11, 5, 10, 11, 5, "white_stained_glass");
        c.bed(4, 2, 5, "pink"); c.set(5, 2, 4, "chest[facing=south]"); c.set(14, 2, 4, "crafting_table"); c.set(13, 2, 4, "furnace[facing=south]"); c.box(7, 2, 7, 11, 2, 10, "pink_carpet"); c.set(9, 2, 8, "bamboo_mosaic_slab");
        for (int y = 2; y <= 9; y++) c.set(11, y, 6, "ladder[facing=west]"); c.box(12, 2, 6, 12, 8, 6, "cherry_planks"); c.set(11, 10, 6, null); c.set(7, 10, 6, "bookshelf"); c.bed(8, 10, 8, "magenta");
        c.lamp(6, 5, 8); c.lamp(12, 5, 9); c.lamp(9, 12, 8); c.set(9, 13, 8, "dark_oak_planks"); c.lamp(4, 5, 14); c.lamp(14, 5, 14);
        c.box(8, 0, 16, 9, 0, 18, "gravel"); c.tree(3, 17, "cherry", 5); c.box(13, 0, 16, 16, 0, 17, "water"); c.set(14, 1, 17, "lily_pad");
        return c;
    }
    private static Canvas glass() {
        Canvas c = new Canvas(15, 15);
        c.box(1, 0, 1, 13, 0, 12, "polished_diorite");
        c.walls(1, 1, 1, 13, 9, 12, "light_blue_stained_glass"); c.posts(1, 1, 1, 13, 10, 12, "quartz_pillar"); for (int x : new int[] {5, 9}) for (int z : new int[] {1, 12}) c.box(x, 1, z, x, 9, z, "quartz_pillar");
        c.walls(1, 5, 1, 13, 5, 12, "smooth_quartz"); c.box(2, 5, 2, 12, 5, 11, "birch_planks"); c.walls(1, 10, 1, 13, 10, 12, "smooth_quartz"); c.box(2, 10, 2, 12, 10, 11, "glass"); c.walls(4, 11, 4, 10, 12, 9, "light_blue_stained_glass"); c.box(4, 13, 4, 10, 13, 9, "glass"); c.box(5, 10, 5, 9, 10, 8, null);
        c.box(6, 1, 12, 8, 3, 12, "smooth_quartz"); c.door(7, 1, 12, "north", "birch"); c.steps(2, 1, 9, "north", 5, 2, "quartz");
        furnish(c, 8, 1, 2, 12, "light_blue"); c.box(6, 1, 6, 10, 1, 9, "white_carpet"); c.bed(10, 6, 4, "white"); c.set(11, 6, 3, "chest[facing=south]"); c.box(5, 6, 2, 6, 7, 2, "bookshelf");
        for (int[] p : new int[][] {{5, 0, 4}, {10, 0, 4}, {5, 0, 10}, {10, 0, 10}, {7, 5, 7}, {11, 5, 9}, {7, 5, 3}}) c.set(p[0], p[1], p[2], "sea_lantern"); c.box(4, 6, 5, 4, 6, 9, "birch_fence");
        for (int x : new int[] {2, 3, 11, 12}) { c.set(x, 0, 13, "grass_block"); c.set(x, 1, 13, "azalea_leaves[persistent=true]"); } c.box(6, 0, 13, 8, 0, 14, "polished_diorite");
        return c;
    }
    private static Canvas modern() {
        Canvas c = new Canvas(23, 18);
        c.box(1, 0, 1, 21, 0, 15, "light_gray_concrete"); c.box(2, 0, 2, 20, 0, 11, "oak_planks");
        c.walls(2, 1, 2, 20, 4, 11, "white_concrete"); c.box(1, 5, 1, 21, 5, 13, "white_concrete"); c.box(3, 1, 11, 10, 4, 11, "gray_stained_glass"); c.box(2, 1, 5, 2, 4, 9, "gray_stained_glass");
        c.walls(8, 6, 1, 21, 9, 13, "gray_concrete"); c.box(9, 6, 13, 20, 9, 13, "light_gray_stained_glass"); c.box(21, 6, 4, 21, 9, 10, "light_gray_stained_glass"); c.box(9, 5, 2, 20, 5, 12, "oak_planks"); c.box(7, 10, 0, 22, 10, 14, "white_concrete"); c.box(8, 5, 13, 21, 5, 13, "gray_concrete");
        c.box(12, 1, 11, 12, 4, 11, "dark_oak_planks"); c.box(11, 1, 11, 13, 4, 11, "dark_oak_planks"); c.door(12, 1, 11, "north", "dark_oak"); c.walls(1, 6, 1, 8, 6, 13, "light_gray_stained_glass_pane"); c.clear(8, 6, 6, 8, 7, 6); c.door(8, 6, 6, "east", "dark_oak");
        c.box(15, 1, 11, 19, 3, 11, "iron_block"); c.box(14, 1, 3, 14, 4, 10, "white_concrete"); c.clear(14, 1, 7, 14, 2, 7);
        c.steps(9, 1, 3, "east", 5, 1, "quartz"); furnish(c, 3, 1, 3, 7, "gray"); c.box(4, 1, 6, 9, 1, 9, "light_gray_carpet"); c.box(4, 1, 8, 8, 1, 8, "quartz_stairs[facing=south]");
        c.box(15, 6, 4, 15, 9, 9, "white_concrete"); c.clear(15, 6, 7, 15, 7, 7); c.bed(18, 6, 4, "light_blue"); c.bed(19, 6, 4, "light_blue"); c.set(17, 6, 3, "chest[facing=south]"); c.box(10, 6, 10, 13, 7, 10, "bookshelf");
        for (int[] p : new int[][] {{5, 5, 7}, {11, 5, 9}, {17, 5, 6}, {11, 10, 6}, {18, 10, 7}, {4, 5, 12}, {18, 5, 13}, {12, 10, 11}}) c.set(p[0], p[1], p[2], "sea_lantern");
        c.box(14, 0, 14, 20, 0, 17, "gray_concrete"); c.box(11, 0, 12, 13, 0, 17, "smooth_stone"); c.walls(2, 0, 14, 9, 0, 16, "grass_block"); c.box(2, 0, 14, 9, 0, 16, "grass_block"); for (int x = 2; x <= 9; x++) c.set(x, 1, 16, "oak_leaves[persistent=true]");
        return c;
    }
    private static Canvas villa() {
        Canvas c = new Canvas(29, 27);
        c.box(0, 0, 0, 28, 0, 26, "smooth_sandstone"); c.box(2, 0, 2, 26, 0, 12, "polished_diorite");
        c.walls(2, 1, 2, 26, 5, 12, "smooth_quartz"); c.walls(2, 6, 2, 26, 6, 12, "quartz_bricks"); c.box(3, 6, 3, 25, 6, 11, "birch_planks"); c.walls(7, 7, 2, 21, 11, 12, "smooth_quartz"); c.posts(7, 7, 2, 21, 11, 12, "quartz_pillar");
        c.box(7, 1, 13, 21, 5, 15, null); for (int x = 7; x <= 21; x += 7) c.box(x, 1, 15, x, 5, 15, "quartz_pillar"); c.box(6, 6, 13, 22, 6, 16, "quartz_bricks"); c.walls(6, 7, 13, 22, 7, 16, "birch_fence"); c.clear(7, 7, 13, 21, 7, 13);
        c.hip(6, 1, 22, 13, 12, 5, "brick", "bricks"); for (int s : new int[] {1, 21}) { c.hip(s, 1, s + 6, 13, 7, 2, "brick", "bricks"); } c.walls(7, 7, 2, 21, 11, 12, "smooth_quartz"); c.clear(8, 7, 3, 20, 11, 11); c.box(7, 6, 1, 7, 6, 1, null);
        for (int x : new int[] {4, 9, 17, 23}) window(c, x, 2, 12, x + 1, 4, 12); for (int x : new int[] {9, 17}) window(c, x, 8, 12, x + 1, 10, 12); window(c, 2, 2, 6, 2, 4, 8); window(c, 26, 2, 6, 26, 4, 8); window(c, 12, 8, 2, 16, 10, 2);
        c.doubleDoor(13, 1, 12, "birch"); c.doubleDoor(13, 7, 12, "birch"); c.steps(9, 1, 4, "east", 6, 2, "quartz");
        c.box(6, 1, 3, 6, 5, 11, "smooth_quartz"); c.clear(6, 1, 8, 6, 3, 8); c.box(22, 1, 3, 22, 5, 11, "smooth_quartz"); c.clear(22, 1, 8, 22, 3, 8);
        c.set(25, 1, 3, "crafting_table"); c.set(24, 1, 3, "furnace[facing=south]"); c.set(23, 1, 3, "smoker[facing=south]"); c.box(24, 1, 7, 24, 1, 9, "quartz_slab[type=top]"); c.bed(3, 1, 4, "yellow"); c.set(4, 1, 3, "chest[facing=south]"); c.box(12, 1, 8, 16, 1, 10, "yellow_carpet");
        c.bed(18, 7, 4, "white"); c.bed(19, 7, 4, "white"); c.set(17, 7, 3, "chest[facing=south]"); c.set(20, 7, 3, "bookshelf"); c.box(9, 7, 6, 14, 7, 6, "birch_fence");
        for (int x : new int[] {4, 9, 14, 19, 24}) { c.set(x, 6, 8, "sea_lantern"); c.set(x, 0, 6, "sea_lantern"); } c.set(11, 6, 15, "sea_lantern"); c.set(17, 6, 15, "sea_lantern"); c.box(8, 12, 7, 20, 12, 7, "birch_planks"); c.lamp(11, 11, 7); c.lamp(17, 11, 7); c.lamp(14, 11, 7);
        // the pool
        c.box(6, -2, 18, 22, -2, 25, "light_blue_concrete"); c.walls(6, -1, 18, 22, 0, 25, "quartz_bricks"); c.box(7, -1, 19, 21, 0, 24, "water"); c.set(14, -2, 21, "sea_lantern"); c.set(9, -2, 21, "sea_lantern"); c.set(19, -2, 21, "sea_lantern");
        for (int z = 19; z <= 24; z += 2) { c.set(3, 1, z, "birch_stairs[facing=west]"); c.set(25, 1, z, "birch_stairs[facing=east]"); }
        for (int x : new int[] {1, 27}) for (int z : new int[] {15, 25}) { c.set(x, 0, z, "grass_block"); c.box(x, 1, z, x, 3, z, "azalea_leaves[persistent=true]"); }
        return c;
    }

    // ---- forts, mansions and other big things ----

    private static Canvas watchtower() {
        Canvas c = new Canvas(9, 9);
        c.box(1, 0, 1, 7, 0, 7, "cobblestone"); c.posts(2, 1, 2, 6, 14, 6, "spruce_log");
        for (int y : new int[] {4, 8}) c.walls(2, y, 2, 6, y, 6, "spruce_planks");
        c.box(1, 11, 1, 7, 11, 7, "spruce_planks"); c.walls(1, 12, 1, 7, 12, 7, "spruce_fence"); c.posts(1, 12, 1, 7, 14, 7, "spruce_log"); c.clear(2, 12, 2, 6, 14, 6); c.hip(0, 0, 8, 8, 15, 9, "dark_oak", "dark_oak_planks");
        c.box(4, 1, 2, 4, 11, 2, "spruce_planks"); for (int y = 1; y <= 11; y++) c.set(4, y, 3, "ladder[facing=south]"); c.set(4, 16, 4, "dark_oak_planks"); c.lamp(4, 15, 4); c.set(6, 12, 6, "chest[facing=west]"); c.set(4, 0, 5, "glowstone");
        return c;
    }
    private static Canvas lake() {
        Canvas c = new Canvas(65, 65);
        for (int x = 0; x < 65; x++) for (int z = 0; z < 65; z++) {
            double d = Math.hypot(x - 32, z - 32) + 1.6 * Math.sin(Math.atan2(z - 32, x - 32) * 5);
            if (d < 27.5) { c.set(x, -2, z, d < 24 ? "clay" : "sand"); c.set(x, -1, z, d < 26 ? "water" : "sand"); c.set(x, 0, z, "water"); }
            else if (d < 30.5) c.set(x, 0, z, "sand");
        }
        c.disc(20, -1, 24, 3.4, 0, "sand"); c.disc(20, 0, 24, 2.9, 0, "sand"); c.disc(20, 0, 24, 1.9, 0, "grass_block"); c.tree(20, 24, "jungle", 5);
        c.box(30, 0, 48, 34, 0, 64, "oak_planks"); for (int z = 48; z <= 64; z += 4) for (int x : new int[] {30, 34}) { c.box(x, -1, z, x, 1, z, "oak_log"); c.set(x, 2, z, "lantern"); }
        for (int[] b : new int[][] {{44, 20}, {48, 32}, {40, 42}, {24, 44}, {14, 34}, {32, 14}}) { c.set(b[0], 0, b[1], "orange_concrete"); c.set(b[0], 1, b[1], "white_concrete"); c.set(b[0], 2, b[1], "lantern"); }
        return c;
    }
    private static Canvas barn() {
        Canvas c = new Canvas(21, 25);
        c.box(1, 0, 1, 19, 0, 23, "coarse_dirt"); c.walls(2, 1, 2, 18, 6, 22, "red_concrete"); for (int x : new int[] {2, 6, 14, 18}) for (int z : new int[] {2, 22}) c.box(x, 1, z, x, 6, z, "white_concrete"); for (int z = 2; z <= 22; z += 5) for (int x : new int[] {2, 18}) c.box(x, 1, z, x, 6, z, "white_concrete");
        c.walls(2, 6, 2, 18, 6, 22, "white_concrete"); c.gableFront(1, 1, 19, 23, 7, "deepslate_tile", "deepslate_tiles", "red_concrete");
        c.clear(8, 1, 22, 12, 4, 22); c.box(7, 1, 22, 7, 5, 22, "white_concrete"); c.box(13, 1, 22, 13, 5, 22, "white_concrete"); c.box(7, 5, 22, 13, 5, 22, "white_concrete"); c.box(9, 9, 22, 11, 11, 22, "white_concrete"); c.box(10, 9, 22, 10, 10, 22, "glass");
        for (int z = 4; z <= 18; z += 5) for (int s : new int[] {0, 1}) { int a = s == 0 ? 3 : 14, b = s == 0 ? 6 : 17; c.box(a, 1, z + 3, b, 1, z + 3, "oak_fence"); int g = s == 0 ? 7 : 13; c.box(g, 1, z - 1, g, 1, z + 3, "oak_fence"); c.set(g, 1, z + 1, "oak_fence_gate[facing=" + (s == 0 ? "east" : "west") + "]"); c.box(a, 0, z - 1, b, 0, z + 2, "grass_block"); c.set(s == 0 ? 3 : 17, 1, z, "hay_block"); c.set(s == 0 ? 2 : 18, 3, z + 1, "glass"); }
        c.box(3, 7, 3, 17, 7, 9, "oak_planks"); c.box(3, 8, 9, 17, 8, 9, "oak_fence"); for (int y = 1; y <= 7; y++) c.set(10, y, 3, "ladder[facing=south]"); c.box(4, 8, 4, 6, 9, 6, "hay_block"); c.box(13, 8, 4, 15, 8, 7, "hay_block"); c.set(14, 9, 5, "hay_block"); c.set(9, 8, 9, "oak_fence");
        for (int z : new int[] {6, 12, 18}) { if (z > 9) c.box(3, 7, z, 17, 7, z, "oak_log[axis=x]"); c.lamp(10, 6, z); c.lamp(5, 6, z); c.lamp(15, 6, z); }
        return c;
    }
    private static Canvas windmill() {
        Canvas c = new Canvas(23, 17);
        int cx = 11, cz = 7;
        for (int y = 0; y <= 16; y++) { double r = 5.5 - y * 0.13; String b = y <= 3 ? "cobblestone" : "white_concrete"; if (y == 0 || y == 6 || y == 11) c.disc(cx, y, cz, r, 0, y == 0 ? "cobblestone" : "spruce_planks"); if (y > 0) c.disc(cx, y, cz, r, r - 1.2, b); }
        c.disc(cx, 17, cz, 4.4, 0, "spruce_planks"); for (int i = 0; i < 5; i++) c.disc(cx, 17 + i, cz, 4.6 - i, i == 4 ? 0 : 3.2 - i, "dark_oak_planks"); c.set(cx, 21, cz, "dark_oak_planks");
        for (int y = 1; y <= 2; y++) for (int z = 11; z <= 13; z++) c.set(cx, y, z > 12 ? 12 : z, null); c.door(cx, 1, 12, "north", "spruce"); c.set(cx, 3, 12, "cobblestone");
        for (int y : new int[] {8, 13}) for (int x : new int[] {-1, 1}) for (int k = 6; k >= 2; k--) if (c.get(cx + x * k, y, cz) != null) { c.set(cx + x * k, y, cz, "glass"); break; }
        for (int y = 1; y <= 11; y++) { c.set(cx, y, cz - 4 + (y > 7 ? 1 : 0), "white_concrete"); c.set(cx, y, cz - 3 + (y > 7 ? 1 : 0), "ladder[facing=south]"); }
        c.set(cx, 11, cz - 3, "white_concrete"); c.set(cx, 7, cz - 2, "ladder[facing=south]"); c.set(cx, 7, cz - 3, "white_concrete"); c.set(cx, 6, cz - 2, "ladder[facing=south]"); c.set(cx, 6, cz - 3, "white_concrete"); for (int y = 1; y <= 5; y++) { c.set(cx, y, cz - 2, "ladder[facing=south]"); c.set(cx, y, cz - 3, "white_concrete"); }
        c.box(cx, 14, 12, cx, 14, 14, "spruce_log[axis=z]"); int hy = 14, hz = 14;
        for (int k = 1; k <= 10; k++) { c.set(cx + k, hy, hz, "spruce_log[axis=x]"); c.set(cx - k, hy, hz, "spruce_log[axis=x]"); c.set(cx, hy + k, hz, "spruce_log"); c.set(cx, hy - k, hz, "spruce_log");
            if (k > 2) for (int j = 1; j <= 2; j++) { c.set(cx + k, hy + j, hz, "white_wool"); c.set(cx - k, hy - j, hz, "white_wool"); c.set(cx - j, hy + k, hz, "white_wool"); c.set(cx + j, hy - k, hz, "white_wool"); } }
        c.clear(cx + 1, 1, hz, cx + 2, 3, hz); c.set(8, 1, 7, "hay_block"); c.set(8, 1, 8, "hay_block"); c.set(14, 1, 7, "chest[facing=west]"); c.set(14, 1, 8, "crafting_table"); c.lamp(9, 5, 9); c.lamp(13, 5, 9); c.lamp(13, 10, 8); c.lamp(cx, 16, cz); c.bed(9, 7, 8, "yellow"); c.box(10, 12, 9, 12, 12, 9, "barrel");
        return c;
    }
    private static Canvas woodFort() {
        Canvas c = new Canvas(33, 33);
        c.box(1, 0, 1, 31, 0, 31, "coarse_dirt"); c.box(15, 0, 1, 17, 0, 32, "gravel");
        for (int i = 1; i <= 31; i++) for (int[] p : new int[][] {{i, 1}, {i, 31}, {1, i}, {31, i}}) c.box(p[0], 1, p[1], p[0], i % 2 == 0 ? 6 : 5, p[1], "oak_log");
        for (int[] r : new int[][] {{2, 2, 30, 3}, {2, 29, 30, 30}, {2, 2, 3, 30}, {29, 2, 30, 30}}) c.box(r[0], 4, r[1], r[2], 4, r[3], "spruce_planks");
        for (int x : new int[] {1, 25}) for (int z : new int[] {1, 25}) { int a = x, b = x + 6, n = z, s = z + 6; c.posts(a, 1, n, b, 11, s, "spruce_log"); c.box(a, 8, n, b, 8, s, "spruce_planks"); c.walls(a, 9, n, b, 9, s, "spruce_fence"); c.posts(a, 9, n, b, 11, s, "spruce_log"); c.clear(a + 1, 4, n + 1, b - 1, 7, s - 1); c.box(a + 1, 4, n + 1, b - 1, 4, s - 1, "spruce_planks"); c.hip(a - 1, n - 1, b + 1, s + 1, 12, 9, "dark_oak", "dark_oak_planks");
            int lx = x == 1 ? b - 1 : a + 1, lz = n + 3; c.box(lx + (x == 1 ? 1 : -1), 1, lz, lx + (x == 1 ? 1 : -1), 8, lz, "spruce_planks"); for (int y = 1; y <= 8; y++) c.set(lx, y, lz, "ladder[facing=" + (x == 1 ? "west" : "east") + "]"); c.set(a + 3, 13, n + 3, "dark_oak_planks"); c.lamp(a + 3, 12, n + 3); c.lamp(a + 3, 3, n + 3); }
        c.clear(15, 1, 31, 17, 3, 31); c.box(14, 1, 31, 14, 7, 31, "dark_oak_log"); c.box(18, 1, 31, 18, 7, 31, "dark_oak_log"); c.box(14, 7, 31, 18, 7, 31, "dark_oak_log[axis=x]"); c.box(15, 4, 31, 17, 6, 31, "dark_oak_planks"); c.lamp(16, 3, 31);
        // barracks
        c.box(10, 0, 6, 22, 0, 13, "spruce_planks"); c.walls(10, 1, 6, 22, 4, 13, "stripped_spruce_log"); c.gable(9, 5, 23, 14, 5, "spruce", "spruce_planks", "spruce_planks"); c.doubleDoor(16, 1, 13, "spruce"); window(c, 12, 2, 13, 13, 3, 13); window(c, 19, 2, 13, 20, 3, 13);
        for (int x : new int[] {11, 13, 19, 21}) { c.bed(x, 1, 8, "red"); c.set(x + (x < 16 ? 1 : -1), 1, 7, "chest[facing=south]"); } c.set(15, 1, 7, "crafting_table"); c.set(16, 1, 7, "furnace[facing=south]"); c.set(17, 1, 7, "anvil"); c.box(11, 5, 10, 21, 5, 10, "spruce_log[axis=x]"); c.lamp(13, 4, 10); c.lamp(19, 4, 10); c.lamp(16, 4, 10);
        c.set(16, 0, 20, "netherrack"); c.set(16, 1, 20, "campfire"); for (int[] t : new int[][] {{14, 20, 0}, {18, 20, 1}}) c.set(t[0], 1, t[1], "oak_log[axis=z]"); for (int z : new int[] {19, 22}) { c.set(10, 1, z, "hay_block"); c.set(10, 2, z, "target"); }
        return c;
    }
    private static Canvas lighthouse() {
        Canvas c = new Canvas(15, 15);
        c.disc(7, 0, 7, 7.2, 0, "stone_bricks");
        for (int y = 1; y <= 28; y++) { double r = 5.3 - y * 0.07; c.disc(7, y, 7, r, r - 1.2, (y - 1) / 5 % 2 == 0 ? "red_concrete" : "white_concrete"); }
        c.disc(7, 29, 7, 5, 0, "polished_blackstone"); c.disc(7, 30, 7, 5, 4, "iron_bars"); for (int y = 30; y <= 33; y++) { c.disc(7, y, 7, 2.9, 1.9, "glass"); c.set(7, y, 7, "sea_lantern"); } c.box(6, 31, 6, 8, 32, 8, "sea_lantern");
        for (int i = 0; i < 4; i++) c.disc(7, 34 + i, 7, 3.6 - i, 0, "red_concrete"); c.box(7, 38, 7, 7, 39, 7, "lightning_rod");
        // a central pole with a ladder all the way up
        c.box(7, 1, 7, 7, 28, 7, "stone_bricks"); for (int y = 1; y <= 29; y++) c.set(7, y, 8, "ladder[facing=south]"); c.clear(7, 30, 8, 7, 33, 9); c.set(7, 30, 9, null); c.set(7, 31, 9, null); c.box(7, 30, 7, 7, 30, 7, "sea_lantern");
        for (int y = 1; y <= 2; y++) for (int z = 11; z <= 13; z++) c.set(7, y, z, null); c.door(7, 1, 12, "north", "dark_oak"); for (int y = 6; y <= 26; y += 5) { for (int x : new int[] {1, 2, 3}) if (c.get(x, y, 7) != null) c.set(x, y, 7, "glass"); c.set(6, y, 7, "sea_lantern"); c.set(8, y, 7, "sea_lantern"); }
        c.set(5, 1, 5, "chest[facing=south]"); c.set(9, 1, 5, "crafting_table");
        return c;
    }
    private static Canvas ocean() {
        Canvas c = new Canvas(49, 57);
        int h = 16;
        c.box(0, 0, 0, 48, 0, 48, "prismarine_bricks"); c.walls(0, 1, 0, 48, h, 48, "glass"); c.box(1, 1, 1, 47, 1, 47, "sand");
        for (int i = 0; i <= 48; i += 8) for (int[] p : new int[][] {{i, 0}, {i, 48}, {0, i}, {48, i}}) c.box(p[0], 1, p[1], p[0], h, p[1], "dark_prismarine"); c.walls(0, h, 0, 48, h, 48, "dark_prismarine"); c.walls(0, 1, 0, 48, 1, 48, "dark_prismarine");
        c.box(1, 2, 1, 47, h - 1, 47, "water");
        Random r = new Random(7); String[] coral = {"tube", "brain", "bubble", "fire", "horn"};
        for (int i = 0; i < 26; i++) { int x = 4 + r.nextInt(40), z = 4 + r.nextInt(40), t = 2 + r.nextInt(4); String k = coral[r.nextInt(5)]; for (int y = 2; y <= t; y++) c.disc(x, y, z, (t - y) * 0.7 + 0.5, 0, k + "_coral_block"); c.set(x, t + 1, z, k + "_coral[waterlogged=true]"); }
        for (int i = 0; i < 40; i++) { int x = 2 + r.nextInt(45), z = 2 + r.nextInt(45); if ("water".equals(c.get(x, 2, z))) c.set(x, 2, z, "sea_pickle[pickles=4,waterlogged=true]"); } for (int x = 6; x <= 42; x += 9) for (int z = 6; z <= 42; z += 9) c.set(x, 1, z, "sea_lantern");
        // sunken ruin to drive through
        for (int x : new int[] {19, 29}) c.box(x, 2, 22, x, 10, 24, "mossy_stone_bricks"); c.box(19, 10, 22, 29, 11, 24, "mossy_stone_bricks"); c.set(24, 2, 40, "gold_block"); c.set(24, 3, 40, "gold_block"); c.set(24, 2, 30, "chest[facing=south,waterlogged=true]");
        // stairs and dock at the front
        c.box(20, h, 43, 28, h, 48, "oak_planks"); c.box(17, h, 49, 31, h, 51, "oak_planks"); for (int x : new int[] {17, 31}) c.box(x, 0, 51, x, h - 1, 51, "oak_log");
        for (int y = 1; y <= h; y++) c.set(24, y, 49, "ladder[facing=south]"); c.walls(17, h + 1, 49, 31, h + 1, 51, "oak_fence"); c.clear(20, h + 1, 49, 28, h + 1, 49); c.box(17, h + 1, 49, 19, h + 1, 49, "oak_fence"); for (int x : new int[] {17, 31}) c.set(x, h + 2, 51, "lantern"); c.box(23, 0, 50, 25, 0, 56, "prismarine_bricks"); c.set(24, h, 50, "oak_planks");
        return c;
    }
    private static void tower(Canvas c, int x, int z, int w, int h, String wall, String trim, boolean pointy, String roof, String ladderSide) {
        int b = x + w - 1, s = z + w - 1, mx = x + w / 2, mz = z + w / 2;
        c.box(x, 0, z, b, 0, s, trim); c.clear(x + 1, 1, z + 1, b - 1, h - 1, s - 1); c.walls(x, 1, z, b, h, s, wall); c.posts(x, 1, z, b, h, s, trim); c.box(x, h, z, b, h, s, trim);
        for (int y = 6; y < h - 2; y += 6) c.box(x + 1, y, z + 1, b - 1, y, s - 1, "spruce_planks");
        int lx = ladderSide.equals("west") ? b - 1 : x + 1; for (int y = 1; y <= h; y++) c.set(lx, y, mz, "ladder[facing=" + ladderSide + "]");
        for (int y = 3; y < h - 2; y += 6) { for (int zz : new int[] {z, s}) c.box(mx, y, zz, mx, y + 1, zz, "iron_bars"); c.lamp(mx, Math.min(y + 2, h - 1), mz); }
        if (h % 6 != 0) { c.set(mx, h - 1, mz, "lantern[hanging=true]"); }
        if (pointy) { c.posts(x, h + 1, z, b, h + 3, s, trim); c.walls(x, h + 1, z, b, h + 1, s, wall); c.hip(x, z, b, s, h + 4, 20, roof, roof.equals("dark_prismarine") ? roof : roof + "s"); }
        else { c.battlements(x, z, b, s, h + 2, wall); c.walls(x, h + 1, z, b, h + 1, s, wall); }
    }
    private static Canvas stoneFort() {
        Canvas c = new Canvas(43, 43);
        c.box(1, 0, 1, 41, 0, 41, "stone"); c.box(8, 0, 8, 34, 0, 41, "gravel"); c.walls(3, 1, 3, 39, 8, 39, "stone_bricks"); c.walls(4, 1, 4, 38, 7, 38, "stone_bricks"); c.walls(4, 8, 4, 38, 8, 38, "stone_brick_slab[type=double]"); c.walls(5, 7, 5, 37, 7, 37, "smooth_stone"); c.clear(5, 8, 5, 37, 8, 37); c.walls(4, 8, 4, 38, 8, 38, null); c.walls(5, 8, 5, 37, 8, 37, null); c.battlements(3, 3, 39, 39, 9, "stone_bricks");
        for (int x : new int[] {1, 35}) for (int z : new int[] {1, 35}) tower(c, x, z, 7, 14, "stone_bricks", "polished_andesite", false, "", x == 1 ? "west" : "east");
        for (int x : new int[] {1, 35}) for (int z : new int[] {1, 35}) { int dx = x == 1 ? 7 : 35, dz = z == 1 ? 4 : 38; c.clear(dx, 8, dz, dx, 9, dz); c.set(dx, 7, dz, "smooth_stone"); c.box(x + 1, 7, z + 1, x + 5, 7, z + 5, "spruce_planks"); c.set(x == 1 ? 6 : 36, 7, z + 3, "ladder[facing=" + (x == 1 ? "west" : "east") + "]"); c.box(x + 1, 6, z + 1, x + 5, 6, z + 5, null); c.set(x == 1 ? 6 : 36, 6, z + 3, "ladder[facing=" + (x == 1 ? "west" : "east") + "]"); int gz = z == 1 ? 7 : 35, gx = x == 1 ? 5 : 37; c.clear(gx, 1, gz, gx, 2, gz); c.lamp(x + 3, 6, z + 3); }
        // gate
        c.box(18, 1, 36, 24, 12, 41, "stone_bricks"); c.clear(20, 1, 36, 22, 4, 41); c.box(20, 5, 41, 22, 5, 41, "iron_bars"); c.battlements(18, 36, 24, 41, 13, "stone_bricks"); c.clear(18, 8, 37, 24, 10, 39); c.box(17, 1, 41, 17, 0, 41, null); c.lamp(21, 4, 38); c.set(21, 5, 38, "stone_bricks"); c.set(19, 6, 41, "red_wool"); c.set(23, 6, 41, "red_wool"); c.box(19, 7, 41, 19, 9, 41, "red_wool"); c.box(23, 7, 41, 23, 9, 41, "red_wool");
        // keep
        c.box(13, 0, 9, 29, 0, 21, "spruce_planks"); c.walls(13, 1, 9, 29, 12, 21, "deepslate_bricks"); c.posts(13, 1, 9, 29, 13, 21, "polished_deepslate"); c.box(14, 6, 10, 28, 6, 20, "spruce_planks"); c.box(13, 12, 9, 29, 12, 21, "polished_deepslate"); c.battlements(13, 9, 29, 21, 14, "deepslate_bricks"); c.walls(13, 13, 9, 29, 13, 21, "deepslate_bricks");
        c.clear(20, 1, 21, 22, 3, 21); c.box(20, 3, 21, 22, 3, 21, "deepslate_bricks"); c.box(20, 1, 21, 20, 2, 21, "deepslate_bricks"); c.doubleDoor(21, 1, 21, "dark_oak"); for (int x : new int[] {16, 26}) for (int y : new int[] {3, 8}) for (int z : new int[] {9, 21}) c.box(x, y, z, x, y + 1, z, "iron_bars");
        c.steps(14, 1, 18, "north", 6, 1, "spruce"); for (int y = 7; y <= 12; y++) c.set(28, y, 15, "ladder[facing=west]");
        for (int x = 17; x <= 27; x += 2) { c.bed(x, 7, 11, "red"); } c.box(17, 1, 10, 25, 1, 10, "barrel"); c.set(20, 1, 10, "anvil"); c.set(21, 1, 10, "smithing_table"); c.set(22, 1, 10, "crafting_table"); c.set(23, 1, 10, "blast_furnace[facing=south]"); c.set(27, 1, 10, "chest[facing=south]"); c.box(19, 1, 14, 24, 1, 16, "red_carpet");
        for (int x : new int[] {17, 21, 25}) { c.lamp(x, 5, 15); c.lamp(x, 11, 15); } for (int x : new int[] {10, 32}) for (int z : new int[] {14, 28}) { c.set(x, 1, z, "stone_brick_wall"); c.set(x, 2, z, "lantern"); } c.set(12, 1, 30, "target"); c.set(12, 2, 30, "target"); c.set(30, 1, 30, "target"); c.set(30, 2, 30, "target");
        // steps up to the wall walk
        c.steps(6, 1, 20, "north", 7, 1, "stone_brick"); c.clear(5, 8, 13, 6, 9, 14); c.box(6, 7, 13, 6, 7, 13, "smooth_stone"); return c;
    }
    private static Canvas pyramid() {
        Canvas c = new Canvas(41, 41);
        for (int y = 0; y <= 20; y++) { c.walls(y, y + 1, y, 40 - y, y + 1, 40 - y, y % 5 == 4 ? "chiseled_sandstone" : "smooth_sandstone"); if (y < 20) c.walls(y + 1, y + 1, y + 1, 39 - y, y + 1, 39 - y, "sandstone"); }
        c.box(0, 0, 0, 40, 0, 40, "cut_sandstone"); c.set(20, 21, 20, "gold_block"); c.walls(19, 20, 19, 21, 20, 21, "gold_block");
        c.box(17, 1, 30, 23, 6, 40, "smooth_sandstone"); c.clear(19, 1, 30, 21, 4, 40); c.box(18, 5, 40, 22, 5, 40, "gold_block"); c.box(17, 7, 34, 23, 7, 40, "sandstone"); for (int x : new int[] {16, 24}) { c.box(x, 1, 40, x, 8, 40, "chiseled_sandstone"); c.set(x, 9, 40, "gold_block"); }
        c.clear(18, 1, 28, 22, 4, 31); c.box(17, 1, 30, 17, 5, 38, "smooth_sandstone"); c.box(23, 1, 30, 23, 5, 38, "smooth_sandstone"); c.box(18, 1, 32, 18, 5, 38, "smooth_sandstone"); c.box(22, 1, 32, 22, 5, 38, "smooth_sandstone");
        for (int x : new int[] {11, 16, 24, 29}) for (int z : new int[] {12, 20, 28}) if (c.get(x, 7, z) == null) { c.box(x, 1, z, x, 7, z, "cut_sandstone"); c.set(x, 4, z, "glowstone"); }
        c.box(9, 0, 9, 31, 0, 31, "orange_terracotta"); c.box(19, 0, 12, 21, 0, 40, "blue_terracotta"); c.box(17, 1, 9, 23, 1, 13, "cut_sandstone"); c.box(19, 1, 14, 21, 1, 14, "sandstone_stairs[facing=north]"); c.box(18, 2, 9, 22, 3, 9, "gold_block"); c.set(20, 2, 10, "gold_block"); c.set(20, 3, 10, "gold_block"); c.set(19, 2, 11, "chest[facing=south]"); c.set(21, 2, 11, "chest[facing=south]"); c.set(20, 2, 11, "lantern"); c.bed(12, 1, 11, "orange"); c.set(13, 1, 10, "crafting_table");
        for (int[] p : new int[][] {{12, 16}, {28, 16}, {12, 25}, {28, 25}, {20, 25}, {20, 18}}) c.set(p[0], 0, p[1], "sea_lantern"); c.set(20, 2, 36, null);
        return c;
    }
    private static Canvas airport() {
        Canvas c = new Canvas(45, 101);
        c.box(1, 0, 0, 15, 0, 100, "black_concrete"); c.box(1, 0, 0, 1, 0, 100, "white_concrete"); c.box(15, 0, 0, 15, 0, 100, "white_concrete"); for (int z = 8; z < 94; z += 8) c.box(8, 0, z, 8, 0, z + 4, "white_concrete"); for (int x = 3; x <= 13; x += 2) { c.box(x, 0, 1, x, 0, 5, "white_concrete"); c.box(x, 0, 95, x, 0, 99, "white_concrete"); }
        for (int z = 0; z <= 100; z += 10) { c.set(1, 0, z, "sea_lantern"); c.set(15, 0, z, "sea_lantern"); }
        c.box(16, 0, 30, 43, 0, 100, "light_gray_concrete"); c.box(16, 0, 60, 26, 0, 60, "yellow_concrete");
        // hangar
        c.walls(20, 1, 32, 43, 8, 56, "light_gray_concrete"); c.box(20, 1, 33, 20, 7, 55, null); for (int i = 0; i < 12; i++) { int y = 9 + Math.min(5, i < 6 ? (i + 1) / 1 - 1 : 5); int n = 32 + i, s = 56 - i; int yy = 8 + (int) Math.round(6 * Math.sin((i + 1) / 13.0 * Math.PI / 2)); c.box(20, yy, n, 43, yy, n, "iron_block"); c.box(20, yy, s, 43, yy, s, "iron_block"); if (yy > 9) c.box(43, 9, n, 43, yy - 1, n, "light_gray_concrete"); if (yy > 9) c.box(43, 9, s, 43, yy - 1, s, "light_gray_concrete"); if (i > 0 && yy > 9) { int before = 8 + (int) Math.round(6 * Math.sin(i / 13.0 * Math.PI / 2)); for (int y2 = before; y2 < yy; y2++) { c.box(20, y2, n, 43, y2, n, "iron_block"); c.box(20, y2, s, 43, y2, s, "iron_block"); } } }
        c.box(20, 14, 44, 43, 14, 44, "iron_block"); for (int x = 24; x <= 40; x += 8) for (int z : new int[] {38, 50}) c.set(x, 0, z, "sea_lantern"); for (int x = 24; x <= 40; x += 8) { c.set(x, 14, 44, "sea_lantern"); } c.set(42, 1, 34, "chest[facing=west]"); c.set(42, 1, 35, "crafting_table"); c.set(42, 1, 36, "anvil");
        // control tower
        c.walls(34, 1, 62, 40, 18, 68, "white_concrete"); c.box(34, 0, 62, 40, 0, 68, "stone"); c.box(32, 18, 60, 42, 18, 70, "gray_concrete"); c.walls(32, 19, 60, 42, 21, 70, "light_blue_stained_glass"); c.posts(32, 19, 60, 42, 21, 70, "gray_concrete"); c.box(32, 22, 60, 42, 22, 70, "gray_concrete"); c.box(37, 23, 65, 37, 26, 65, "iron_bars"); c.set(37, 27, 65, "redstone_lamp"); for (int y = 1; y <= 18; y++) c.set(37, y, 63, "ladder[facing=south]"); c.door(37, 1, 68, "north", "spruce"); c.set(35, 22, 63, "sea_lantern"); c.set(39, 22, 67, "sea_lantern"); for (int y = 4; y <= 16; y += 4) c.set(37, y, 68, "sea_lantern"); c.box(34, 19, 61, 40, 19, 61, "quartz_slab"); c.clear(37, 19, 63, 37, 20, 63);
        // helipad
        c.disc(32, 0, 86, 9.4, 0, "gray_concrete"); c.disc(32, 0, 86, 9.4, 8.3, "yellow_concrete"); c.box(29, 0, 82, 29, 0, 90, "white_concrete"); c.box(35, 0, 82, 35, 0, 90, "white_concrete"); c.box(29, 0, 86, 35, 0, 86, "white_concrete"); for (int[] p : new int[][] {{32, 77}, {32, 95}, {23, 86}, {41, 86}}) c.set(p[0], 0, p[1], "sea_lantern");
        return c;
    }
    private static Canvas mansion() {
        Canvas c = new Canvas(41, 33);
        c.box(1, 0, 1, 39, 0, 25, "stone_bricks"); c.box(3, 0, 3, 37, 0, 19, "dark_oak_planks");
        c.walls(3, 1, 3, 37, 11, 17, "white_terracotta"); c.walls(3, 1, 3, 37, 1, 17, "stone_bricks"); c.box(4, 6, 4, 36, 6, 16, "dark_oak_planks"); c.walls(3, 6, 3, 37, 6, 17, "dark_oak_log[axis=x]");
        for (int s : new int[] {3, 29}) { c.walls(s, 1, 17, s + 8, 11, 23, "white_terracotta"); c.clear(s + 1, 1, 17, s + 7, 5, 17); c.clear(s + 1, 7, 17, s + 7, 11, 17); c.box(s, 0, 17, s + 8, 0, 23, "dark_oak_planks"); c.box(s + 1, 6, 17, s + 7, 6, 22, "dark_oak_planks"); c.posts(s, 1, 17, s + 8, 11, 23, "dark_oak_log"); c.walls(s, 6, 23, s + 8, 6, 23, "dark_oak_log[axis=x]"); }
        c.posts(3, 1, 3, 37, 11, 17, "dark_oak_log"); c.box(3, 12, 3, 37, 12, 17, "dark_oak_planks"); for (int s : new int[] {3, 29}) c.box(s, 12, 17, s + 8, 12, 23, "dark_oak_planks");
        c.hip(2, 2, 38, 18, 12, 6, "dark_oak", "dark_oak_planks"); for (int s : new int[] {2, 28}) { for (int i = 0; i < 6; i++) { c.box(s + i, 12 + i, 10, s + i, 12 + i, 24, "dark_oak_stairs[facing=east]"); c.box(s + 10 - i, 12 + i, 10, s + 10 - i, 12 + i, 24, "dark_oak_stairs[facing=west]"); if (i == 5) c.box(s + 5, 17, 10, s + 5, 17, 24, "dark_oak_planks"); else c.box(s + i + 1, 12 + i, 23, s + 9 - i, 12 + i, 23, "white_terracotta"); } window(c, s + 4, 13, 23, s + 6, 14, 23); }
        c.box(4, 12, 4, 36, 12, 16, "dark_oak_planks"); for (int s : new int[] {3, 29}) c.box(s + 1, 12, 17, s + 7, 12, 22, "dark_oak_planks");
        // porch with columns
        c.box(13, 0, 18, 27, 0, 22, "polished_andesite"); for (int x : new int[] {14, 18, 22, 26}) c.box(x, 1, 21, x, 11, 21, "quartz_pillar"); c.box(12, 12, 18, 28, 12, 22, "smooth_quartz"); c.gableFront(12, 18, 28, 22, 13, "dark_oak", "dark_oak_planks", "white_terracotta"); c.box(13, 6, 18, 27, 6, 20, "smooth_quartz"); c.box(13, 7, 20, 27, 7, 20, "dark_oak_fence");
        c.doubleDoor(20, 1, 17, "dark_oak"); c.box(19, 1, 17, 19, 3, 17, "stripped_dark_oak_log"); c.box(22, 1, 17, 22, 3, 17, "stripped_dark_oak_log"); c.doubleDoor(20, 7, 17, "dark_oak");
        for (int y : new int[] {2, 8}) { for (int x : new int[] {14, 17, 24, 26}) window(c, x, y, 17, x, y + 2, 17); for (int s : new int[] {6, 32}) window(c, s, y, 23, s + 2, y + 2, 23); for (int x : new int[] {6, 13, 20, 27, 34}) window(c, x, y, 3, x + 1, y + 2, 3); for (int z : new int[] {7, 12, 19}) for (int x : new int[] {3, 37}) window(c, x, y, z, x, y + 2, z + 1); }
        // rooms and the grand staircase
        for (int x : new int[] {12, 28}) { c.box(x, 1, 4, x, 5, 16, "stripped_dark_oak_log"); c.clear(x, 1, 13, x, 3, 14); c.box(x, 7, 4, x, 11, 16, "stripped_dark_oak_log"); c.clear(x, 7, 13, x, 9, 14); }
        c.steps(19, 1, 12, "north", 6, 4, "dark_oak"); c.box(18, 7, 7, 18, 7, 12, "dark_oak_fence"); c.box(23, 7, 7, 23, 7, 12, "dark_oak_fence"); c.box(18, 7, 12, 23, 7, 12, "dark_oak_fence"); c.box(20, 1, 13, 21, 1, 16, "red_carpet");
        c.box(4, 1, 4, 11, 4, 4, "bookshelf"); window(c, 6, 2, 3, 7, 4, 3); c.set(7, 1, 9, "enchanting_table"); c.box(5, 1, 18, 9, 1, 20, "red_carpet"); c.set(29, 1, 4, "smoker[facing=south]"); c.set(30, 1, 4, "furnace[facing=south]"); c.set(31, 1, 4, "crafting_table"); c.set(32, 1, 4, "barrel"); c.box(31, 1, 9, 34, 1, 11, "dark_oak_slab[type=top]"); c.set(32, 2, 10, "cake"); for (int x = 31; x <= 34; x++) { c.set(x, 1, 8, "dark_oak_stairs[facing=north]"); c.set(x, 1, 12, "dark_oak_stairs[facing=south]"); }
        for (int s : new int[] {5, 33}) { c.bed(s, 7, 5, "red"); c.bed(s + 1, 7, 5, "red"); c.set(s + 2, 7, 4, "chest[facing=south]"); c.bed(s, 7, 20, "blue"); c.set(s + 2, 7, 19, "chest[facing=south]"); } c.box(24, 7, 4, 26, 8, 4, "bookshelf"); c.box(33, 1, 19, 34, 1, 20, "note_block");
        for (int x : new int[] {7, 16, 24, 33}) for (int z : new int[] {8, 14}) { c.lamp(x, 5, z); c.lamp(x, 11, z); } for (int x : new int[] {7, 33}) { c.lamp(x, 5, 20); c.lamp(x, 11, 20); } c.lamp(20, 11, 9); c.lamp(20, 5, 19); c.box(33, 13, 5, 33, 21, 5, "bricks"); c.box(7, 13, 5, 7, 21, 5, "bricks");
        c.box(18, 0, 23, 23, 0, 32, "gravel"); for (int s : new int[] {1, 25}) { c.box(s, 0, 26, s + 14, 0, 31, "grass_block"); c.walls(s, 1, 26, s + 14, 1, 31, "oak_leaves[persistent=true]"); for (int x = s + 2; x < s + 13; x += 3) c.set(x, 1, 28, "red_tulip"); } c.box(16, 1, 26, 16, 2, 26, null);
        return c;
    }
    private static Canvas rocket() {
        Canvas c = new Canvas(21, 21);
        c.box(0, 0, 0, 20, 0, 20, "light_gray_concrete"); c.walls(1, 0, 1, 19, 0, 19, "yellow_concrete"); c.disc(10, 0, 10, 6, 0, "gray_concrete");
        for (int i = 0; i < 4; i++) c.disc(10, 1 + i, 10, 3.2 - i * 0.3, i == 3 ? 0 : 1.6, i == 0 ? "orange_stained_glass" : "polished_blackstone");
        for (int y = 5; y <= 36; y++) c.disc(10, y, 10, 4.5, 3.4, y == 12 || y == 13 || y == 30 ? "red_concrete" : "white_concrete"); for (int y : new int[] {5, 12, 19, 26, 33}) c.disc(10, y, 10, 3.4, 0, "iron_block");
        for (int i = 0; i <= 10; i++) c.disc(10, 37 + i, 10, 4.5 * Math.cos(i / 11.0 * Math.PI / 2) + 0.2, i > 8 ? 0 : Math.max(0, 4.5 * Math.cos((i + 1.4) / 11.0 * Math.PI / 2) - 0.9), "red_concrete"); c.box(10, 48, 10, 10, 50, 10, "lightning_rod");
        for (int d = 0; d < 4; d++) for (int k = 5; k <= 8; k++) for (int y = 1; y <= 15 - (k - 5) * 3; y++) { int x = 10 + (d == 0 ? k : d == 1 ? -k : 0), z = 10 + (d == 2 ? k : d == 3 ? -k : 0); if (y >= (k == 8 ? 1 : 9 - k + 1)) c.set(x, y, z, "red_concrete"); }
        for (int y : new int[] {16, 23, 30}) { for (int x : new int[] {6, 14}) c.set(x, y, 10, "light_blue_stained_glass"); for (int z : new int[] {6, 14}) c.set(10, y, z, "light_blue_stained_glass"); }
        // ladder up through the engine into the cabins
        for (int y = 1; y <= 33; y++) { c.set(12, y, 10, "ladder[facing=west]"); c.set(13, y, 10, y < 5 ? "polished_blackstone" : "iron_block"); } c.clear(11, 1, 10, 11, 4, 10); c.clear(10, 1, 10, 10, 3, 10); for (int z = 11; z <= 14; z++) for (int y = 1; y <= 2; y++) c.set(10, y, z, null);
        for (int y : new int[] {5, 12, 19, 26, 33}) c.set(9, y, 9, "sea_lantern"); c.set(10, 4, 10, "sea_lantern"); c.box(8, 34, 8, 12, 34, 8, "quartz_slab"); c.set(8, 34, 10, "quartz_stairs[facing=south]"); c.set(8, 27, 8, "chest[facing=south]"); c.bed(9, 27, 12, "white"); c.set(8, 20, 9, "crafting_table"); c.set(8, 20, 10, "furnace[facing=east]"); c.box(8, 13, 9, 8, 13, 11, "barrel");
        // launch gantry
        for (int y = 1; y <= 30; y++) for (int x : new int[] {16, 19}) for (int z : new int[] {1, 4}) c.set(x, y, z, "red_concrete"); for (int y = 5; y <= 30; y += 5) c.walls(16, y, 1, 19, y, 4, "red_concrete"); return c;
    }
    private static Canvas castle() {
        Canvas c = new Canvas(65, 65);
        // moat
        c.box(0, -2, 0, 64, -2, 64, "stone"); c.walls(0, -1, 0, 64, 0, 64, "stone_bricks"); c.box(1, -1, 1, 63, 0, 63, "water"); c.box(5, -1, 5, 59, -1, 59, "stone"); c.box(5, 0, 5, 59, 0, 59, "stone_bricks"); c.box(12, 0, 12, 52, 0, 58, "grass_block"); c.box(29, 0, 5, 35, 0, 64, "gravel"); c.box(29, 0, 59, 35, 0, 64, "spruce_planks");
        c.walls(8, 1, 8, 56, 11, 56, "stone_bricks"); c.walls(9, 1, 9, 55, 10, 55, "cobblestone"); c.walls(10, 10, 10, 54, 10, 54, "smooth_stone"); c.battlements(8, 8, 56, 56, 12, "stone_bricks"); c.walls(9, 10, 9, 55, 10, 55, "smooth_stone");
        Random r = new Random(3); for (Map.Entry<Canvas.Cell, String> e : c.cells.entrySet()) if (e.getValue().equals("stone_bricks") && e.getKey().y() > 0) { int k = r.nextInt(12); if (k == 0) e.setValue("mossy_stone_bricks"); else if (k == 1) e.setValue("cracked_stone_bricks"); }
        for (int x : new int[] {5, 51}) for (int z : new int[] {5, 51}) { tower(c, x, z, 9, 20, "stone_bricks", "polished_andesite", true, "deepslate_tile", x == 5 ? "west" : "east"); int ix = x == 5 ? 13 : 51, iz = z == 5 ? 10 : 54; c.clear(ix, 11, iz, ix, 12, iz); int gx = x == 5 ? 11 : 53, gz = z == 5 ? 13 : 51; c.clear(gx, 1, gz, gx, 2, gz); int lx = x == 5 ? 12 : 52; c.box(x + 1, 10, z + 1, x + 7, 10, z + 7, "spruce_planks"); c.set(lx, 10, z + 4, "ladder[facing=" + (x == 5 ? "west" : "east") + "]"); c.box(x + 1, 12, z + 1, x + 7, 12, z + 7, null); c.set(lx, 12, z + 4, "ladder[facing=" + (x == 5 ? "west" : "east") + "]"); }
        // gatehouse
        for (int x : new int[] {23, 36}) tower(c, x, 52, 6, 15, "stone_bricks", "polished_andesite", false, "", x == 23 ? "west" : "east"); c.box(29, 1, 53, 35, 13, 57, "stone_bricks"); c.clear(30, 1, 53, 34, 6, 57); c.box(30, 6, 57, 34, 6, 57, "iron_bars"); c.battlements(29, 53, 35, 57, 14, "stone_bricks"); c.box(31, 8, 57, 33, 12, 57, "blue_wool"); c.box(32, 9, 57, 32, 11, 57, "yellow_wool"); c.clear(30, 1, 55, 34, 5, 55); c.lamp(32, 6, 55); c.clear(28, 1, 54, 29, 2, 54); c.clear(35, 1, 54, 36, 2, 54);
        // keep
        c.box(20, 0, 16, 44, 0, 36, "polished_andesite"); c.walls(20, 1, 16, 44, 20, 36, "stone_bricks"); for (int y : new int[] {8, 14}) c.box(21, y, 17, 43, y, 35, "spruce_planks"); c.box(20, 20, 16, 44, 20, 36, "smooth_stone"); c.walls(20, 21, 16, 44, 21, 36, "stone_bricks"); c.battlements(20, 16, 44, 36, 22, "stone_bricks");
        for (int x : new int[] {18, 41}) for (int z : new int[] {14, 33}) tower(c, x, z, 6, 27, "stone_bricks", "polished_andesite", true, "deepslate_tile", x == 18 ? "west" : "east");
        for (int x : new int[] {18, 41}) for (int z : new int[] {14, 33}) { int ox = x == 18 ? 23 : 41, oz = z == 14 ? 18 : 34; for (int y : new int[] {1, 9, 15, 21}) { c.clear(ox, y, oz, ox, y + 1, oz); } for (int y : new int[] {8, 14, 20}) { c.box(x + 1, y, z + 1, x + 4, y, z + 4, "spruce_planks"); c.set(x == 18 ? 22 : 42, y, z + 3, "ladder[facing=" + (x == 18 ? "west" : "east") + "]"); } for (int y : new int[] {6, 12, 18, 24}) { c.box(x + 1, y, z + 1, x + 4, y, z + 4, null); c.set(x == 18 ? 22 : 42, y, z + 3, "ladder[facing=" + (x == 18 ? "west" : "east") + "]"); } for (int y : new int[] {5, 11, 17, 23, 26}) if (c.get(x + 3, y + 1, z + 3) == null) c.set(x + 3, y, z + 3, null); c.lamp(x + 2, 7, z + 2); c.lamp(x + 2, 13, z + 2); c.lamp(x + 2, 19, z + 2); }
        c.clear(31, 1, 36, 33, 4, 36); c.box(30, 1, 36, 30, 5, 36, "polished_andesite"); c.box(34, 1, 36, 34, 5, 36, "polished_andesite"); c.box(30, 5, 36, 34, 5, 36, "polished_andesite"); for (int x : new int[] {26, 38}) for (int y : new int[] {3, 10, 16}) { c.box(x, y, 36, x + 1, y + 2, 36, "blue_stained_glass"); c.box(x, y, 16, x + 1, y + 2, 16, "blue_stained_glass"); } c.box(31, 10, 36, 33, 12, 36, "yellow_stained_glass"); for (int x : new int[] {20, 44}) for (int y : new int[] {3, 10, 16}) c.box(x, y, 25, x, y + 2, 27, "blue_stained_glass");
        // throne room
        c.box(31, 1, 20, 33, 1, 35, "red_carpet"); c.box(28, 1, 17, 36, 1, 19, "polished_andesite"); c.box(30, 1, 20, 34, 1, 20, "stone_brick_stairs[facing=north]"); c.box(31, 2, 17, 33, 5, 17, "gold_block"); c.set(32, 2, 18, "gold_block"); c.set(32, 3, 18, "red_carpet"); for (int x : new int[] {27, 37}) for (int z : new int[] {21, 26, 31}) { c.box(x, 1, z, x, 7, z, "polished_andesite"); c.set(x, 5, z, "sea_lantern"); } c.set(29, 2, 17, "chest[facing=south]"); c.set(35, 2, 17, "chest[facing=south]");
        for (int x = 27; x <= 37; x += 2) c.bed(x, 9, 19, x % 4 == 1 ? "blue" : "red"); c.box(25, 9, 30, 39, 9, 32, "spruce_slab[type=top]"); c.set(32, 10, 31, "cake"); c.set(28, 10, 31, "lantern"); c.set(36, 10, 31, "lantern"); c.box(26, 15, 17, 38, 17, 17, "bookshelf"); c.set(32, 15, 22, "enchanting_table"); c.set(26, 15, 25, "anvil"); c.set(27, 15, 25, "smithing_table"); c.set(28, 15, 25, "crafting_table"); c.set(29, 15, 25, "blast_furnace[facing=north]"); for (int x : new int[] {28, 32, 36}) for (int z : new int[] {24, 29}) { c.lamp(x, 13, z); c.lamp(x, 19, z); } c.lamp(32, 7, 24); c.lamp(32, 7, 30);
        // flags and courtyard
        for (int x : new int[] {9, 55}) for (int z : new int[] {9, 55}) { c.box(x, 29, z, x, 33, z, "oak_fence"); int fx = x == 9 ? 1 : -1; for (int k = 1; k <= 3; k++) { c.set(x + fx * k, 33, z, "blue_wool"); c.set(x + fx * k, 32, z, "yellow_wool"); } }
        c.disc(32, 1, 45, 3.4, 2.3, "stone_brick_slab"); c.disc(32, 0, 45, 2.3, 0, "water"); c.box(32, 0, 45, 32, 3, 45, "chiseled_stone_bricks"); c.set(32, 4, 45, "sea_lantern"); for (int x : new int[] {16, 48}) { c.tree(x, 26, "oak", 6); c.tree(x, 40, "oak", 6); c.set(x, 1, 33, "stone_brick_wall"); c.set(x, 2, 33, "lantern"); } for (int x : new int[] {22, 42}) { c.set(x, 1, 48, "stone_brick_wall"); c.set(x, 2, 48, "lantern"); }
        return c;
    }
    private static Canvas megaMansion() {
        Canvas c = new Canvas(61, 61);
        String w = "smooth_quartz", t = "quartz_pillar";
        c.box(0, 0, 0, 60, 0, 60, "grass_block"); c.walls(0, 1, 0, 60, 1, 60, "quartz_bricks"); c.walls(0, 2, 0, 60, 3, 60, "iron_bars"); for (int i = 0; i <= 60; i += 10) for (int[] p : new int[][] {{i, 0}, {i, 60}, {0, i}, {60, i}}) { c.box(p[0], 1, p[1], p[0], 4, p[1], t); c.set(p[0], 5, p[1], "sea_lantern"); } c.clear(27, 1, 60, 33, 5, 60); for (int x : new int[] {26, 34}) { c.box(x, 1, 60, x, 6, 60, t); c.set(x, 7, 60, "gold_block"); }
        // three storeys, two wings
        c.box(3, 0, 3, 57, 0, 27, "polished_diorite"); c.box(5, 0, 5, 55, 0, 23, "dark_oak_planks");
        for (int f = 0; f < 3; f++) { int y = 1 + 6 * f, x1 = f == 2 ? 15 : 5, x2 = f == 2 ? 45 : 55; c.walls(x1, y, 5, x2, y + 5, 23, w); c.box(x1 + 1, y + 5, 6, x2 - 1, y + 5, 22, "birch_planks"); for (int x = x1; x <= x2; x += 5) for (int z : new int[] {5, 23}) c.box(x, y, z, x, y + 4, z, t); for (int z = 5; z <= 23; z += 6) for (int x : new int[] {x1, x2}) c.box(x, y, z, x, y + 4, z, t); c.walls(x1, y + 5, 5, x2, y + 5, 23, "gold_block");
            for (int x = x1 + 2; x < x2; x += 5) { c.box(x, y + 1, 23, x + 1, y + 3, 23, "light_blue_stained_glass"); c.box(x, y + 1, 5, x + 1, y + 3, 5, "light_blue_stained_glass"); } for (int z = 7; z < 23; z += 6) for (int x : new int[] {x1, x2}) c.box(x, y + 1, z, x, y + 3, z + 2, "light_blue_stained_glass"); for (int x = x1 + 5; x < x2; x += 5) for (int z : new int[] {10, 18}) c.set(x, y + 5, z, "sea_lantern"); }
        for (int s : new int[] {5, 46}) { c.walls(s, 13, 5, s + 9, 13, 23, "quartz_bricks"); c.box(s + 1, 13, 7, s + 1, 13, 9, "azalea_leaves[persistent=true]"); c.set(s + 5, 13, 14, "sea_lantern"); }
        // dome
        c.walls(15, 19, 5, 45, 19, 23, "quartz_bricks"); for (int i = 0; i <= 8; i++) { double R = 8.4 * Math.cos(i / 9.0 * Math.PI / 2) + 0.3, in = i == 8 ? 0 : 8.4 * Math.cos((i + 1) / 9.0 * Math.PI / 2) - 0.9; c.disc(30, 19 + i, 14, R, Math.max(0, in), i == 0 ? "gold_block" : "light_blue_stained_glass"); } c.disc(30, 18, 14, 5.4, 0, null); c.box(30, 27, 14, 30, 29, 14, "gold_block"); c.disc(30, 19, 14, 7.2, 0, null);
        // front porch
        c.box(20, 0, 24, 40, 0, 29, "polished_diorite"); for (int x : new int[] {21, 25, 35, 39}) c.box(x, 1, 28, x, 11, 28, t); c.box(20, 12, 24, 40, 12, 29, "gold_block"); c.box(21, 12, 24, 39, 12, 28, w); c.gableFront(20, 24, 40, 29, 13, "quartz", w, w); c.disc(30, 16, 28, 0.6, 0, "gold_block"); c.box(28, 1, 23, 33, 4, 23, w); c.doubleDoor(30, 1, 23, "dark_oak"); c.box(29, 1, 23, 29, 4, 23, "gold_block"); c.box(32, 1, 23, 32, 4, 23, "gold_block"); c.box(30, 3, 23, 31, 4, 23, "gold_block"); c.set(30, 12, 26, "sea_lantern");
        // inside
        for (int x : new int[] {20, 40}) { c.box(x, 1, 6, x, 5, 22, w); c.clear(x, 1, 15, x, 3, 17); c.box(x, 7, 6, x, 11, 22, w); c.clear(x, 7, 15, x, 9, 17); } c.steps(27, 1, 14, "north", 6, 3, "quartz"); c.steps(31, 7, 9, "south", 6, 3, "quartz"); c.box(26, 7, 9, 26, 7, 14, "birch_fence"); c.box(30, 7, 10, 30, 7, 14, "birch_fence"); c.box(27, 7, 15, 30, 7, 15, "birch_fence"); c.box(30, 13, 9, 30, 13, 14, "birch_fence"); c.box(34, 13, 9, 34, 13, 14, "birch_fence"); c.box(31, 13, 8, 33, 13, 8, "birch_fence"); c.box(29, 1, 16, 32, 1, 22, "red_carpet");
        c.box(6, 1, 6, 6, 4, 22, "bookshelf"); c.set(10, 1, 14, "enchanting_table"); c.box(12, 1, 18, 17, 1, 20, "purple_carpet"); c.box(42, 1, 6, 42, 1, 6, "smoker[facing=south]"); c.set(43, 1, 6, "furnace[facing=south]"); c.set(44, 1, 6, "blast_furnace[facing=south]"); c.set(45, 1, 6, "crafting_table"); c.box(47, 1, 6, 50, 2, 6, "barrel"); c.box(45, 1, 13, 51, 1, 15, "quartz_slab[type=top]"); c.set(48, 2, 14, "cake"); for (int x = 45; x <= 51; x++) { c.set(x, 1, 12, "birch_stairs[facing=north]"); c.set(x, 1, 16, "birch_stairs[facing=south]"); }
        for (int[] b : new int[][] {{8, 7}, {13, 7}, {47, 7}, {52, 7}}) { c.bed(b[0], 7, 8, "white"); c.bed(b[0] + 1, 7, 8, "white"); c.set(b[0] + 2, 7, 7, "chest[facing=south]"); } c.bed(18, 13, 9, "purple"); c.bed(19, 13, 9, "purple"); c.box(17, 13, 8, 17, 14, 8, "gold_block"); c.box(20, 13, 8, 20, 14, 8, "gold_block"); c.box(40, 13, 7, 43, 14, 9, "gold_block"); c.box(41, 15, 8, 42, 15, 8, "diamond_block"); c.set(39, 13, 7, "chest[facing=south]"); c.set(38, 13, 7, "chest[facing=south]");
        // garden: fountain drive, pool, tennis court
        c.disc(30, 0, 42, 11.4, 0, "polished_diorite"); c.box(27, 0, 30, 33, 0, 60, "polished_diorite"); c.disc(30, 0, 42, 5.5, 0, "quartz_bricks"); c.disc(30, 0, 42, 4.6, 0, "water"); c.disc(30, 1, 42, 5.5, 4.6, "quartz_slab"); c.box(30, 0, 42, 30, 4, 42, t); c.disc(30, 4, 42, 1.5, 0, "gold_block"); c.set(30, 5, 42, "sea_lantern");
        c.box(3, -3, 34, 16, -3, 52, "light_blue_concrete"); c.walls(3, -2, 34, 16, 0, 52, "quartz_bricks"); c.box(4, -2, 35, 15, 0, 51, "water"); c.box(9, -3, 38, 9, -3, 38, "sea_lantern"); c.set(9, -3, 48, "sea_lantern"); for (int z = 36; z <= 50; z += 3) c.set(2, 1, z, "birch_stairs[facing=west]");
        c.box(44, 0, 34, 57, 0, 54, "green_concrete"); c.walls(45, 0, 35, 56, 0, 53, "white_concrete"); c.box(45, 0, 44, 56, 0, 44, "white_concrete"); c.box(45, 1, 44, 56, 1, 44, "iron_bars"); for (int x : new int[] {22, 38}) for (int z : new int[] {33, 55}) c.tree(x, z, "cherry", 5); for (int z = 32; z <= 58; z += 5) for (int x : new int[] {25, 35}) if (Math.abs(z - 42) > 9) { c.set(x, 1, z, "quartz_bricks"); c.set(x, 2, z, "lantern"); }
        return c;
    }
    private static Canvas skyscraper() {
        Canvas c = new Canvas(27, 29);
        int floors = 16; c.box(0, 0, 0, 26, 0, 28, "light_gray_concrete"); c.box(3, 0, 3, 23, 0, 23, "polished_andesite");
        for (int f = 0; f < floors; f++) { int y = 1 + 5 * f, in = f < 10 ? 0 : f < 14 ? 2 : 4, a = 3 + in, b = 23 - in; c.walls(a, y, a, b, y + 3, b, f == 0 ? "gray_stained_glass" : "blue_stained_glass"); for (int i = a; i <= b; i += 4) for (int[] p : new int[][] {{i, a}, {i, b}, {a, i}, {b, i}}) c.box(p[0], y, p[1], p[0], y + 3, p[1], "light_gray_concrete"); c.posts(a, y, a, b, y + 3, b, "gray_concrete"); c.box(a, y + 4, a, b, y + 4, b, "smooth_stone"); c.walls(a, y + 4, a, b, y + 4, b, "gray_concrete"); for (int x : new int[] {9, 17}) for (int z : new int[] {9, 17}) c.set(x, y + 4, z, "sea_lantern");
            if (f == 9 || f == 13) { int na = a + 2, nb = b - 2; c.walls(a, y + 5, a, b, y + 5, b, "light_gray_stained_glass_pane"); } }
        // a ladder shaft in the middle, open on every floor
        int top = 5 * floors; for (int y = 1; y <= top; y++) { c.set(13, y, 12, "iron_block"); c.set(13, y, 13, "ladder[facing=south]"); if (y % 5 != 0) c.set(13, y, 14, null); }
        for (int f = 0; f < floors - 1; f++) { int y = 1 + 5 * f; if (f == 0) continue; switch (f % 4) { case 0 -> { c.bed(9, y, 10, "blue"); c.set(10, y, 9, "chest[facing=south]"); c.bed(17, y, 10, "blue"); } case 1 -> { c.box(9, y, 9, 11, y + 1, 9, "bookshelf"); c.box(15, y, 9, 17, y, 9, "quartz_slab[type=top]"); } case 2 -> { c.set(9, y, 9, "crafting_table"); c.set(10, y, 9, "furnace[facing=south]"); c.box(9, y, 16, 11, y, 17, "gray_carpet"); } default -> { c.box(15, y, 16, 17, y, 17, "quartz_slab[type=top]"); c.box(9, y, 9, 10, y, 10, "azalea_leaves[persistent=true]"); } } }
        c.doubleDoor(13, 1, 23, "dark_oak"); c.box(12, 1, 23, 12, 4, 23, "gold_block"); c.box(15, 1, 23, 15, 4, 23, "gold_block"); c.box(13, 3, 23, 14, 4, 23, "gold_block"); c.box(10, 4, 24, 17, 4, 26, "gold_block"); c.box(12, 1, 16, 14, 1, 22, "red_carpet"); c.box(6, 1, 9, 6, 1, 16, "quartz_slab[type=top]");
        // helipad roof
        int r = top; c.box(7, r, 7, 19, r, 19, "gray_concrete"); c.set(13, r, 13, "ladder[facing=south]"); c.walls(8, r, 8, 18, r, 18, "yellow_concrete"); c.box(10, r, 15, 10, r, 17, "white_concrete"); c.box(16, r, 15, 16, r, 17, "white_concrete"); c.box(10, r, 16, 16, r, 16, "white_concrete"); c.box(13, r + 1, 9, 13, r + 12, 9, "iron_bars"); c.set(13, r + 13, 9, "sea_lantern"); for (int x : new int[] {7, 19}) for (int z : new int[] {7, 19}) c.set(x, r, z, "sea_lantern");
        for (int x : new int[] {2, 24}) { c.set(x, 0, 26, "grass_block"); c.tree(x, 26, "oak", 4); }
        return c;
    }
}
