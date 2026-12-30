package cashtycoon;

import java.util.*;
import org.bukkit.*;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import cashtycoon.Vehicles.Part;

/**
 * What the car, sports car, motorcycle and monster truck share: their models, and how things on wheels move.
 * Minecarts stop dead at every block, so this works out each step itself: up ledges, down slopes and along walls.
 */
final class Cars {
    /** speed and accel are in blocks a tick, turn in degrees a tick, climb is the highest ledge it drives up, half is half its width, lift is how far the driver is raised. */
    record Spec(double speed, double accel, float turn, double climb, double half, double lift, double wheel) {}
    static final Spec MOTORCYCLE = new Spec(1.2, 0.03, 8, 1, 0.4, 0, 0.42), CAR = new Spec(0.9, 0.018, 5, 1, 0.8, 0, 0.4),
            SPORTSCAR = new Spec(1.6, 0.035, 6, 1, 0.8, 0, 0.42), MONSTERTRUCK = new Spec(0.8, 0.02, 5, 2, 1.3, 1.1, 1);

    // ---- models ----

    private static Part part(String block, double x, double y, double z, double w, double h, double l) { return tilt(block, x, y, z, w, h, l, 0); }
    /** Leaning forward by this many degrees, so a windshield leans by less than 0. */
    private static Part tilt(String block, double x, double y, double z, double w, double h, double l, double degrees) { return new Part(block, x, y, z, w, h, l, null, degrees); }
    /** The same thing on the left and the right. */
    private static List<Part> pair(String block, double x, double y, double z, double w, double h, double l, double degrees) {
        return List.of(tilt(block, x, y, z, w, h, l, degrees), tilt(block, -x, y, z, w, h, l, degrees));
    }
    private static List<Part> pair(String block, double x, double y, double z, double w, double h, double l) { return pair(block, x, y, z, w, h, l, 0); }
    /** Bars crossed at the hub, each spanning two opposite edges, fill a disc with twice as many sides. */
    private static List<Part> wheel(double x, double z, double wide, double radius, String hub) {
        List<Part> out = new ArrayList<>();
        double half = Math.PI / 8;
        for (int i = 0; i < 4; i++) out.add(new Part("BLACK_CONCRETE", x, radius, z, wide, 2 * radius * Math.sin(half), 2 * radius * Math.cos(half), "x", 45 * i));
        for (int i = 0; i < 2; i++) out.add(new Part(hub, x, radius, z, wide + 0.04, radius * 0.3, radius * 1.1, "x", 90 * i));
        return out;
    }
    private static List<Part> wheels(double x, double front, double back, double wide, double radius, String hub) {
        return join(wheel(x, front, wide, radius, hub), wheel(-x, front, wide, radius, hub), wheel(x, back, wide, radius, hub), wheel(-x, back, wide, radius, hub));
    }
    @SafeVarargs private static List<Part> join(List<Part>... all) { return Arrays.stream(all).flatMap(List::stream).toList(); }

    static List<Part> motorcycle() {
        String paint = "ORANGE_CONCRETE", black = "BLACK_CONCRETE", steel = "LIGHT_GRAY_CONCRETE";
        return join(wheel(0, 1.1, 0.2, 0.42, steel), wheel(0, -1.05, 0.24, 0.42, steel), List.of(
                part("GRAY_CONCRETE", 0, 0.38, 0.12, 0.34, 0.42, 0.66), part(paint, 0, 0.76, 0.42, 0.32, 0.3, 0.52), part(black, 0, 0.42, -0.2, 0.34, 0.14, 0.62),
                tilt(paint, 0, 0.95, -0.82, 0.26, 0.1, 0.78, 10), part(black, 0, 0.68, -0.48, 0.24, 0.46, 0.14), part("RED_CONCRETE", 0, 1.02, -1.22, 0.2, 0.08, 0.05), part(paint, 0, 0.88, 1.1, 0.24, 0.05, 0.5),
                part(paint, 0, 0.93, 0.84, 0.34, 0.3, 0.22), part("SEA_LANTERN", 0, 0.94, 0.96, 0.22, 0.18, 0.05), tilt("LIGHT_BLUE_STAINED_GLASS", 0, 1.14, 0.78, 0.3, 0.2, 0.03, -35),
                part(black, 0, 1.04, 0.66, 0.84, 0.06, 0.06), part(steel, 0.24, 0.3, -0.5, 0.12, 0.12, 1.1)),
                pair(steel, 0.14, 0.71, 0.91, 0.06, 0.72, 0.06, -33), pair("GRAY_CONCRETE", 0.15, 0.42, -0.62, 0.05, 0.1, 1));
    }

    static List<Part> car() {
        String paint = "CYAN_CONCRETE", glass = "LIGHT_BLUE_STAINED_GLASS", gray = "GRAY_CONCRETE";
        return join(wheels(0.84, 1.45, -1.45, 0.28, 0.4, "LIGHT_GRAY_CONCRETE"), List.of(
                part(paint, 0, 0.56, 0, 1.96, 0.72, 2), part(paint, 0, 0.55, 1.45, 1.36, 0.6, 0.95), part(paint, 0, 0.55, -1.45, 1.36, 0.6, 0.95),
                part(paint, 0, 0.88, 1.64, 1.96, 0.12, 1.32), part(paint, 0, 0.88, -1.64, 1.96, 0.12, 1.32), part(paint, 0, 0.56, 2.1, 1.96, 0.56, 0.38), part(paint, 0, 0.56, -2.1, 1.96, 0.56, 0.38),
                tilt(glass, 0, 1.23, 0.73, 1.6, 0.82, 0.04, -42), tilt(glass, 0, 1.23, -0.92, 1.6, 0.74, 0.04, 33), part(paint, 0, 1.56, -0.14, 1.68, 0.09, 1.24),
                part("BLACK_CONCRETE", 0, 0.58, 2.3, 0.8, 0.2, 0.05), part(gray, 0, 0.33, 2.2, 2, 0.14, 0.3), part(gray, 0, 0.33, -2.2, 2, 0.14, 0.3), part("WHITE_CONCRETE", 0, 0.58, -2.3, 0.5, 0.16, 0.05)),
                pair(glass, 0.8, 1.22, -0.12, 0.04, 0.62, 1.2), pair(paint, 0.81, 1.22, -0.12, 0.07, 0.62, 0.09), pair("SEA_LANTERN", 0.7, 0.64, 2.3, 0.36, 0.2, 0.05),
                pair("RED_CONCRETE", 0.7, 0.66, -2.3, 0.36, 0.18, 0.05), pair(paint, 1.03, 0.99, 0.72, 0.16, 0.13, 0.1), pair(gray, 0.985, 0.76, -0.3, 0.03, 0.05, 0.22));
    }

    static List<Part> sportsCar() {
        String paint = "RED_CONCRETE", glass = "GRAY_STAINED_GLASS", black = "BLACK_CONCRETE";
        return join(wheels(0.9, 1.5, -1.45, 0.32, 0.42, "YELLOW_CONCRETE"), List.of(
                part(paint, 0, 0.42, 0, 2.1, 0.5, 2), part(paint, 0, 0.75, -0.1, 2.12, 0.2, 1.8), part(paint, 0, 0.36, 1.6, 1.4, 0.4, 1.4), tilt(paint, 0, 0.69, 1.62, 1.44, 0.1, 1.7, 12.7),
                part(paint, 0, 0.37, 2.36, 2.1, 0.3, 0.3), part(black, 0, 0.18, 2.42, 2.14, 0.06, 0.42), part(black, 0, 0.36, 2.51, 1, 0.14, 0.03),
                tilt(glass, 0, 1.15, 0.63, 1.44, 1.1, 0.04, -51), part(black, 0, 1.53, -0.14, 1.42, 0.07, 0.8), tilt(paint, 0, 1.23, -1.35, 1.36, 0.08, 1.82, -19.5), tilt(black, 0, 1.3, -1.25, 0.8, 0.08, 1, -19.5),
                part(paint, 0, 0.62, -1.5, 1.44, 0.6, 1.5), part(paint, 0, 0.64, -2.2, 2.1, 0.5, 0.26), part("REDSTONE_BLOCK", 0, 0.78, -2.33, 1.8, 0.06, 0.04), part(black, 0, 0.27, -2.2, 1.9, 0.24, 0.34),
                part(black, 0, 1.36, -2.15, 2, 0.06, 0.42)),
                pair(paint, 0.9, 0.9, 1.68, 0.36, 0.1, 0.9, 8), pair(paint, 0.9, 0.87, 1.05, 0.36, 0.1, 0.42), pair(paint, 0.9, 0.92, -1.5, 0.38, 0.14, 1.36), pair(paint, 0.7, 1.02, -1.2, 0.05, 0.36, 1.2), pair(paint, 0.74, 0.7, 1.45, 0.06, 0.36, 1.2), pair(paint, 0.9, 0.58, 2.07, 0.36, 0.5, 0.28), pair("SEA_LANTERN", 0.8, 0.52, 2.5, 0.42, 0.05, 0.06),
                pair(glass, 0.71, 1.17, -0.15, 0.04, 0.66, 0.78), pair(black, 1.05, 0.62, -0.72, 0.06, 0.26, 0.5), pair(black, 0.6, 1.09, -2.15, 0.06, 0.52, 0.2), pair("LIGHT_GRAY_CONCRETE", 0.25, 0.42, -2.34, 0.18, 0.12, 0.06),
                pair(black, 1.12, 0.98, 0.6, 0.18, 0.1, 0.1));
    }

    static List<Part> monsterTruck() {
        String paint = "LIME_CONCRETE", black = "BLACK_CONCRETE", glass = "LIGHT_BLUE_STAINED_GLASS", steel = "LIGHT_GRAY_CONCRETE", trim = "PURPLE_CONCRETE";
        return join(wheels(1.4, 1.75, -1.75, 0.8, 1, "YELLOW_CONCRETE"), List.of(
                part(black, 0, 1.3, 0, 1, 0.3, 4.6), part(steel, 0, 1, 1.75, 2, 0.22, 0.22), part(steel, 0, 1, -1.75, 2, 0.22, 0.22),
                part(paint, 0, 1.85, 0.1, 2.1, 0.74, 1.74), part(paint, 0, 1.88, 1.68, 1.86, 0.6, 1.5), part(paint, 0, 1.85, -1.6, 1.86, 0.66, 1.7), part(black, 0, 2.18, -1.62, 1.5, 0.03, 1.4),
                tilt(glass, 0, 2.48, 0.73, 1.7, 0.72, 0.04, -38), part(glass, 0, 2.48, -0.68, 1.7, 0.58, 0.04), part(paint, 0, 2.81, -0.1, 1.84, 0.1, 1.28), part(black, 0, 2.89, 0.3, 1.7, 0.06, 0.16),
                part(black, 0, 1.92, 2.44, 0.9, 0.36, 0.05), part(steel, 0, 1.52, 2.5, 1.9, 0.22, 0.24), part(steel, 0, 1.5, -2.5, 1.86, 0.2, 0.16), part(black, 0, 2.24, 1.6, 0.7, 0.16, 0.8)),
                pair("YELLOW_CONCRETE", 0.65, 1.35, 1.45, 0.14, 0.8, 0.14, 20), pair("YELLOW_CONCRETE", 0.65, 1.35, -1.45, 0.14, 0.8, 0.14, -20), pair(glass, 0.87, 2.48, -0.1, 0.04, 0.58, 1.12), pair(paint, 0.87, 2.48, -0.62, 0.07, 0.58, 0.12),
                pair("SEA_LANTERN", 0.7, 1.94, 2.44, 0.34, 0.26, 0.05), pair("RED_CONCRETE", 0.72, 1.9, -2.46, 0.26, 0.2, 0.05), pair("SEA_LANTERN", 0.25, 3, 0.3, 0.28, 0.18, 0.14), pair("SEA_LANTERN", 0.68, 3, 0.3, 0.28, 0.18, 0.14),
                pair(trim, 1.06, 1.8, 0.1, 0.03, 0.2, 1.6), pair(trim, 0.94, 1.82, 1.68, 0.03, 0.2, 1.3), pair(steel, 0.8, 2.62, -0.95, 0.14, 1, 0.14), pair(paint, 0.86, 2.26, -1.65, 0.12, 0.16, 1.6));
    }

    // ---- moving ----

    /** The space the body and driver need, a hair off the ground so standing on it isn't touching it. */
    private static BoundingBox space(Spec s, Location cart) {
        double y = cart.getY() - s.lift;
        return new BoundingBox(cart.getX() - s.half, y + 0.01, cart.getZ() - s.half, cart.getX() + s.half, y + s.lift + 1.4, cart.getZ() + s.half);
    }
    static boolean fits(Spec s, Location cart) { return !cart.getWorld().hasCollisionsIn(space(s, cart)); }
    /** How far down it can go, up to this much. */
    static double drop(Spec s, Location cart, double most) {
        World w = cart.getWorld();
        BoundingBox b = space(s, cart);
        if (w.hasCollisionsIn(b)) return 0; // wedged in something, so stay put
        b.shift(0, -0.01, 0); // never stop lower than the ground, or the cart itself catches on the next ledge
        if (w.hasCollisionsIn(b)) return 0;
        if (!w.hasCollisionsIn(b.clone().expand(0, 0, 0, 0, most, 0).shift(0, -most, 0))) return most;
        double free = 0, stop = most;
        for (int i = 0; i < 8; i++) {
            double mid = (free + stop) / 2;
            if (w.hasCollisionsIn(b.clone().shift(0, -mid, 0))) stop = mid; else free = mid;
        }
        return free;
    }
    /** Where wanting to go this way really gets it: over ledges, or along a wall. y is how far it climbs. */
    static Vector go(Spec s, Location cart, double x, double z) {
        BoundingBox from = space(s, cart);
        if (cart.getWorld().hasCollisionsIn(from)) { // wedged: only let it out into the open
            return cart.getWorld().hasCollisionsIn(from.clone().shift(x * 3, 0, z * 3)) ? new Vector(x * 0.2, 0, z * 0.2) : new Vector(x, 0, z);
        }
        Vector got = march(s, cart.getWorld(), from, x, z);
        if (got.getX() != 0 || got.getZ() != 0) return got;
        Vector alongX = march(s, cart.getWorld(), from, x, 0), alongZ = march(s, cart.getWorld(), from, 0, z);
        return Math.abs(alongX.getX()) > Math.abs(alongZ.getZ()) ? alongX : alongZ;
    }
    private static Vector march(Spec s, World w, BoundingBox from, double x, double z) {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(x, z) / 0.4));
        double up = 0;
        int done = 0;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps, need = up;
            while (need <= s.climb && w.hasCollisionsIn(from.clone().shift(x * t, need, z * t))) need += 0.125;
            if (need > s.climb || need > up && w.hasCollisionsIn(from.clone().expand(0, 0, 0, 0, need, 0))) break;
            up = need;
            done = i;
        }
        return new Vector(x * done / steps, done == 0 ? 0 : up, z * done / steps);
    }
}
