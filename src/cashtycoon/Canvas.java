package cashtycoon;

import java.util.*;

/**
 * A building drawn in memory, before it goes into the world.
 * x runs west to east, z north to south with the front door on the south side. y 0 is the ground, 1 the first block above it.
 */
final class Canvas {
    record Cell(int x, int y, int z) {}

    final int width, depth;
    final Cells cells;
    private int height, bottom;

    Canvas(int width, int depth) { this.width = width; this.depth = depth; cells = new Cells(width, depth); }

    /** Known once the drawing is finished. */
    int height() { return height; }
    int bottom() { return bottom; }
    String get(int x, int y, int z) { return cells.at(x, y, z); }

    void set(int x, int y, int z, String block) {
        if (x < 0 || z < 0 || x >= width || z >= depth) throw new IllegalArgumentException(block + " at " + x + "," + y + "," + z + " is outside the plan");
        if (block == null) cells.remove(new Cell(x, y, z)); else cells.put(new Cell(x, y, z), block);
    }
    void box(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) for (int x = x1; x <= x2; x++) set(x, y, z, block);
    }
    void clear(int x1, int y1, int z1, int x2, int y2, int z2) { box(x1, y1, z1, x2, y2, z2, null); }
    /** Four walls with nothing inside. */
    void walls(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        box(x1, y1, z1, x2, y2, z1, block); box(x1, y1, z2, x2, y2, z2, block);
        box(x1, y1, z1, x1, y2, z2, block); box(x2, y1, z1, x2, y2, z2, block);
    }
    void posts(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        for (int x : new int[] {x1, x2}) for (int z : new int[] {z1, z2}) box(x, y1, z, x, y2, z, block);
    }
    /** Filled circle (hole > 0 leaves a ring). r may be a half, like 4.5. */
    void disc(double cx, int y, double cz, double r, double hole, String block) {
        for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
            double d = Math.hypot(x - cx, z - cz);
            if (d <= r && d > hole) set(x, y, z, block);
        }
    }
    void tube(double cx, int y1, int y2, double cz, double r, String block) { for (int y = y1; y <= y2; y++) disc(cx, y, cz, r, r - 1.1, block); }

    void door(int x, int y, int z, String facing, String wood) { door(x, y, z, facing, wood, "left"); }
    void door(int x, int y, int z, String facing, String wood, String hinge) {
        set(x, y, z, wood + "_door[facing=" + facing + ",half=lower,hinge=" + hinge + "]");
        set(x, y + 1, z, wood + "_door[facing=" + facing + ",half=upper,hinge=" + hinge + "]");
    }
    void doubleDoor(int x, int y, int z, String wood) { door(x, y, z, "north", wood, "left"); door(x + 1, y, z, "north", wood, "right"); }
    void bed(int x, int y, int z, String color) {
        set(x, y, z, color + "_bed[facing=north,part=foot]");
        set(x, y, z - 1, color + "_bed[facing=north,part=head]");
    }
    void lamp(int x, int y, int z) { set(x, y, z, "lantern[hanging=true]"); }
    void tree(int x, int z, String wood, int tall) {
        for (int y = tall - 1; y <= tall + 2; y++) {
            int r = y <= tall ? 2 : 1;
            for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k++)
                if ((Math.abs(i) + Math.abs(k) < 2 * r || (y == tall && r == 2)) && inside(x + i, z + k)) set(x + i, y, z + k, wood + "_leaves[persistent=true]");
        }
        box(x, 1, z, x, tall, z, wood + "_log");
    }
    private boolean inside(int x, int z) { return x >= 0 && z >= 0 && x < width && z < depth; }

    /** Steps going up. Cuts headroom, so call it after the floors are in. */
    void steps(int x, int y, int z, String facing, int count, int wide, String wood) {
        int dx = facing.equals("east") ? 1 : facing.equals("west") ? -1 : 0, dz = facing.equals("south") ? 1 : facing.equals("north") ? -1 : 0;
        for (int i = 0; i < count; i++) for (int w = 0; w < wide; w++) {
            int sx = x + dx * i + (dz != 0 ? w : 0), sz = z + dz * i + (dx != 0 ? w : 0);
            clear(sx, y + i + 1, sz, sx, y + i + 3, sz);
            set(sx, y + i, sz, wood + "_stairs[facing=" + facing + "]");
        }
    }

    /** Roof with its ridge running east-west. Corners include the overhang. */
    void gable(int x1, int z1, int x2, int z2, int y, String stairs, String top, String fill) {
        for (int i = 0; z1 + i <= z2 - i; i++) {
            if (z1 + i == z2 - i) { box(x1, y + i, z1 + i, x2, y + i, z1 + i, top); break; }
            box(x1, y + i, z1 + i, x2, y + i, z1 + i, stairs + "_stairs[facing=south]");
            box(x1, y + i, z2 - i, x2, y + i, z2 - i, stairs + "_stairs[facing=north]");
            if (z1 + i + 1 <= z2 - i - 1) for (int x : new int[] {x1 + 1, x2 - 1}) box(x, y + i, z1 + i + 1, x, y + i, z2 - i - 1, fill);
        }
    }
    /** Roof with its ridge running north-south, so the pointed side faces the front. */
    void gableFront(int x1, int z1, int x2, int z2, int y, String stairs, String top, String fill) {
        for (int i = 0; x1 + i <= x2 - i; i++) {
            if (x1 + i == x2 - i) { box(x1 + i, y + i, z1, x1 + i, y + i, z2, top); break; }
            box(x1 + i, y + i, z1, x1 + i, y + i, z2, stairs + "_stairs[facing=east]");
            box(x2 - i, y + i, z1, x2 - i, y + i, z2, stairs + "_stairs[facing=west]");
            if (x1 + i + 1 <= x2 - i - 1) for (int z : new int[] {z1 + 1, z2 - 1}) box(x1 + i + 1, y + i, z, x2 - i - 1, y + i, z, fill);
        }
    }
    /** Roof sloping in from all four sides. Stops after `layers` and closes the hole with `top`. */
    void hip(int x1, int z1, int x2, int z2, int y, int layers, String stairs, String top) {
        for (int i = 0; ; i++) {
            int a = x1 + i, b = x2 - i, n = z1 + i, s = z2 - i, h = y + i;
            if (a > b || n > s) return;
            if (i == layers || a == b || n == s) { box(a, h, n, b, h, s, top); return; }
            box(a, h, n, b, h, n, stairs + "_stairs[facing=south]");
            box(a, h, s, b, h, s, stairs + "_stairs[facing=north]");
            box(a, h, n + 1, a, h, s - 1, stairs + "_stairs[facing=east]");
            box(b, h, n + 1, b, h, s - 1, stairs + "_stairs[facing=west]");
            set(a, h, n, stairs + "_stairs[facing=south,shape=outer_left]");
            set(b, h, n, stairs + "_stairs[facing=south,shape=outer_right]");
            set(a, h, s, stairs + "_stairs[facing=north,shape=outer_right]");
            set(b, h, s, stairs + "_stairs[facing=north,shape=outer_left]");
        }
    }
    /** Every other block along the edge, like a castle. */
    void battlements(int x1, int z1, int x2, int z2, int y, String block) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++)
            if ((x == x1 || x == x2 || z == z1 || z == z2) && (x - x1 + z - z1) % 2 == 0) set(x, y, z, block);
    }

    /** Joins fences, panes and bars to their neighbours, which the game only does for blocks placed by hand. */
    Canvas finish() {
        Map<String, Boolean> joining = new HashMap<>();
        for (Cell c : cells.keySet()) { height = Math.max(height, c.y); bottom = Math.min(bottom, c.y); }
        for (Map.Entry<Cell, String> e : cells.entrySet()) {
            String b = e.getValue();
            if (!joining.computeIfAbsent(b, k -> joins(k) && !k.contains("["))) continue;
            Cell c = e.getKey();
            e.setValue(b + "[north=" + touches(b, c.x, c.y, c.z - 1) + ",south=" + touches(b, c.x, c.y, c.z + 1)
                    + ",west=" + touches(b, c.x - 1, c.y, c.z) + ",east=" + touches(b, c.x + 1, c.y, c.z) + "]");
        }
        return this;
    }
    private static boolean joins(String b) { return b.matches(".*(_fence|_pane|iron_bars)(\\[.*)?"); }
    private boolean touches(String me, int x, int y, int z) {
        String b = get(x, y, z);
        if (b == null) return false;
        if (joins(b)) return me.contains("_fence") == b.contains("_fence");
        return !b.matches(".*(stairs|slab|door|lantern\\[|leaves|carpet|ladder|bed\\[|torch|water|chest|_gate|flower|campfire|rod|button|vine|grass$|wheat|coral|kelp|seagrass|sea_pickle|poppy|dandelion|tulip|potted|chain|banner|cake|bell|_plate|cactus|bush).*");
    }
}
