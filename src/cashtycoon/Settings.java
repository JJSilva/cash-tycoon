package cashtycoon;

import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/** Config, parsed and checked up front so a typo is reported instead of breaking the game. */
record Settings(long startingCash, boolean pvp, String floor, Pos claim, Pos collector, Map<String, Upgrade> upgrades) {
    static final int HALF = 10, HEIGHT = 8;

    record Pos(int x, int y, int z) {
        static Pos parse(String s, String where) {
            try {
                String[] p = s.trim().split(",");
                if (p.length != 3) throw new NumberFormatException();
                Pos r = new Pos(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()));
                if (Math.abs(r.x) > HALF || Math.abs(r.z) > HALF || r.y < 0 || r.y > HEIGHT)
                    throw new IllegalArgumentException(where + ": " + s + " is outside the base");
                return r;
            } catch (NumberFormatException | NullPointerException e) {
                throw new IllegalArgumentException(where + ": expected x,y,z but got " + s);
            }
        }
        boolean padCovers(int px, int pz) { return Math.abs(px - x) <= 1 && Math.abs(pz - z) <= 1; }
    }
    record Box(Pos a, Pos b, String block) {}
    record Upgrade(String id, String name, long price, long income, String requires, Pos button, List<Box> build,
                   String dropItem, Pos dropFrom) {}

    static Settings load(ConfigurationSection c) {
        Pos claim = pad(c.getString("claim-pad"), "claim-pad");
        Pos collector = pad(c.getString("collector-pad"), "collector-pad");
        Map<String, Upgrade> ups = new LinkedHashMap<>();
        ConfigurationSection all = c.getConfigurationSection("upgrades");
        if (all == null || all.getKeys(false).isEmpty()) throw new IllegalArgumentException("upgrades: none found");
        for (String id : all.getKeys(false)) {
            String w = "upgrades." + id;
            ConfigurationSection u = all.getConfigurationSection(id);
            if (u == null) throw new IllegalArgumentException(w + ": is empty");
            long price = number(u, "price", w), income = number(u, "income", w);
            List<Box> build = new ArrayList<>();
            for (String line : u.getStringList("build")) {
                String[] p = line.trim().split("\\s+", 3);
                if (p.length != 3) throw new IllegalArgumentException(w + ".build: expected \"corner corner BLOCK\" but got " + line);
                Pos a = Pos.parse(p[0], w + ".build"), b = Pos.parse(p[1], w + ".build");
                build.add(new Box(new Pos(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z)),
                        new Pos(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)), p[2]));
            }
            String item = u.getString("drops.item");
            ups.put(id, new Upgrade(id, u.getString("name", id), price, income, u.getString("requires"),
                    pad(u.getString("button"), w + ".button"), List.copyOf(build), item,
                    item == null ? null : Pos.parse(u.getString("drops.from"), w + ".drops.from")));
        }
        for (Upgrade u : ups.values()) {
            Set<String> seen = new HashSet<>();
            for (Upgrade at = u; at.requires != null; ) {
                if (!seen.add(at.id)) throw new IllegalArgumentException("upgrades." + u.id + ": requires goes in a circle");
                Upgrade next = ups.get(at.requires);
                if (next == null) throw new IllegalArgumentException("upgrades." + at.id + ": requires unknown upgrade " + at.requires);
                at = next;
            }
        }
        Map<String, Pos> pads = new LinkedHashMap<>();
        pads.put("claim-pad", claim);
        pads.put("collector-pad", collector);
        ups.values().forEach(u -> pads.put("upgrades." + u.id + ".button", u.button));
        List<String> names = new ArrayList<>(pads.keySet());
        for (int i = 0; i < names.size(); i++)
            for (int j = i + 1; j < names.size(); j++) {
                Pos a = pads.get(names.get(i)), b = pads.get(names.get(j));
                if (Math.abs(a.x - b.x) <= 2 && Math.abs(a.z - b.z) <= 2)
                    throw new IllegalArgumentException(names.get(i) + " overlaps " + names.get(j));
            }
        return new Settings(number(c, "starting-cash", "config"), c.getBoolean("pvp-in-bases"),
                c.getString("floor", "SMOOTH_STONE"), claim, collector, Collections.unmodifiableMap(ups));
    }

    private static long number(ConfigurationSection c, String key, String where) {
        Object v = c.get(key);
        if (!(v instanceof Integer || v instanceof Long) || ((Number) v).longValue() < 0)
            throw new IllegalArgumentException(where + "." + key + ": expected a whole number, 0 or more, but got " + v);
        return ((Number) v).longValue();
    }

    private static Pos pad(String s, String where) {
        Pos p = Pos.parse(s, where);
        if (p.y != 0 || Math.abs(p.x) >= HALF || Math.abs(p.z) >= HALF)
            throw new IllegalArgumentException(where + ": the 3x3 pad must fit on the floor (y 0)");
        return p;
    }
}
