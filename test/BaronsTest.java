package cashtycoon;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
/** Single rules, then hundreds of whole games played by the computer with the books checked after every move. */
public class BaronsTest {
    static int n;
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); n++; }
    static void no(Runnable r, String why) { try { r.run(); } catch (Barons.No e) { check(e.getMessage().contains(why), "wanted '" + why + "' but got '" + e.getMessage() + "'"); return; } throw new AssertionError("allowed: " + why); }
    static Barons game(int players) { Barons b = new Barons(new Random(5)); for (int i = 0; i < players; i++) b.join(new UUID(0, i), "P" + i); b.start(); return b; }
    static void go(Barons b, int d1, int d2) { b.d1 = d1; b.d2 = d2; b.move(); if (b.phase == Barons.Phase.MOVING) b.land(); }
    static void give(Barons b, int s, int... places) { for (int i : places) b.owner[i] = s; }

    public static void main(String[] x) throws Exception {
        check(Barons.SIZE == 36 && Barons.SPACES.get(Barons.BRIG).kind() == Barons.Kind.BRIG, "the board");
        for (int d = 0; d < 7; d++) check(Barons.district(d).size() == 3, "district " + d);
        Set<String> spots = new HashSet<>();
        for (int i = 0; i < 36; i++) {
            int[] c = BaronsTable.cell(i), o = BaronsTable.cell((i + 1) % 36);
            check(spots.add(c[0] + "," + c[1]) && Math.abs(c[0] - o[0]) + Math.abs(c[1] - o[1]) == 1, "spaces follow each other around the board at " + i);
            double[] in = BaronsTable.spot(i, 2.5, 4.5), out = BaronsTable.spot(i, 2.5, 0.5);
            if (i % 18 != 0 && i % 18 != 11) check(Math.hypot(in[0] - BaronsTable.CX, in[1] - BaronsTable.CZ) < Math.hypot(out[0] - BaronsTable.CX, out[1] - BaronsTable.CZ), "inside edge at " + i);
        }
        for (int k = 1; k <= 6; k++) { int dots = 0; for (int p = 0; p < 7; p++) for (int q = 0; q < 7; q++) if (BaronsTable.dot(k, p, q)) dots++; check(dots == k, "die shows " + k + ", not " + dots); }
        // Buying, rent and sets
        Barons b = game(2);
        no(() -> b.roll(1), "isn't your turn"); no(() -> b.buy(0), "right now");
        go(b, 1, 2); check(b.phase == Barons.Phase.BUY && b.now().at == 3, "for sale");
        b.buy(0); check(b.owner[3] == 0 && b.seats.get(0).cash == 1920, "bought"); b.endTurn(0); check(b.turn == 1, "next player");
        go(b, 1, 2); check(b.seats.get(1).cash == 1994 && b.seats.get(0).cash == 1926, "rent of 6");
        b.endTurn(1); give(b, 0, 1, 4); check(b.rent(3) == 12, "a whole district doubles the rent");
        b.build(0, 3); check(b.rent(3) == 30 && b.seats.get(0).cash == 1876, "a cabin"); no(() -> b.build(0, 3), "evenly"); no(() -> b.pawn(0, 1), "Sell the buildings"); no(() -> b.sell(0, 1), "nothing to sell");
        b.build(0, 1); b.build(0, 4); for (int l = 2; l <= 5; l++) for (int i : new int[]{1, 3, 4}) b.build(0, i); check(b.level[4] == 5 && b.rent(4) == 360 && b.towersLeft() == 7 && b.cabinsLeft() == 30, "towers"); no(() -> b.build(0, 1), "already has");
        b.sell(0, 1); no(() -> b.sell(0, 1), "evenly");
        // Ferries and works
        Barons f = game(3); give(f, 1, 5); check(f.rent(5) == 40, "1 ferry"); give(f, 1, 16, 27); check(f.rent(5) == 220, "3 ferries");
        give(f, 1, 7); f.d1 = 3; f.d2 = 4; check(f.rent(7) == 35, "1 works"); give(f, 1, 21); check(f.rent(7) == 84, "2 works"); f.pawned[7] = true; check(f.rent(7) == 0, "pawned");
        // Doubles, the Brig, passing Home Port
        Barons d = game(2); d.now().at = 18 - 4; go(d, 2, 2); d.endTurn(0); check(d.turn == 0 && d.phase == Barons.Phase.ROLL, "doubles go again");
        d.now().at = 9; go(d, 1, 1); d.endTurn(0); d.d1 = d.d2 = 4; d.move(); check(d.now().brig == 3 && d.now().at == 11 && d.phase == Barons.Phase.END, "three doubles"); d.endTurn(0); check(d.turn == 1, "no extra turn from the Brig");
        d.now().at = 34; int had = d.now().cash; go(d, 1, 1); check(d.now().at == 0 && d.now().cash == had + 250, "salary"); d.again = false; d.endTurn(1);
        go(d, 1, 2); check(d.now().brig == 2 && d.now().at == 11, "stays in"); d.endTurn(0); d.again = false; d.now().at = 12; go(d, 2, 4); d.endTurn(1);
        go(d, 1, 2); d.endTurn(0); d.now().at = 12; go(d, 2, 4); d.endTurn(1); had = d.now().cash; go(d, 3, 4); check(d.now().brig == 0 && d.now().at == 18 && d.now().cash == had - 75, "third try pays and moves");
        d.endTurn(0); d.again = false; d.now().at = 20; go(d, 4, 5); check(d.now().at == 11 && d.now().brig == 3, "storm"); d.endTurn(1); d.now().at = 12; go(d, 2, 4); d.endTurn(0); d.payFine(1); check(d.now().brig == 0, "fine"); no(() -> d.payFine(1), "aren't in");
        d.now().brig = 2; no(() -> d.usePass(1), "favor"); d.now().passes = 1; d.usePass(1); check(d.now().passes == 0 && d.now().brig == 0, "favor");
        // Auctions
        Barons a = game(3); go(a, 1, 2); a.auction(0); check(a.asking == 1, "next player starts"); a.bid(1, 20); no(() -> a.bid(2, 20), "more than"); no(() -> a.bid(2, 9999), "don't have"); a.bid(2, 30); a.passBid(0); a.passBid(1); check(a.owner[3] == 2 && a.seats.get(2).cash == 1970 && a.phase == Barons.Phase.END, "auction won");
        a.endTurn(0); go(a, 1, 3); a.auction(1); a.passBid(2); a.passBid(0); a.bid(1, 1); check(a.owner[4] == 1 && a.seats.get(1).cash == 1999, "last one left can still bid"); a.endTurn(1); go(a, 2, 4); a.auction(2); a.passBid(0); a.passBid(1); a.passBid(2); check(a.owner[6] == -1, "nobody wanted it");
        // Trading
        a.endTurn(2); give(a, 0, 8); a.propose(new Barons.Offer(0, 2, List.of(8), List.of(3), 50)); no(() -> a.roll(0), "trade"); no(() -> a.answer(1, true), "no trade"); a.answer(2, true); check(a.owner[8] == 2 && a.owner[3] == 0 && a.seats.get(0).cash == 1950, "trade");
        no(() -> a.propose(new Barons.Offer(0, 2, List.of(8), List.of(), 0)), "doesn't own"); no(() -> a.propose(new Barons.Offer(0, 2, List.of(3), List.of(), 9999)), "doesn't have"); a.propose(new Barons.Offer(0, 1, List.of(3), List.of(4), -20)); a.answer(0, false); check(a.owner[3] == 0 && a.offer == null, "taken back");
        // Debt and going broke
        Barons k = game(3); give(k, 1, 33, 34, 35); for (int i : new int[]{33, 34, 35}) k.level[i] = 5; give(k, 0, 5, 9); k.now().cash = 100; k.now().at = 30; go(k, 1, 4); check(k.phase == Barons.Phase.DEBT && k.debt == 1620, "can't pay");
        no(() -> k.pay(0), "more"); no(() -> k.endTurn(0), "right now"); k.pawn(0, 5); check(k.now().cash == 190, "pawned"); k.giveUp(0); check(k.seats.get(0).out && k.owner[5] == 1 && k.pawned[5] && k.seats.get(1).cash == 2190 && k.turn == 1, "everything goes to the creditor");
        k.giveUp(1); check(k.phase == Barons.Phase.OVER && k.turn == 2 && k.owner[35] == -1 && k.level[35] == 0, "last one wins");

        int games = 600, over = 0, longest = 0; long total = 0, moves = 0;
        int[] wins = new int[6];
        for (int g = 0; g < games; g++) {
            int players = 2 + g % 5;
            Barons s = new Barons(new Random(g));
            List<String> said = new ArrayList<>(); s.log = said::add;
            for (int i = 0; i < players; i++) s.join(null, "C" + i);
            s.start();
            for (int m = 0; s.playing() && s.turns < 2000; m++) {
                long before = books(s); int was = said.size();
                s.think(); moves++;
                check(said.size() - was < 30, "no endless moves");
                check(s.cabinsLeft() >= -12 && s.towersLeft() >= 0, "buildings");
                for (int p = 0; p < players; p++) check(s.seats.get(p).cash >= 0 && s.seats.get(p).at < 36, "game " + g + ": nobody below zero");
                for (int i = 0; i < 36; i++) check(s.owner[i] < players && (s.owner[i] < 0 || Barons.SPACES.get(i).forSale() && !s.seats.get(s.owner[i]).out) && (s.level[i] == 0 || s.wholeDistrict(s.owner[i], i) && !s.pawned[i]), "game " + g + ": who owns what");
                List<String> now = said.subList(was, said.size());
                if (now.stream().anyMatch(t -> t.contains("made the trade") || t.contains("bids")) && now.stream().noneMatch(t -> t.contains(" won "))) check(before == books(s), "trades and bids don't make money");
                if (m % 97 == 0 && s.offer == null) { // through a save file and back
                    YamlConfiguration c = new YamlConfiguration(); s.save(c); String t = c.saveToString(); YamlConfiguration e = new YamlConfiguration(); e.loadFromString(t);
                    YamlConfiguration again = new YamlConfiguration(); Barons.load(e, new Random()).save(again); check(again.saveToString().equals(t), "saving");
                }
            }
            if (!s.playing()) { over++; longest = Math.max(longest, s.turns); total += s.turns; check(s.seats.stream().filter(q -> !q.out).count() == 1, "one winner"); wins[s.turn]++; }
        }
        System.out.println(games + " games of Block Barons: " + over + " played to the end in " + total / Math.max(1, over) + " turns on average, longest " + longest + ", " + moves + " moves; wins by seat " + Arrays.toString(wins));
        check(over > games * 9 / 10, "games end");
        System.out.println(n + " Block Barons checks passed");
    }
    static long books(Barons s) { return s.seats.stream().mapToLong(p -> p.cash).sum(); }
}
