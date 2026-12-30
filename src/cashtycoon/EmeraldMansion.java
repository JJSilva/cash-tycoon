package cashtycoon;

import java.util.*;

/**
 * A stepped pyramid with a mansion inside, made of exactly a million blocks and topped with lit beacons.
 * Everything is measured from the middle of the pyramid, with y 0 as the ground. The front is the south (+z) side.
 */
final class EmeraldMansion {
    static final int BLOCKS = 1_000_000;
    static final int HALF = 94, STORIES = 14, SETBACK = 6, STORY = 11; // half the bottom's width, and how each story goes in and up
    private static final int MID = HALF + 2, WIDTH = 2 * MID + 1, DEPTH = WIDTH + 14;
    private static final int WALL = 4, DECK = 1 + STORIES * STORY;     // how thick the outside walls are, and the first level on the roof

    private static final String EMERALD = "emerald_block", WHITE = "smooth_quartz", PILLAR = "quartz_pillar", DARK = "dark_prismarine", GOLD = "gold_block",
            LIGHT = "sea_lantern", GLASS = "lime_stained_glass", BOOKS = "bookshelf";
    private enum Room { BEDROOM, LIBRARY, LOUNGE, KITCHEN, GARDEN, BATH, ARMORY, STUDY, MUSIC, DINING, TREASURE }
    private static final Room[] ORDER = Room.values();
    private static final String[] FLOWERS = {"azure_bluet", "oxeye_daisy", "lily_of_the_valley", "allium", "fern", "flowering_azalea"};

    /** One room, or a piece of a hallway, between two walls. */
    private record Span(int from, int to) {
        int size() { return to - from + 1; }
        int door() { return from + (size() - 4) / 2; } // doorways are 4 wide, in the middle
        boolean hall() { return from <= 0 && to >= 0; }
    }

    private final Canvas c = new Canvas(WIDTH, DEPTH);
    /** Spots where the treasure can go, best first. It makes up whatever is still missing from a million. */
    private final List<Canvas.Cell> hoard = new ArrayList<>();

    static Canvas plan() { return new EmeraldMansion().draw(); }

    private void set(int x, int y, int z, String b) { c.set(x + MID, y, z + MID, b); }
    private String get(int x, int y, int z) { return c.get(x + MID, y, z + MID); }
    private void box(int x1, int y1, int z1, int x2, int y2, int z2, String b) { c.box(x1 + MID, y1, z1 + MID, x2 + MID, y2, z2 + MID, b); }
    /** Whether this is on the edge of a square around the middle. */
    private static boolean ring(int x, int z, int half) { return Math.max(Math.abs(x), Math.abs(z)) == half; }

    private Canvas draw() {
        grounds();
        for (int s = 0; s < STORIES; s++) shell(s);
        for (int s = 0; s < STORIES; s++) inside(s);
        greatHall();
        for (int s = 0; s < STORIES - 1; s++) flight(s % 2 == 0 ? -5 : 2, 1 + s * STORY, s % 2 == 0 ? "north" : "south");
        entrance();
        crown();
        flight(10, DECK - STORY, "south");
        int missing = BLOCKS - c.cells.size();
        if (missing < 0 || missing > hoard.size()) throw new IllegalStateException("needs " + missing + " more blocks, but there is room for " + hoard.size());
        for (Canvas.Cell at : hoard.subList(0, missing)) set(at.x(), at.y(), at.z(), at.y() % 5 == 3 ? GOLD : EMERALD);
        return c;
    }

    private static int half(int story) { return HALF - SETBACK * story; }
    /** The rooms along one side of a story: a wide hall in the middle, and rooms of 16 out to the outside wall. */
    private static List<Span> spans(int story) {
        int in = half(story) - WALL;
        List<Span> out = new ArrayList<>();
        out.add(new Span(-8, 8));
        for (int from = 10; from <= in; ) {
            int to = from + 15;
            if (in - to < 7) to = in; // too small for a room of its own
            out.add(new Span(from, to));
            out.addFirst(new Span(-to, -from));
            from = to + 2;
        }
        if (in < 16) return List.of(new Span(-in, in));
        return out;
    }

    // ---- outside ----

    private void grounds() {
        for (int x = -MID; x <= MID; x++) for (int z = -MID; z < DEPTH - MID; z++) {
            boolean path = Math.abs(x) <= 7 || z <= HALF + 2;
            int along = Math.abs(x) > Math.abs(z) ? z : x;
            set(x, 0, z, ring(x, z, HALF + 1) && Math.floorMod(along, 8) == 0 || Math.abs(z) < HALF && Math.floorMod(x, 8) == 4 && Math.floorMod(z, 8) == 4 ? LIGHT : !path ? "grass_block" : Math.abs(x) >= 6 && z > HALF + 2 ? EMERALD : Math.floorMod(x + z, 4) == 0 ? DARK : WHITE);
        }
        int near = HALF + 4, far = DEPTH - MID - 2;
        for (int side : new int[] {-1, 1}) for (int x = 9; x < MID - 1; x++) {
            boolean hedge = (x - 9) % 12 == 0;
            for (int z = near; z <= far; z++) {
                if (hedge || z == near || z == far) set(side * x, 1, z, "azalea_leaves[persistent=true]");
                else if ((x + z) % 3 == 0) set(side * x, 1, z, FLOWERS[(x / 12 + z) % 5]);
            }
            if (hedge) for (int z : new int[] {near, far}) { set(side * x, 2, z, EMERALD); set(side * x, 3, z, LIGHT); }
        }
        for (int side : new int[] {-7, 7}) for (int z = near; z <= far; z += 4) { box(side, 1, z, side, 3, z, PILLAR); set(side, 4, z, LIGHT); }
    }

    private void shell(int s) {
        int y = 1 + s * STORY, h = half(s), roof = y + STORY - 3;
        List<Span> spans = spans(s);
        for (int x = -h; x <= h; x++) for (int z = -h; z <= h; z++) {
            int deep = h - Math.max(Math.abs(x), Math.abs(z)); // 0 is the outside face
            // The ceiling, the filling and the floor above, which is also the terrace around the next story.
            set(x, roof, z, deep == 0 ? DARK : lit(spans, x) && lit(spans, z) ? LIGHT : WHITE);
            set(x, roof + 1, z, deep == 0 ? GOLD : EMERALD);
            set(x, roof + 2, z, floor(x, z, deep));
            if (deep >= WALL) continue;
            boolean corner = Math.abs(Math.abs(x) - Math.abs(z)) < WALL;
            int along = Math.abs(x) > Math.abs(z) ? z : x;
            Span span = spans.stream().filter(p -> p.from <= along && along <= p.to).findFirst().orElse(null);
            int from = span == null ? 0 : span.hall() ? -3 : span.door(), to = span == null ? -1 : span.hall() ? 3 : span.door() + 3;
            boolean window = !corner && along >= from && along <= to;
            for (int up = 0; up < STORY - 3; up++) {
                String b = corner || span == null ? deep == 0 ? PILLAR : EMERALD : up == 0 ? DARK : EMERALD;
                if (window && span.hall()) { if (up < 6) b = up < 4 || deep != 1 ? null : GLASS; } // the way out to the terrace
                else if (window && up >= 1 && up <= 5) b = deep == 1 ? GLASS : null;
                if (b != null) set(x, y + up, z, b);
            }
        }
        if (s + 1 < STORIES) terrace(y + STORY, h);
    }
    private static boolean lit(List<Span> spans, int at) {
        for (Span p : spans) if (at >= p.from && at <= p.to) return at == p.from + 2 || at == p.to - 2 || (p.size() > 18 ? at == p.from + p.size() / 3 || at == p.to - p.size() / 3 : p.size() > 9 && at == (p.from + p.to) / 2);
        return false;
    }
    private static String floor(int x, int z, int deep) {
        if (deep < 2) return EMERALD;
        return Math.floorMod(x, 17) == 0 && Math.floorMod(z, 17) == 0 ? LIGHT : Math.floorMod(x + z, 2) == 0 ? EMERALD : WHITE;
    }
    /** A railing around the edge, and flower beds with gaps to walk through. */
    private void terrace(int y, int h) {
        for (int x = -h; x <= h; x++) for (int z = -h; z <= h; z++) {
            int along = Math.abs(x) > Math.abs(z) ? z : x;
            if (ring(x, z, h)) { set(x, y, z, EMERALD); if (Math.floorMod(along, 8) == 0) set(x, y + 1, z, LIGHT); }
            if (ring(x, z, h - 1) && Math.abs(along) > 4 && Math.floorMod(along, 8) > 1) set(x, y, z, Math.floorMod(along, 8) == 4 ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]");
        }
    }

    // ---- inside ----

    private void inside(int s) {
        int y = 1 + s * STORY, in = half(s) - WALL;
        List<Span> spans = spans(s);
        for (Span a : spans) if (a.to < in) for (Span b : spans) if (!b.hall()) for (int k = b.from - 1; k <= b.to + 1; k++) {
            if (Math.abs(k) > in) continue;
            boolean gap = k >= b.door() && k < b.door() + 4;
            for (int up = 0; up < STORY - 3; up++) {
                if (gap && up < 5) continue;
                String m = up == 0 ? DARK : up == 6 ? GOLD : up == 7 || k < b.from || k > b.to ? WHITE : EMERALD;
                set(a.to + 1, y + up, k, m); set(k, y + up, a.to + 1, m);
            }
        }
        int col = 0;
        for (Span a : spans) {
            int row = 0;
            for (Span b : spans) {
                if (!a.hall() && !b.hall()) room(ORDER[Math.floorMod(s * 5 + col * 3 + row * 4, ORDER.length)], a, b, y);
                row++;
            }
            col++;
        }
        for (int at = 13; at <= in; at++) for (int side : new int[] {-at, at}) for (int i = -1; i <= 1; i++) {
            set(side, y, i, "green_carpet"); set(i, y, side, "green_carpet");
        }
        for (int at = 18; at <= in - 3; at += 17) for (int side : new int[] {-at, at}) for (int i : new int[] {-6, 6}) for (int up = 0; up < STORY - 3; up++) {
            String m = up == 0 || up == 7 ? GOLD : PILLAR;
            set(side, y + up, i, m); set(i, y + up, side, m);
        }
    }

    /** The middle stays clear, because there is a doorway or a window in every wall. Furniture goes in the four corners. */
    private void room(Room kind, Span a, Span b, int y) {
        int w = Math.min(5, (a.size() - 4) / 2), d = Math.min(5, (b.size() - 4) / 2);
        int mx = a.door(), mz = b.door();
        if (kind == Room.TREASURE) { treasure(a, b, y); return; }
        box(mx, y, mz, mx + 3, y, mz + 3, kind == Room.BATH ? "cyan_carpet" : kind == Room.LIBRARY ? "red_carpet" : "lime_carpet");
        for (int cx = 0; cx < 2; cx++) for (int cz = 0; cz < 2; cz++) new Corner(cx == 0 ? a.from : a.to, y, cz == 0 ? b.from : b.to, cx == 0 ? 1 : -1, cz == 0 ? 1 : -1, w, d).fill(kind, cx + 2 * cz);
        for (int up = 0; up < 2; up++) set(mx + 1, y + 7 - up, mz + 1, up == 0 ? "iron_chain" : "lantern[hanging=true]");
    }
    /** Heaps of emerald and gold in the corners, highest against the walls. */
    private void treasure(Span a, Span b, int y) {
        for (int x = a.from; x <= a.to; x++) for (int z = b.from; z <= b.to; z++) {
            int dx = Math.min(x - a.from, a.to - x), dz = Math.min(z - b.from, b.to - z);
            boolean aisle = x >= a.door() && x < a.door() + 4 || z >= b.door() && z < b.door() + 4;
            for (int up = 0; up < 7 && !aisle; up++) if (up + (dx + dz) * 0.7 < 7) hoard.add(new Canvas.Cell(x, y + up, z));
        }
        hoard.sort(Comparator.comparingInt(k -> (k.y() - 1) % STORY));
    }

    /** A corner of a room. i runs along the north or south wall, away from the corner, and k runs out from that wall. */
    private final class Corner {
        final int x, y, z, dx, dz, w, d;
        final String wall, room, side; // facing the wall, facing the room, and facing sideways into the room
        Corner(int x, int y, int z, int dx, int dz, int w, int d) {
            this.x = x; this.y = y; this.z = z; this.dx = dx; this.dz = dz; this.w = w; this.d = d;
            wall = dz > 0 ? "north" : "south"; room = dz > 0 ? "south" : "north"; side = dx > 0 ? "east" : "west";
        }
        void put(int i, int up, int k, String b) { if (i < w && k < d) set(x + dx * i, y + up, z + dz * k, b); }
        void row(int from, int to, int up, int k, String b) { for (int i = from; i <= to; i++) put(i, up, k, b); }

        void fill(Room kind, int which) {
            switch (kind) {
                case BEDROOM -> {
                    if (w < 2 || d < 2) return;
                    String bed = which % 2 == 0 ? "green_bed" : "lime_bed";
                    put(1, 0, 0, bed + "[facing=" + wall + ",part=head]"); put(1, 0, 1, bed + "[facing=" + wall + ",part=foot]");
                    put(0, 0, 0, "chest[facing=" + room + "]"); put(2, 0, 0, "stripped_warped_stem"); put(2, 1, 0, "lantern");
                    row(0, 2, 3, 0, "green_wool"); put(4, 0, 0, BOOKS); put(4, 1, 0, BOOKS);
                }
                case LIBRARY -> {
                    for (int up = 0; up < 5; up++) { row(0, 4, up, 0, BOOKS); for (int k = 1; k < 5; k++) put(0, up, k, BOOKS); }
                    put(2, 0, 2, which == 0 ? "enchanting_table" : "lectern[facing=" + room + "]");
                }
                case LOUNGE -> {
                    row(1, 4, 0, 0, "warped_stairs[facing=" + wall + "]");
                    for (int k = 1; k < 5; k++) put(0, 0, k, "warped_stairs[facing=" + (dx > 0 ? "west" : "east") + "]");
                    put(0, 0, 0, DARK); put(0, 1, 0, "lantern"); put(2, 0, 2, "warped_slab[type=top]"); put(3, 0, 2, "warped_slab[type=top]"); put(2, 1, 2, "potted_fern");
                }
                case KITCHEN -> {
                    put(0, 0, 0, "barrel[facing=up]"); put(0, 1, 0, "barrel[facing=" + room + "]");
                    put(1, 0, 0, (which % 2 == 0 ? "furnace" : "smoker") + "[facing=" + room + "]"); put(2, 0, 0, "crafting_table");
                    put(3, 0, 0, "water_cauldron[level=3]"); put(4, 0, 0, "smooth_quartz"); put(4, 1, 0, "cake"); row(1, 3, 3, 0, "warped_slab[type=top]");
                }
                case GARDEN -> {
                    for (int i = 0; i < 5; i++) for (int k = 0; k < 5; k++) {
                        if (i + k > 5) continue;
                        boolean edge = i + k == 5 || i == 4 || k == 4;
                        put(i, 0, k, edge ? DARK : "moss_block"); // grass would die under the trunk
                        if (!edge && i + k > 0) put(i, 1, k, FLOWERS[(i * 2 + k + which) % FLOWERS.length]);
                    }
                    for (int up = 1; up < 4; up++) put(0, up, 0, "warped_stem");
                    for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) if (i + k < 4) put(i, 4, k, "flowering_azalea_leaves[persistent=true]");
                    for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) put(i, 5, k, "azalea_leaves[persistent=true]");
                }
                case BATH -> {
                    for (int i = 0; i < w; i++) for (int k = 0; k < d; k++) put(i, 0, k, i == 0 || k == 0 || i == w - 1 || k == d - 1 ? WHITE : "water");
                    put(0, 1, 0, LIGHT); put(w - 1, 1, 0, "potted_azalea_bush"); put(0, 1, d - 1, "potted_azalea_bush");
                }
                case ARMORY -> {
                    put(0, 0, 0, GOLD); put(0, 1, 0, LIGHT); put(1, 0, 0, "chest[facing=" + room + "]"); put(3, 0, 0, which % 2 == 0 ? "anvil[facing=" + side + "]" : "smithing_table");
                    put(0, 0, 2, "stonecutter[facing=" + side + "]"); put(0, 0, 3, "blast_furnace[facing=" + side + "]"); row(1, 3, 3, 0, "iron_block");
                }
                case STUDY -> {
                    for (int up = 0; up < 4; up++) for (int k = 0; k < 4; k++) put(0, up, k, k % 2 == up % 2 ? BOOKS : "chiseled_bookshelf[facing=" + side + "]");
                    put(2, 0, 0, "cartography_table"); put(3, 0, 0, "brewing_stand"); put(2, 0, 2, "warped_stairs[facing=" + room + "]");
                }
                case MUSIC -> {
                    row(0, 2, 0, 0, "note_block"); put(0, 0, 1, "note_block"); put(0, 0, 2, "jukebox"); put(3, 0, 3, "warped_stairs[facing=" + room + "]");
                    put(0, 1, 0, "amethyst_block"); put(0, 2, 0, "amethyst_block"); put(0, 3, 0, LIGHT);
                }
                case DINING -> {
                    row(1, 3, 0, 2, "warped_slab[type=top]"); row(1, 3, 0, 1, "warped_stairs[facing=" + wall + "]"); row(1, 3, 0, 3, "warped_stairs[facing=" + room + "]");
                    put(2, 1, 2, "candle[candles=3,lit=true]"); put(0, 0, 0, DARK); put(0, 1, 0, "potted_blue_orchid");
                }
                default -> throw new AssertionError(kind);
            }
        }
    }

    /** The hall behind the front doors is three stories high, with galleries looking down into it. */
    private void greatHall() {
        for (int s = 1; s <= 2; s++) {
            int y = 1 + s * STORY, far = 56;
            box(-4, y - 3, 24, 4, y, far, null);
            for (int x = -5; x <= 5; x++) for (int z = 23; z <= far + 1; z++) if (Math.abs(x) == 5 || z == 23 || z == far + 1) set(x, y, z, "warped_fence");
        }
        // A cut emerald on a gold stand, under a chandelier.
        int y = 3, z = 40;
        box(-1, 1, z - 1, 1, 1, z + 1, GOLD); set(0, 2, z, GOLD);
        for (int up = 0; up <= 10; up++) for (int x = -3; x <= 3; x++) for (int k = -3; k <= 3; k++) {
            double r = up < 6 ? 0.6 + up * 0.5 : 3.2 - (up - 6) * 0.4;
            if (Math.abs(x) + Math.abs(k) <= r + 0.8) set(x, y + up, z + k, x == 0 && k == 0 ? LIGHT : EMERALD);
        }
        int top = 3 * STORY - 3;
        box(0, top - 6, z, 0, top, z, "iron_chain");
        for (int x = -3; x <= 3; x++) for (int k = -3; k <= 3; k++) if (Math.abs(x) + Math.abs(k) <= 3) set(x, top - 7, z + k, Math.abs(x) + Math.abs(k) == 3 ? LIGHT : GOLD);
    }

    /** Stairs up one story, four wide, starting at one end of the middle and leaving a railed opening in the floor above. */
    private void flight(int x, int y, String facing) {
        int dz = facing.equals("north") ? -1 : 1, z = -5 * dz, wide = x == 10 ? 3 : 4;
        c.steps(x + MID, y, z + MID, facing, STORY, wide, "warped");
        int up = y + STORY;
        for (int i = 4; i < STORY; i++) for (int k : new int[] {x - 1, x + wide}) rail(k, up, z + i * dz);
        for (int k = x; k < x + wide; k++) rail(k, up, z + 4 * dz);
    }
    private void rail(int x, int y, int z) { if (get(x, y, z) == null) set(x, y, z, "warped_fence"); }

    private void entrance() {
        int z = HALF;
        // A gold and quartz gate standing in front of the pyramid's own doorway.
        for (int side : new int[] {-1, 1}) for (int x = 5; x <= 7; x++) for (int up = 1; up <= 10; up++) set(side * x, up, z + 1, x == 6 ? GOLD : PILLAR);
        for (int i = 0; i <= 7; i++) for (int x = i - 7; x <= 7 - i; x++) set(x, 11 + i, z + 1, Math.abs(x) == 7 - i ? GOLD : Math.abs(x) + Math.abs(i - 2) <= 1 ? LIGHT : EMERALD);
        for (int up = 1; up <= 4; up++) for (int x : new int[] {-3, 0, 3}) set(x, up, z - 1, GOLD);
        for (int up = 3; up <= 4; up++) for (int x : new int[] {-2, -1, 1, 2}) set(x, up, z - 1, GLASS);
        for (int x : new int[] {-2, 1}) c.doubleDoor(x + MID, 1, z - 1 + MID, "warped");
    }

    /** The roof: three solid emerald steps, which power every beacon on them. The colored glass turns a beam green. */
    private void crown() {
        int[] halves = {9, 6, 3}, ring = {8, 5, 2}, gap = {4, 5, 4};
        int y = DECK, edge = half(STORIES - 1);
        for (int x = -edge; x <= edge; x++) for (int z = -edge; z <= edge; z++) if (ring(x, z, edge)) {
            set(x, y, z, EMERALD);
            if ((x + z) % 5 == 0) set(x, y + 1, z, LIGHT);
        }
        for (int i = 0; i < 3; i++, y += 2) {
            box(-halves[i], y, -halves[i], halves[i], y + 1, halves[i], EMERALD);
            for (int x = -ring[i]; x <= ring[i]; x += gap[i]) for (int z = -ring[i]; z <= ring[i]; z += gap[i]) if (ring(x, z, ring[i])) {
                set(x, y + 2, z, "beacon");
                if (i != 1) set(x, y + 3, z, i == 0 ? "green_stained_glass" : GLASS);
            }
        }
        box(-1, y, -1, 1, y, 1, EMERALD);
        set(0, y + 1, 0, "beacon");
    }
}
