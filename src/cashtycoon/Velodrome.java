package cashtycoon;

/**
 * An indoor velodrome modeled on the VELO Sports Center in Carson, California, at one block per meter:
 * a 250 m wooden track, 7 m wide, banked 45 degrees in the turns.
 *
 * Everything is measured from the middle of the infield floor. x runs along the straights, and the
 * home straight is on the south (+z) side. Riders go counterclockwise, so east along the home straight.
 */
final class Velodrome {
    static final int HX = 56, HZ = 44, TOP = 19;    // half the length, half the width, highest block
    static final double LAP = 250, STRAIGHT = 40, WIDTH = 7;
    static final double TURN_BANK = 45, STRAIGHT_BANK = 13;
    /** Radius of the track's inner edge. A lap is measured 20 cm out from it, on the black line. */
    static final double RADIUS = (LAP - 2 * STRAIGHT) / (2 * Math.PI) - 0.2;
    static final double HALF_STRAIGHT = STRAIGHT / 2, TURN = Math.PI * RADIUS;
    static final double EDGE = 2 * STRAIGHT + 2 * TURN; // length of the inner edge

    final String id, world;
    final int x, y, z, turn; // turn is how many quarter turns clockwise it is rotated
    final boolean bought;    // from the shop, so Builder looks after its blocks and remembers it
    boolean built; // false while the blocks are still going up

    Velodrome(String id, String world, int x, int y, int z) { this(id, world, x, y, z, 0, false); }
    Velodrome(String id, String world, int x, int y, int z, int turn, boolean bought) {
        this.id = id; this.world = world; this.x = x; this.y = y; this.z = z; this.turn = turn; this.bought = bought;
    }
    /** Half its size from west to east, and from north to south, the way it is turned. */
    int hx() { return turn % 2 == 0 ? HX : HZ; }
    int hz() { return turn % 2 == 0 ? HZ : HX; }
    boolean contains(String w, int bx, int by, int bz) {
        return world.equals(w) && Math.abs(bx - x) <= hx() && Math.abs(bz - z) <= hz() && by >= y && by <= y + TOP;
    }
    boolean overlaps(Velodrome o) {
        return world.equals(o.world) && Math.abs(x - o.x) <= hx() + o.hx() && Math.abs(z - o.z) <= hz() + o.hz();
    }
    boolean overlaps(Base b) { // bases grow to the top of the world, so height doesn't matter
        return world.equals(b.world) && Math.abs(x - b.x) <= hx() + Settings.HALF && Math.abs(z - b.z) <= hz() + Settings.HALF;
    }

    // ---- the shape of the track ----

    /** A spot on the track: position, direction of travel (tx, tz), direction up the banking (nx, nz), banking in radians. */
    record Spot(double x, double y, double z, double tx, double tz, double nx, double nz, double bank) {}

    /** s is meters along the inner edge from the finish line; d is meters out from the inner edge, seen from above. */
    static Spot spot(double s, double d) {
        s = wrap(s);
        double r = RADIUS + d, bank = bank(intoTurn(s)), h = Math.max(0, d) * Math.tan(bank);
        if (s < HALF_STRAIGHT) return new Spot(s, h, r, 1, 0, 0, 1, bank);
        s -= HALF_STRAIGHT;
        if (s < TURN) {
            double a = s / RADIUS, sin = Math.sin(a), cos = Math.cos(a);
            return new Spot(HALF_STRAIGHT + sin * r, h, cos * r, cos, -sin, sin, cos, bank);
        }
        s -= TURN;
        if (s < STRAIGHT) return new Spot(HALF_STRAIGHT - s, h, -r, -1, 0, 0, -1, bank);
        s -= STRAIGHT;
        if (s < TURN) {
            double a = s / RADIUS, sin = Math.sin(a), cos = Math.cos(a);
            return new Spot(-HALF_STRAIGHT - sin * r, h, -cos * r, -cos, sin, -sin, -cos, bank);
        }
        return new Spot(s - TURN - HALF_STRAIGHT, h, r, 1, 0, 0, 1, bank);
    }
    /** The same spot, the way this velodrome is turned. */
    Spot on(double s, double d) {
        Spot p = spot(s, d);
        for (int i = 0; i < turn; i++) p = new Spot(-p.z, p.y, p.x, -p.tz, p.tx, -p.nz, p.nx, p.bank);
        return p;
    }
    static double wrap(double s) { s %= EDGE; return s < 0 ? s + EDGE : s; }
    static boolean inTurn(double s) { return intoTurn(wrap(s)) > 0; }
    /** Meters past the nearest end of a turn; negative on the straights. The two halves of the track are the same. */
    private static double intoTurn(double s) {
        s %= EDGE / 2;
        if (s < HALF_STRAIGHT) return s - HALF_STRAIGHT;
        s -= HALF_STRAIGHT;
        return s < TURN ? Math.min(s, TURN - s) : TURN - s;
    }
    /** The banking eases in from the end of the straight, as on a real track. */
    private static double bank(double into) {
        double t = Math.clamp((into + 8) / 22, 0, 1);
        return Math.toRadians(STRAIGHT_BANK + (TURN_BANK - STRAIGHT_BANK) * t * t * (3 - 2 * t));
    }
    /** How wide the track looks from above. The steeper it is, the narrower it looks. */
    static double widthAt(double s) { return width(bank(intoTurn(wrap(s)))); }
    private static double width(double bank) { return WIDTH * Math.cos(bank); }

    private static double out(int x, int z) { return Math.hypot(Math.max(0, Math.abs(x) - HALF_STRAIGHT), z) - RADIUS; }
    private static double bankAt(int x, int z) {
        double past = Math.abs(x) - HALF_STRAIGHT;
        return bank(past <= 0 ? past : Math.atan2(past, Math.abs(z)) * RADIUS);
    }

    // ---- the blocks ----

    static final String AIR = "air";
    private static final String WHITE = "white_concrete", GRAY = "light_gray_concrete", BLUE = "blue_concrete";
    private static final String[] BOARDS = {WHITE, "orange_concrete", WHITE, BLUE, WHITE, "red_concrete", WHITE, "yellow_concrete"};
    // Three rows of three, top first: b blue, w white, r red, g green, y yellow, k black, o orange
    private static final String[] FLAGS = {"bwrbwrbwr", "kkkrrryyy", "gwrgwrgwr", "wwwwrwwww", "rrrwwwbbb", "kyrkyrkyr",
            "bbbyyybbb", "gwogwogwo", "rrrrwrrrr", "gyrgyrgyr", "bbbbbbyyy", "wwwwwwrrr"};
    private static final int GATE = 2, STAND = 26, FRONT_ROW = 35, BACK_ROW = 40;

    /** What belongs at this spot, "air" included. */
    static String blockAt(int x, int y, int z) {
        int ax = Math.abs(x), az = Math.abs(z), roof = roofAt(z);
        boolean gate = z > 0 && ax <= GATE;
        if (y > roof) return AIR;
        if (y == roof) return Math.floorMod(x, 8) == 0 && Math.floorMod(z, 6) == 0 ? "sea_lantern" : WHITE;
        if (ax == HX || az >= HZ - 1) return wall(x, y, z, gate);
        double d = out(x, z), bank = bankAt(x, z), width = width(bank);
        String b = d < 0 ? infield(x, y, z, d) : d < width ? track(x, y, z, d, d * Math.tan(bank)) : outside(x, y, z, d - width, width * Math.tan(bank), gate);
        return b.equals(AIR) ? overhead(x, y, z, roof) : b;
    }
    /** The whole building as the shop's plans are drawn, with the front on the south side. */
    static Canvas plan() {
        Canvas c = new Canvas(2 * HX + 1, 2 * HZ + 1);
        for (int y = 0; y <= TOP; y++) for (int z = -HZ; z <= HZ; z++) for (int x = -HX; x <= HX; x++) {
            String b = blockAt(x, y, z);
            if (!b.equals(AIR)) c.set(x + HX, y, z + HZ, b);
        }
        return c;
    }
    static int roofAt(int z) { return (int) Math.round(14 + (TOP - 14) * Math.cos(Math.PI / 2 * z / HZ)); }

    private static String wall(int x, int y, int z, boolean gate) {
        int ax = Math.abs(x);
        if (y == 0) return GRAY;
        if (gate && y <= 4) return AIR;
        if (z >= HZ - 1 && ax <= 12 && y <= 7) return ax % 4 == 0 || y == 5 ? WHITE : "light_blue_stained_glass";
        if (z == HZ && letter(x, y - 9)) return BLUE;
        return y <= 2 ? BLUE : WHITE;
    }

    private static String infield(int x, int y, int z, double d) {
        int ax = Math.abs(x), az = Math.abs(z);
        // Two big columns on the long axis hold up the roof.
        if (ax >= 19 && ax <= 21 && az <= 1) return y >= 1 && y <= 6 ? BLUE : WHITE;
        if (y == 0) {
            if (d >= -2) return "light_blue_concrete";
            if (d >= -5) return BLUE;
            if (ax <= 14 && az <= 7) // the basketball court
                return ax == 14 || az == 7 || x == 0 || Math.round(Math.hypot(x, z)) == 2 ? WHITE : "birch_planks";
            return "gray_concrete";
        }
        if (y == 1 && fence(x, z)) return "iron_bars[north=" + fence(x, z - 1) + ",south=" + fence(x, z + 1)
                + ",east=" + fence(x + 1, z) + ",west=" + fence(x - 1, z) + "]";
        return AIR;
    }
    private static boolean fence(int x, int z) { double d = out(x, z); return d >= -6 && d < -5 && Math.abs(x) > GATE; }

    private static String track(int x, int y, int z, double d, double h) {
        boolean finish = z > 0 && Math.abs(x) <= 1;
        String full, slab = null;
        if (finish) { full = x == 0 ? "polished_blackstone" : "smooth_quartz"; slab = full + "_slab"; }
        // The real black line sits 70 cm inside the red one, too close to show both in whole blocks.
        else if (d >= 1 && d < 2) full = "red_concrete";        // sprinters' line
        else if (d >= 3 && d < 4) full = BLUE;                  // stayers' line
        else { full = "birch_planks"; slab = "birch_slab"; }
        return heap(y, slab == null ? 2 * Math.round(h) : Math.round(2 * h), full, slab);
    }
    /** A column so many half blocks high, on top of a floor of the same stuff. */
    private static String heap(int y, long halves, String full, String slab) {
        if (y <= halves / 2) return full;
        return y == halves / 2 + 1 && halves % 2 == 1 ? slab + "[type=bottom]" : AIR;
    }

    private static String outside(int x, int y, int z, double past, double edge, boolean gate) {
        int ax = Math.abs(x), az = Math.abs(z);
        if (y == 0) return GRAY;
        if (gate) return heap(y, Math.max(0, Math.round(2 * edge) - 1 - (int) past), "smooth_stone", "smooth_stone_slab");
        if (past < 1) { // the rail, with advertising boards along the top
            long top = Math.round(edge) + 1;
            return y > top ? AIR : y < top ? WHITE : BOARDS[Math.floorMod(Math.floorDiv(ax > az ? z : x, 6), BOARDS.length)];
        }
        if (az > BACK_ROW) return AIR;
        if (ax <= STAND) {
            int top = 2 + Math.max(0, az - FRONT_ROW);
            if (y != top || az < FRONT_ROW) return y <= top ? GRAY : AIR;
            return ax == 13 ? "stone_brick_stairs[facing=" + (z > 0 ? "south" : "north") + "]" : BLUE;
        }
        return az == FRONT_ROW && ax <= STAND + 3 ? heap(y, STAND + 4 - ax, "smooth_stone", "smooth_stone_slab") : AIR;
    }

    /** Roof beams, flags, and light where there is only air. */
    private static String overhead(int x, int y, int z, int roof) {
        int az = Math.abs(z);
        if (y == roof - 1 && Math.floorMod(x, 14) == 0) return "smooth_quartz";
        if ((az == 9 || az == 20) && Math.abs(x) <= 47) {
            int row = roof - 3 - y, col = Math.floorMod(x + 1, 6);
            if (row >= 0 && row < 3 && col < 3)
                return wool(FLAGS[Math.floorMod(Math.floorDiv(x + 1, 6) * 5 + z, FLAGS.length)].charAt(row * 3 + (z > 0 ? 2 - col : col)));
        }
        return y == 5 && Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0 ? "light[level=15]" : AIR;
    }
    private static String wool(char c) {
        return switch (c) {
            case 'b' -> "blue"; case 'w' -> "white"; case 'r' -> "red"; case 'g' -> "green";
            case 'y' -> "yellow"; case 'k' -> "black"; default -> "orange";
        } + "_wool";
    }

    // Each letter is 3 wide and 5 high, written top row first.
    private static final String SIGN = "VELO SPORTS CENTER";
    private static final java.util.Map<Character, String> FONT = java.util.Map.of('V', "#.##.##.##.#.#.", 'E', "####..##.#..###",
            'L', "#..#..#..#..###", 'O', "####.##.##.####", 'S', "####..###..####", 'P', "####.#####..#..",
            'R', "##.#.###.#.##.#", 'T', "###.#..#..#..#.", 'C', "####..#..#..###", 'N', "##.#.##.##.##.#");
    private static boolean letter(int x, int y) {
        int at = x + SIGN.length() * 2, i = Math.floorDiv(at, 4), col = Math.floorMod(at, 4);
        if (y < 0 || y > 4 || col == 3 || i < 0 || i >= SIGN.length() || SIGN.charAt(i) == ' ') return false;
        return FONT.get(SIGN.charAt(i)).charAt((4 - y) * 3 + col) == '#';
    }
}
