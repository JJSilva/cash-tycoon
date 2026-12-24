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
        System.out.println(n + " checks passed");
    }
}
