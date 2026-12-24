package cashtycoon;

import cashtycoon.Settings.*;
import java.util.*;

/** Where things go on levels 2 and up. y 0 is that level's own floor. */
final class Layout {
    static final int LEVEL = 6; // blocks from one floor to the next
    static final int[] DROPPER_X = {-4, 0, 4, 8};
    static final int STAIR_X1 = -9, STAIR_X2 = -8, STAIR_Z = 2; // first step; they climb north
    static final Pos COLLECTOR = new Pos(0, 0, 3), NEXT = new Pos(0, 0, 0), ELEVATOR = new Pos(8, 0, 0);

    static Pos dropperPad(int i) { return new Pos(DROPPER_X[i], 0, -5); }
    static Pos dropFrom(int i) { return new Pos(DROPPER_X[i], 3, -8); }

    static List<Box> dropper(int i, String block) {
        int x = DROPPER_X[i];
        return List.of(box(x - 1, 1, -9, x + 1, 4, -9, block), box(x, 4, -8, x, 4, -8, "dropper[facing=down]"),
                box(x, 1, -8, x, 1, -8, "HOPPER"));
    }

    /** The floor with its lights, its walls, and the stairwell coming up from the level below. */
    static List<Box> shell(String floor, String walls) {
        int h = Settings.HALF;
        return List.of(box(-h, 0, -h, h, 0, h, floor),
                box(-4, 0, -2, -4, 0, -2, "SEA_LANTERN"), box(4, 0, -2, 4, 0, -2, "SEA_LANTERN"),
                box(-4, 0, 6, -4, 0, 6, "SEA_LANTERN"), box(4, 0, 6, 4, 0, 6, "SEA_LANTERN"),
                box(-h, 1, -h, h, 3, -h, walls), box(-h, 1, h, h, 3, h, walls),
                box(-h, 1, -h, -h, 3, h, walls), box(h, 1, -h, h, 3, h, walls),
                box(STAIR_X1, 0, STAIR_Z - 4, STAIR_X2, 0, STAIR_Z - 1, "AIR"),
                box(STAIR_X2 + 1, 1, STAIR_Z - 5, STAIR_X2 + 1, 1, STAIR_Z - 1, "oak_fence[north=true,south=true]"),
                box(STAIR_X1, 1, STAIR_Z, STAIR_X2, 1, STAIR_Z, "oak_fence[east=true,west=true]"));
    }

    /** Six steps from this floor to the next. The last one sits in the next floor. */
    static List<Box> stairs() {
        List<Box> out = new ArrayList<>();
        for (int i = 1; i <= LEVEL; i++)
            out.add(box(STAIR_X1, i, STAIR_Z + 1 - i, STAIR_X2, i, STAIR_Z + 1 - i, "oak_stairs[facing=north]"));
        return out;
    }

    static Box box(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        return new Box(new Pos(x1, y1, z1), new Pos(x2, y2, z2), block);
    }
}
