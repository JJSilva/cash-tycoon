package cashtycoon;
import java.io.File;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
public class RulesTest {
    static int n;
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); n++; }
    static long wait(Base b, Settings s, long price) {
        long need = Math.max(0, price - b.cash), inc = b.income(s), secs = (need + inc - 1) / inc;
        b.cash += secs * inc;
        return secs;
    }
    static void rejects(String key, Object v, String msg) throws Exception {
        YamlConfiguration c = new YamlConfiguration(); c.load(new File("resources/config.yml")); c.set(key, v);
        try { Settings.load(c); } catch (IllegalArgumentException e) { check(e.getMessage().contains(msg), e.getMessage()); return; }
        throw new AssertionError("accepted bad " + key);
    }
    public static void main(String[] x) throws Exception {
        YamlConfiguration c = new YamlConfiguration(); c.load(new File("resources/config.yml"));
        Settings s = Settings.load(c);
        check(s.upgrades().size() == 5, "five upgrades");
        List<Settings.Pos> pads = new ArrayList<>(List.of(s.claim(), s.collector()));
        s.upgrades().values().forEach(u -> pads.add(u.button()));
        for (var u : s.upgrades().values()) for (var b : u.build()) for (var p : pads)
            check(b.b().x() < p.x()-1 || b.a().x() > p.x()+1 || b.b().z() < p.z()-1 || b.a().z() > p.z()+1, u.id() + " covers a pad");
        Base b = new Base("a", "w", 0, 64, 0);
        var up = s.upgrades();
        check(b.buy(up.get("dropper1")) == Base.Buy.LOCKED, "unclaimed can't buy");
        b.claim(UUID.randomUUID(), "T", s.startingCash());
        check(b.buy(up.get("dropper2")) == Base.Buy.LOCKED, "order enforced");
        check(b.buy(up.get("dropper1")) == Base.Buy.OK, "first is free");
        check(b.buy(up.get("dropper1")) == Base.Buy.OWNED, "no double buy");
        for (int i = 0; i < 29; i++) b.earn(s);
        check(b.collect() == 29 && b.collect() == 0, "collect once");
        check(b.buy(up.get("dropper2")) == Base.Buy.TOO_POOR && b.cash == 29, "29 is not 30");
        b.earn(s); b.collect();
        check(b.buy(up.get("dropper2")) == Base.Buy.OK && b.cash == 0, "30 buys it");
        int sec = 30;
        for (String id : List.of("walls", "dropper3", "vault")) { do { b.earn(s); b.collect(); sec++; } while (b.buy(up.get(id)) != Base.Buy.OK); }
        check(b.income(s) == 40, "final income"); System.out.println("seconds of income to buy everything: " + sec);
        check(Base.add(Long.MAX_VALUE, 5) == Long.MAX_VALUE, "no overflow");
        check(b.overlaps(new Base("b","w",20,64,0)) && !b.overlaps(new Base("b","w",21,64,0)), "spacing");
        // Levels
        check(s.warnings().isEmpty(), "default layout has no conflicts: " + s.warnings());
        List<Settings.Pos> up2 = new ArrayList<>(List.of(Layout.COLLECTOR, Layout.NEXT, Layout.ELEVATOR));
        for (int i = 0; i < 4; i++) up2.add(Layout.dropperPad(i));
        for (int i = 0; i < up2.size(); i++) for (int j = i + 1; j < up2.size(); j++)
            check(Math.abs(up2.get(i).x() - up2.get(j).x()) > 2 || Math.abs(up2.get(i).z() - up2.get(j).z()) > 2, "level pads overlap");
        check(b.readyForNext(s) && b.level == 1, "level 2 for sale after the ground floor");
        check(b.buyDropper(s) == Base.Buy.LOCKED, "no level droppers on the ground");
        long total = sec; StringBuilder pace = new StringBuilder("seconds per level:");
        while (b.level < 63) {
            long start = total;
            total += wait(b, s, b.nextPrice(s)); check(b.buyNext(s, 63) == Base.Buy.OK, "level");
            check(b.buyNext(s, 63) == Base.Buy.LOCKED, "must fill the level first");
            for (int i = 0; i < 4; i++) { total += wait(b, s, Base.dropperPrice(s, b.level, i)); long was = b.income(s); check(b.buyDropper(s) == Base.Buy.OK && b.income(s) > was, "dropper"); }
            if (b.level <= 12 || b.level % 10 == 0) pace.append(" L").append(b.level).append("=").append(total - start);
        }
        System.out.println(pace); System.out.println("hours to level 63: " + total / 3600);
        for (int i = 0; i < 200; i++) { b.cash = Long.MAX_VALUE; long was = b.income(s); check(b.buyNext(s, 63) == Base.Buy.OK && b.level == 63 && b.income(s) >= was && b.nextPrice(s) > 0, "overdrive " + i); }
        check(CashTycoon.money(999_999).equals("999,999") && CashTycoon.money(1_250_000).equals("1.25M") && CashTycoon.money(Long.MAX_VALUE).equals("9.22Qi"), "money text");
        b.clear(); check(b.level == 1 && b.boosts == 0, "reset clears levels");
        rejects("levels.price-growth", 0.5, "1 to 10");
        rejects("levels.droppers", List.of(), "1 to 4");
        rejects("levels.looks", List.of("Bad"), "Name BLOCK ITEM");
        rejects("upgrades.walls.price", "lots", "whole number");
        rejects("upgrades.walls.requires", "nope", "unknown upgrade");
        rejects("upgrades.dropper1.requires", "vault", "circle");
        rejects("upgrades.walls.button", "0,0,3", "overlaps");
        rejects("upgrades.walls.button", "50,0,3", "outside");
        rejects("upgrades.walls.build", List.of("1,1,1 STONE"), "expected");
        track();
        System.out.println(n + " checks passed");
    }

    static void track() throws Exception {
        double lap = 0, steepest = 0, flattest = 90;
        for (double at = 0; at < Velodrome.EDGE; at += 0.05) {
            var a = Velodrome.spot(at, 0.2); var b = Velodrome.spot(at + 0.05, 0.2); var in = Velodrome.spot(at, 0);
            lap += Math.hypot(a.x() - b.x(), a.z() - b.z());
            steepest = Math.max(steepest, Math.toDegrees(a.bank())); flattest = Math.min(flattest, Math.toDegrees(a.bank()));
            var top = Velodrome.spot(at, Velodrome.widthAt(at));
            double wide = Math.sqrt(Math.pow(top.x() - in.x(), 2) + Math.pow(top.y() - in.y(), 2) + Math.pow(top.z() - in.z(), 2));
            if (Math.abs(wide - 7) > 1e-6) throw new AssertionError("track is " + wide + " wide at " + at);
            if (Math.abs((b.x() - a.x()) * a.tx() + (b.z() - a.z()) * a.tz() - Math.hypot(a.x() - b.x(), a.z() - b.z())) > 1e-3) throw new AssertionError("wrong way at " + at);
        }
        check(Math.abs(lap - 250) < 0.05, "a lap is 250 m, not " + lap);
        check(Math.abs(steepest - 45) < 0.01 && Math.abs(flattest - 13) < 0.01, "banking");
        // The smooth line bikes follow has to match the blocks, and riders need clear air above it.
        double worst = 0;
        for (double at = 0; at < Velodrome.EDGE; at += 0.25) for (double lane = Ride.LOWEST; lane <= Ride.HIGHEST; lane += 0.05) {
            var p = Velodrome.spot(at, lane * Velodrome.widthAt(at));
            int x = (int) Math.floor(p.x() + 0.5), z = (int) Math.floor(p.z() + 0.5), y = 0;
            while (!open(Velodrome.blockAt(x, y + 1, z))) y++;
            double top = y - (Velodrome.blockAt(x, y, z).endsWith("[type=bottom]") ? 0.5 : 0);
            worst = Math.max(worst, Math.abs(top - p.y()));
            for (int up = 1; up <= 3; up++) if (!open(Velodrome.blockAt(x, y + up, z))) throw new AssertionError("blocked at " + x + "," + z);
        }
        System.out.printf("blocks are within %.2f of the smooth track%n", worst);
        check(worst < 1.3, "blocks follow the track");
        // You can walk in from outside to the infield without jumping.
        double was = 0;
        for (int z = Velodrome.HZ; z >= 0; z--) {
            int y = 0;
            while (!open(Velodrome.blockAt(1, y + 1, z))) y++;
            double top = y - (Velodrome.blockAt(1, y, z).endsWith("[type=bottom]") ? 0.5 : 0);
            check(top - was <= 0.5, "step of " + (top - was) + " at z " + z); was = top;
        }
        String old = Shop.with("houses:\n  tent: 5\n\nbuildings:\n    lake: 1 # mine\n\n    castle: 2\n\n# rides\nvehicles:\n  jetski: 3\n", "buildings", "velodrome", 9);
        check(old != null && old.contains("    castle: 2\n    velodrome: 9\n\n# rides\n") && Shop.with(old, "buildings", "velodrome", 9) == null, "adding the velodrome to an old shop");
        check(Shop.with(old, "vehicles", "car", 7).endsWith("  jetski: 3\n  car: 7\n"), "adding a car to an old shop");
        String prices = java.nio.file.Files.readString(java.nio.file.Path.of("resources/shop.yml"));
        for (Vehicles.Kind k : Vehicles.Kind.values()) {
            check(prices.contains("\n  " + k.name().toLowerCase(java.util.Locale.ROOT) + ": "), k + " has a price");
            if (k.wheels == null) continue;
            for (Vehicles.Part p : k.parts) {
                check(org.bukkit.Material.getMaterial(p.block()) != null, k + " is made of real blocks");
                check(p.spin() == null || p.y() == k.wheels.wheel(), k + " stands on its wheels");
            }
        }
        check(Shop.with("houses:\n  tent: 5\n", "buildings", "velodrome", 9) == null && Shop.with("buildings: {}\n", "buildings", "velodrome", 9) == null, "leaving an unusual shop alone");
        YamlConfiguration conf = new YamlConfiguration(); conf.load(new File("resources/config.yml"));
        Settings.Ocean sea = Settings.load(conf).ocean();
        check(sea.pays("DIAMOND_ORE") == 1_000_000 && sea.pays("IRON_ORE") == 100_000 && sea.pays("COAL_ORE") == 10_000 && sea.pays("STONE") == 0, "what ores pay");
        List<String> mix = OceanMine.mix(sea, new Random(1));
        check(mix.size() == 8000 && sea.filler().equals("STONE"), "an ocean mine is full");
        for (Settings.Ore o : sea.ores()) check(Collections.frequency(mix, o.block()) == o.amount(), o.block() + " count");
        System.out.println("a whole ocean mine pays $" + sea.ores().stream().mapToLong(o -> o.amount() * o.pays()).sum());
        check(OceanMine.inside(0, -10, 63, -10) && OceanMine.inside(0, 9, 82, 9) && !OceanMine.inside(0, 9, 62, 9) && !OceanMine.inside(0, 10, 70, 0) && !OceanMine.inside(1, 0, 70, 0) && OceanMine.inside(1, 512, 70, 0), "whose ore is whose");
        rejects("ocean-mine", null, "missing"); rejects("ocean-mine.filler", "coal_ore", "twice");
        rejects("ocean-mine.ores", List.of(Map.of("block", "COAL_ORE", "amount", 8001, "pays", 1)), "whole number");
        rejects("ocean-mine.ores", List.of(Map.of("block", "COAL_ORE", "amount", 8000, "pays", 1), Map.of("block", "IRON_ORE", "amount", 1, "pays", 1)), "more than 8000");
        Cells few = new Cells(3, 2); Canvas.Cell low = new Canvas.Cell(2, -1, 1), high = new Canvas.Cell(0, 5, 0);
        few.put(high, "stone"); few.put(low, "dirt"); few.put(low, "sand");
        check(few.size() == 2 && few.get(low).equals("sand") && few.at(3, -1, 1) == null && few.at(0, 9, 0) == null && List.copyOf(few.keySet()).equals(List.of(low, high)), "blocks are kept bottom first");
        for (var e : few.entrySet()) e.setValue(e.getValue() + "!");
        check(few.get(high).equals("stone!") && few.remove(high).equals("stone!") && few.remove(high) == null && few.size() == 1, "changing and removing blocks");
        Canvas shape = new Canvas(5, 3);
        for (int turn = 0; turn < 4; turn++) for (int i = 0; i < 15; i++) {
            var at = new Canvas.Cell(i % 5, 2, i / 5); var site = new Builder.Site("x", shape, null, 40, 60, -30, turn);
            var spot = site.spot(at.x(), at.y(), at.z());
            check(site.cell(spot.x(), spot.y(), spot.z()).equals(at), "finding a block of the plan again, turned " + turn);
        }
        var other = new Velodrome("b", "w", 113, 64, 0); var v = new Velodrome("a", "w", 0, 64, 0);
        check(!v.overlaps(other) && v.overlaps(new Velodrome("b", "w", 112, 64, 0)), "velodrome spacing");
        check(v.overlaps(new Base("b", "w", 66, 0, 0)) && !v.overlaps(new Base("b", "w", 67, 0, 0)), "base spacing");

        Ride r = new Ride(0);
        for (int i = 0; i < 20 * 120; i++) { r.tick(true, false, false, false, false); if (r.lane < Ride.LOWEST || r.lane > Ride.HIGHEST) throw new AssertionError("left the track"); }
        check(r.laps >= 5 && r.speed <= Ride.CRUISE + 1e-9 && r.speed > 14, "steady laps: " + r.laps + " at " + r.speed);
        System.out.println("cruising lap " + Ride.time(r.bestTicks) + ", " + r.mph() + " mph");
        check(Math.abs(r.lastTicks / 20.0 - 250 / Ride.CRUISE) < 1, "lap time fits the speed");
        double v0 = r.speed; for (int i = 0; i < 40; i++) r.tick(false, false, false, true, false);
        check(r.speed < v0 && r.lane > 0.5, "climbing costs speed");
        double v1 = r.speed; for (int i = 0; i < 20; i++) r.tick(false, false, true, false, false);
        check(r.speed > v1, "diving gains speed");
        for (int i = 0; i < 100; i++) r.tick(false, true, false, false, false);
        check(r.speed == 0, "brakes stop the bike");
    }
    static boolean open(String block) { return block.equals("air") || block.startsWith("light["); }
}
