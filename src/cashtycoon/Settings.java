package cashtycoon;

import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/** Config, parsed and checked up front so a typo is reported instead of breaking the game. */
record Settings(long startingCash, boolean pvp, String floor, Pos claim, Pos collector, Map<String, Upgrade> upgrades,
                Levels levels, Ocean ocean, boolean turnCamera, List<String> warnings) {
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

    record Slot(long price, long income) {}
    record Look(String name, String block, String item) {}
    record Levels(long floorPrice, double priceGrowth, double incomeGrowth, Pos next, Pos elevator, String walls,
                  List<String> floors, List<Slot> slots, List<Look> looks) {
        Look look(int level, int i) { return looks.get(((level - 2) * slots.size() + i) % looks.size()); }
        String floor(int level) { return floors.get((level - 2) % floors.size()); }
    }

    /** How many of a block are in an ocean mine, and what each one pays. */
    record Ore(String block, int amount, long pays) {}
    record Ocean(String filler, List<Ore> ores) {
        long pays(String block) { for (Ore o : ores) if (o.block.equals(block)) return o.pays; return 0; }
    }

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
        Levels levels = levels(c.getConfigurationSection("levels"));
        // Only warn here: an older customized config may already use these spots.
        List<String> warnings = new ArrayList<>();
        pads.put("levels.next-level-pad", levels.next);
        pads.put("levels.elevator-pad", levels.elevator);
        for (String extra : List.of("levels.next-level-pad", "levels.elevator-pad"))
            pads.forEach((name, p) -> {
                Pos e = pads.get(extra);
                if (!name.equals(extra) && Math.abs(e.x - p.x) <= 2 && Math.abs(e.z - p.z) <= 2)
                    warnings.add(extra + " overlaps " + name + ". Move one of them.");
            });
        pads.forEach((name, p) -> {
            if (p.x - 1 <= Layout.STAIR_X2 && p.z + 1 >= Layout.STAIR_Z - 5 && p.z - 1 <= Layout.STAIR_Z)
                warnings.add(name + " is where the stairs go (x -9 to -8, z -3 to 2). Move it.");
        });
        return new Settings(number(c, "starting-cash", "config"), c.getBoolean("pvp-in-bases"),
                c.getString("floor", "SMOOTH_STONE"), claim, collector, Collections.unmodifiableMap(ups),
                levels, ocean(c.getConfigurationSection("ocean-mine")), c.getBoolean("velodrome-turn-camera", true), warnings);
    }

    private static Levels levels(ConfigurationSection c) {
        if (c == null) throw new IllegalArgumentException("levels: section is missing");
        List<Slot> slots = new ArrayList<>();
        for (Map<?, ?> m : c.getMapList("droppers")) {
            if (!(m.get("price") instanceof Integer p) || !(m.get("income") instanceof Integer i) || p < 0 || i < 0)
                throw new IllegalArgumentException("levels.droppers: each needs a whole number price and income, got " + m);
            slots.add(new Slot(p, i));
        }
        if (slots.isEmpty() || slots.size() > Layout.DROPPER_X.length)
            throw new IllegalArgumentException("levels.droppers: need 1 to " + Layout.DROPPER_X.length + " droppers");
        List<Look> looks = new ArrayList<>();
        for (String line : c.getStringList("looks")) {
            String[] p = line.trim().split("\\s+");
            if (p.length != 3) throw new IllegalArgumentException("levels.looks: expected \"Name BLOCK ITEM\" but got " + line);
            looks.add(new Look(p[0], p[1], p[2]));
        }
        List<String> floors = c.getStringList("floors");
        if (looks.isEmpty() || floors.isEmpty()) throw new IllegalArgumentException("levels: looks and floors can't be empty");
        return new Levels(number(c, "floor-price", "levels"), growth(c, "price-growth"), growth(c, "income-growth"),
                pad(c.getString("next-level-pad"), "levels.next-level-pad"), pad(c.getString("elevator-pad"), "levels.elevator-pad"),
                c.getString("walls", "GLASS"), List.copyOf(floors), List.copyOf(slots), List.copyOf(looks));
    }
    private static Ocean ocean(ConfigurationSection c) {
        if (c == null) throw new IllegalArgumentException("ocean-mine: section is missing");
        String filler = c.getString("filler", "STONE").toUpperCase(Locale.ROOT);
        List<Ore> ores = new ArrayList<>();
        int total = 0;
        for (Map<?, ?> m : c.getMapList("ores")) {
            String block = String.valueOf(m.get("block")).toUpperCase(Locale.ROOT);
            if (!(m.get("amount") instanceof Integer n) || n < 0 || n > OceanMine.BLOCKS || !(m.get("pays") instanceof Integer || m.get("pays") instanceof Long) || ((Number) m.get("pays")).longValue() < 0)
                throw new IllegalArgumentException("ocean-mine.ores: each needs a block, and a whole number amount and pays, got " + m);
            if (block.equals(filler) || ores.stream().anyMatch(o -> o.block.equals(block))) throw new IllegalArgumentException("ocean-mine: " + block + " is there twice");
            ores.add(new Ore(block, n, ((Number) m.get("pays")).longValue()));
            total += n;
            if (total > OceanMine.BLOCKS) throw new IllegalArgumentException("ocean-mine.ores: the amounts add up to more than " + OceanMine.BLOCKS);
        }
        return new Ocean(filler, List.copyOf(ores));
    }
    private static double growth(ConfigurationSection c, String key) {
        double g = c.getDouble(key, -1);
        if (!(g >= 1 && g <= 10)) throw new IllegalArgumentException("levels." + key + ": expected a number from 1 to 10");
        return g;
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
