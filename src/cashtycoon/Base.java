package cashtycoon;

import java.util.*;

/** One base: where it is, who owns it, and its money rules. */
final class Base {
    enum Buy { OK, OWNED, LOCKED, TOO_POOR }

    final String id, world;
    final int x, y, z;
    UUID owner;
    String ownerName;
    long cash, collector;
    final Set<String> owned = new LinkedHashSet<>();

    Base(String id, String world, int x, int y, int z) {
        this.id = id; this.world = world; this.x = x; this.y = y; this.z = z;
    }

    boolean contains(String w, int bx, int by, int bz) {
        return world.equals(w) && Math.abs(bx - x) <= Settings.HALF && Math.abs(bz - z) <= Settings.HALF
                && by >= y && by <= y + Settings.HEIGHT;
    }
    boolean overlaps(Base o) {
        return world.equals(o.world) && Math.abs(x - o.x) <= 2 * Settings.HALF && Math.abs(z - o.z) <= 2 * Settings.HALF
                && Math.abs(y - o.y) <= Settings.HEIGHT;
    }
    void claim(UUID who, String name, long startingCash) {
        clear(); owner = who; ownerName = name; cash = startingCash;
    }
    void clear() { owner = null; ownerName = null; cash = 0; collector = 0; owned.clear(); }

    long income(Settings s) {
        long sum = 0;
        for (String u : owned) if (s.upgrades().containsKey(u)) sum = add(sum, s.upgrades().get(u).income());
        return sum;
    }
    void earn(Settings s) { collector = add(collector, income(s)); }
    long collect() { long got = collector; cash = add(cash, got); collector = 0; return got; }

    boolean available(Settings.Upgrade u) {
        return owner != null && !owned.contains(u.id()) && (u.requires() == null || owned.contains(u.requires()));
    }
    Buy buy(Settings.Upgrade u) {
        if (owned.contains(u.id())) return Buy.OWNED;
        if (!available(u)) return Buy.LOCKED;
        if (cash < u.price()) return Buy.TOO_POOR;
        cash -= u.price();
        owned.add(u.id());
        return Buy.OK;
    }
    static long add(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }
}
