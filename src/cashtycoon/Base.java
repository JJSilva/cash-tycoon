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
    int level = 1;        // highest level built
    int levelDroppers;    // how many droppers the highest level has (lower ones are full)
    int boosts;
    final Set<String> owned = new LinkedHashSet<>();

    Base(String id, String world, int x, int y, int z) {
        this.id = id; this.world = world; this.x = x; this.y = y; this.z = z;
    }

    boolean contains(String w, int bx, int by, int bz) {
        return world.equals(w) && Math.abs(bx - x) <= Settings.HALF && Math.abs(bz - z) <= Settings.HALF
                && by >= y; // all the way up, because levels keep being added
    }
    boolean overlaps(Base o) {
        return world.equals(o.world) && Math.abs(x - o.x) <= 2 * Settings.HALF && Math.abs(z - o.z) <= 2 * Settings.HALF;
    }
    void claim(UUID who, String name, long startingCash) {
        clear(); owner = who; ownerName = name; cash = startingCash;
    }
    void clear() { owner = null; ownerName = null; cash = 0; collector = 0; level = 1; levelDroppers = 0; boosts = 0; owned.clear(); }

    long income(Settings s) {
        long sum = 0;
        for (String u : owned) if (s.upgrades().containsKey(u)) sum = add(sum, s.upgrades().get(u).income());
        for (int l = 2; l <= level; l++)
            for (int i = 0; i < droppersOn(s, l); i++) sum = add(sum, dropperIncome(s, l, i));
        return scale(sum, 1.1, boosts);
    }

    // ---- levels ----

    int droppersOn(Settings s, int l) {
        int all = s.levels().slots().size();
        return l < 2 || l > level ? 0 : l < level ? all : Math.min(levelDroppers, all);
    }
    static long dropperPrice(Settings s, int l, int i) { return scale(s.levels().slots().get(i).price(), s.levels().priceGrowth(), l - 2); }
    static long dropperIncome(Settings s, int l, int i) { return scale(s.levels().slots().get(i).income(), s.levels().incomeGrowth(), l - 2); }

    /** Everything on the highest level is bought, so the next level (or an Overdrive) is for sale. */
    boolean readyForNext(Settings s) {
        if (owner == null) return false;
        return level == 1 ? owned.containsAll(s.upgrades().keySet()) : droppersOn(s, level) == s.levels().slots().size();
    }
    long nextPrice(Settings s) { return scale(scale(s.levels().floorPrice(), s.levels().priceGrowth(), level - 1), 1.15, boosts); }

    Buy buyDropper(Settings s) {
        if (owner == null || level < 2 || readyForNext(s)) return Buy.LOCKED;
        if (!pay(dropperPrice(s, level, levelDroppers))) return Buy.TOO_POOR;
        levelDroppers++;
        return Buy.OK;
    }
    Buy buyNext(Settings s, int maxLevel) {
        if (!readyForNext(s)) return Buy.LOCKED;
        if (!pay(nextPrice(s))) return Buy.TOO_POOR;
        if (level < maxLevel) { level++; levelDroppers = 0; } else boosts++;
        return Buy.OK;
    }
    private boolean pay(long price) {
        if (cash < price) return false;
        cash -= price;
        return true;
    }
    static long scale(long n, double growth, int times) {
        double v = n * Math.pow(growth, times);
        return v >= Long.MAX_VALUE ? Long.MAX_VALUE : times == 0 ? n : Math.round(v);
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
