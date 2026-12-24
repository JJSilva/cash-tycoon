package cashtycoon;
import java.io.File;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
public class RulesTest {
    static int n;
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); n++; }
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
        rejects("upgrades.walls.price", "lots", "whole number");
        rejects("upgrades.walls.requires", "nope", "unknown upgrade");
        rejects("upgrades.dropper1.requires", "vault", "circle");
        rejects("upgrades.walls.button", "0,0,3", "overlaps");
        rejects("upgrades.walls.button", "50,0,3", "outside");
        rejects("upgrades.walls.build", List.of("1,1,1 STONE"), "expected");
        System.out.println(n + " checks passed");
    }
}
