package cashtycoon;

import java.util.*;
import java.util.function.Consumer;
import org.bukkit.configuration.ConfigurationSection;

/** The rules of Block Barons, a property-trading board game. Nothing here knows about the world, so whole games can be tested without one. */
final class Barons {
    enum Kind { PORT, PLACE, FERRY, WORKS, BOTTLE, TOLL, BRIG, BAY, STORM }
    /** Places belong to a district, 0 to 6. For a toll, the price is what you pay. */
    record Space(String name, Kind kind, int price, int district) { boolean forSale() { return kind == Kind.PLACE || kind == Kind.FERRY || kind == Kind.WORKS; } }

    static final int START = 2000, SALARY = 250, FINE = 75, TOP = 5, MOST = 6, BRIG = 11;
    static final String[] DISTRICTS = {"Driftwood", "Clover", "Lantern", "Copper", "Frost", "Ember", "Sky"};
    private static final int[] BUILD = {50, 75, 100, 125, 150, 175, 200}, GROWTH = {1, 5, 13, 28, 36, 45}, FERRY = {0, 40, 100, 220};

    private static Space place(String n, int price, int d) { return new Space(n, Kind.PLACE, price, d); }
    private static Space other(String n, Kind k, int price) { return new Space(n, k, price, -1); }
    static final List<Space> SPACES = List.of(
            other("Home Port", Kind.PORT, 0), place("Driftwood Row", 80, 0), other("Message in a Bottle", Kind.BOTTLE, 0), place("Barnacle Lane", 80, 0),
            place("Pebble Steps", 100, 0), other("Gull Ferry", Kind.FERRY, 180), place("Clover Bend", 120, 1), other("Windmill Works", Kind.WORKS, 160),
            place("Beehive Yard", 120, 1), place("Turtle Green", 140, 1), other("Message in a Bottle", Kind.BOTTLE, 0),
            other("The Brig", Kind.BRIG, 0), place("Lantern Alley", 160, 2), place("Mushroom Cellar", 160, 2), other("Message in a Bottle", Kind.BOTTLE, 0),
            place("Old Well Court", 180, 2), other("Dolphin Ferry", Kind.FERRY, 180), other("Harbor Toll", Kind.TOLL, 120),
            other("Calm Bay", Kind.BAY, 0), place("Copperwind Street", 200, 3), place("Fox Crossing", 200, 3), other("Tidewater Works", Kind.WORKS, 160),
            place("Cactus Gate", 230, 3), place("Frostpine Ridge", 250, 4), other("Message in a Bottle", Kind.BOTTLE, 0), place("Bellmaker Hill", 250, 4),
            place("Icicle Arcade", 280, 4), other("Moonlight Ferry", Kind.FERRY, 180), place("Ember Bridge", 310, 5),
            other("Storm!", Kind.STORM, 0), place("Smelter Square", 310, 5), place("Obsidian Stairs", 340, 5), other("Lighthouse Toll", Kind.TOLL, 180),
            place("Stargazer Deck", 380, 6), place("Beacon Heights", 400, 6), place("Skyglass Tower", 450, 6));
    static final int SIZE = SPACES.size();

    private enum Does { GAIN, PAY, GO, STEP, BRIG, PASS, EACH, REPAIR, FERRY }
    private record Card(String text, Does does, int n) {}
    private static final List<Card> CARDS = List.of(
            new Card("You find a chest washed up on the sand. Collect $150.", Does.GAIN, 150),
            new Card("A parrot repeats your secret recipe and it sells. Collect $60.", Does.GAIN, 60),
            new Card("Your pumpkin wins the harbor fair. Collect $100.", Does.GAIN, 100),
            new Card("Someone returns your lost fishing rod, with fish. Collect $30.", Does.GAIN, 30),
            new Card("A museum buys your old map. Collect $200.", Does.GAIN, 200),
            new Card("A creeper found your shed. Pay $90.", Does.PAY, 90),
            new Card("Your boat has a hole in it. Pay $50.", Does.PAY, 50),
            new Card("You bet on the slow turtle. Pay $120.", Does.PAY, 120),
            new Card("A goat ate your paperwork. Pay $25.", Does.PAY, 25),
            new Card("The wind is behind you. Sail to Home Port.", Does.GO, 0),
            new Card("You're invited to a party at Skyglass Tower. Go there.", Does.GO, 35),
            new Card("Fresh honey at Beehive Yard! Go there.", Does.GO, 8),
            new Card("You dropped your hat. Go back 3 spaces.", Does.STEP, -3),
            new Card("A dolphin gives you a push. Go forward 2 spaces.", Does.STEP, 2),
            new Card("Catch the next ferry.", Does.FERRY, 0),
            new Card("Caught fishing in the mayor's pond. Go to the Brig.", Does.BRIG, 0),
            new Card("The guard owes you a favor. Keep this to leave the Brig free.", Does.PASS, 0),
            new Card("It's your birthday! Collect $40 from everyone.", Does.EACH, 40),
            new Card("Termites! Pay $30 for each cabin and $120 for each tower.", Does.REPAIR, 30));

    enum Phase { LOBBY, ROLL, MOVING, BUY, AUCTION, DEBT, END, OVER }
    static final class Seat {
        final UUID id; final String name; // no id means the computer is playing
        int cash = START, at, brig, passes; boolean out;
        Seat(UUID id, String name) { this.id = id; this.name = name; }
    }
    /** What one player gives and gets. Cash goes from `from` to `to`, or the other way if it is negative. */
    record Offer(int from, int to, List<Integer> give, List<Integer> get, int cash) {}
    /** Something the rules don't allow right now. The message is for the player. */
    static final class No extends RuntimeException { No(String why) { super(why, null, false, false); } }

    final List<Seat> seats = new ArrayList<>();
    final int[] owner = new int[SIZE], level = new int[SIZE];
    final boolean[] pawned = new boolean[SIZE];
    Phase phase = Phase.LOBBY;
    int turn, d1 = 1, d2 = 1, doubles, debt, creditor = -1, high, highest = -1, asking, turns;
    boolean again;
    Offer offer;
    private final Set<Integer> bidders = new TreeSet<>();
    private final Deque<Integer> deck = new ArrayDeque<>();
    private boolean offered; // the computer makes at most one offer a turn
    final Random random;
    Consumer<String> log = s -> {};
    /** How the dice are thrown, so the board can show them rolling first. */
    Consumer<Integer> thrower = this::roll;

    Barons(Random random) { this.random = random; Arrays.fill(owner, -1); }

    // ---- looking things up ----

    private static void need(boolean ok, String why) { if (!ok) throw new No(why); }
    private void turnOf(int s, Phase... in) {
        need(offer == null, "Waiting for an answer to a trade.");
        need(s == turn && phase != Phase.LOBBY && phase != Phase.OVER, "It isn't your turn.");
        need(Arrays.asList(in).contains(phase), "You can't do that right now.");
    }
    Seat now() { return seats.get(turn); }
    int seatOf(UUID id) { for (int i = 0; i < seats.size(); i++) if (id.equals(seats.get(i).id)) return i; return -1; }
    boolean playing() { return phase != Phase.LOBBY && phase != Phase.OVER; }
    /** Whose answer the game needs next. */
    int waitingFor() { return offer != null ? offer.to : phase == Phase.AUCTION ? asking : turn; }
    static List<Integer> district(int d) { List<Integer> out = new ArrayList<>(); for (int i = 0; i < SIZE; i++) if (SPACES.get(i).kind == Kind.PLACE && SPACES.get(i).district == d) out.add(i); return out; }
    boolean wholeDistrict(int s, int i) { return SPACES.get(i).kind == Kind.PLACE && district(SPACES.get(i).district).stream().allMatch(o -> owner[o] == s); }
    private boolean anyBuilt(int i) { return SPACES.get(i).kind == Kind.PLACE && district(SPACES.get(i).district).stream().anyMatch(o -> level[o] > 0); }
    private int count(int s, Kind k) { int n = 0; for (int i = 0; i < SIZE; i++) if (owner[i] == s && SPACES.get(i).kind == k) n++; return n; }
    static int buildCost(int i) { return BUILD[SPACES.get(i).district]; }
    static int pawnValue(int i) { return SPACES.get(i).price / 2; }
    static int redeemCost(int i) { return pawnValue(i) + (pawnValue(i) + 9) / 10; }
    static int rentAt(int i, int level) { return Math.round(SPACES.get(i).price * 0.08f) * GROWTH[level]; }
    int rent(int i) {
        if (owner[i] < 0 || pawned[i]) return 0;
        return switch (SPACES.get(i).kind) {
            case FERRY -> FERRY[count(owner[i], Kind.FERRY)];
            case WORKS -> (d1 + d2) * (count(owner[i], Kind.WORKS) > 1 ? 12 : 5);
            default -> rentAt(i, level[i]) * (level[i] == 0 && wholeDistrict(owner[i], i) ? 2 : 1);
        };
    }
    int worth(int s) {
        int n = seats.get(s).cash;
        for (int i = 0; i < SIZE; i++) if (owner[i] == s) n += (pawned[i] ? pawnValue(i) : SPACES.get(i).price) + (level[i] > 0 ? level[i] * buildCost(i) : 0);
        return n;
    }
    private String name(int s) { return seats.get(s).name; }
    private static String at(int i) { return SPACES.get(i).name; }

    // ---- before the game ----

    void join(UUID id, String name) {
        need(phase == Phase.LOBBY, "A game is already going.");
        need(id == null || seatOf(id) < 0, "You already joined.");
        need(seats.size() < MOST, "The table is full.");
        seats.add(new Seat(id, name));
        log.accept(name + " joined.");
    }
    void leave(int s) { need(phase == Phase.LOBBY, "The game has started. You can give up instead."); log.accept(seats.remove(s).name + " left."); }
    void start() {
        need(phase == Phase.LOBBY, "A game is already going.");
        need(seats.size() >= 2, "You need at least 2 players. Add a computer player!");
        Collections.shuffle(seats, random);
        phase = Phase.ROLL;
        log.accept("The game begins! Everyone has $" + START + ". " + name(0) + " goes first.");
    }
    /** Stops early. Whoever is worth the most wins. */
    void finish() {
        need(playing(), "No game is going.");
        int best = -1;
        for (int s = 0; s < seats.size(); s++) if (!seats.get(s).out && (best < 0 || worth(s) > worth(best))) best = s;
        win(best);
    }
    private void win(int s) { turn = s; offer = null; phase = Phase.OVER; log.accept(name(s) + " wins, worth $" + worth(s) + "!"); }

    // ---- a turn ----

    /** Throws the dice. Afterwards either the piece is on its way, and land() comes next, or the turn is at its end. */
    void roll(int s) {
        turnOf(s, Phase.ROLL);
        d1 = 1 + random.nextInt(6); d2 = 1 + random.nextInt(6);
        move();
    }
    void move() {
        Seat p = now();
        boolean same = d1 == d2;
        again = false;
        log.accept(p.name + " rolled " + d1 + " and " + d2 + ".");
        if (p.brig > 0) {
            if (same) { p.brig = 0; log.accept("Doubles! " + p.name + " is out of the Brig."); }
            else if (--p.brig > 0) { log.accept(p.name + " stays in the Brig."); phase = Phase.END; return; }
            else { log.accept(p.name + " has to pay the $" + FINE + " fine and leave."); owedMove = true; charge(FINE, -1); return; }
        } else if (same) {
            if (++doubles == 3) { log.accept("Three doubles in a row is speeding!"); brig(); return; }
            again = true;
        }
        phase = Phase.MOVING;
    }
    private boolean owedMove; // the fine has to be paid before the piece moves
    int target() { return (now().at + d1 + d2) % SIZE; }
    void land() {
        need(phase == Phase.MOVING, "Nothing is moving.");
        advance(target());
        arrive();
    }
    private void advance(int to) {
        Seat p = now();
        if (to < p.at) { p.cash += SALARY; log.accept(p.name + " passed Home Port and collects $" + SALARY + "."); }
        p.at = to;
    }
    private void arrive() {
        Seat p = now();
        int i = p.at;
        Space k = SPACES.get(i);
        phase = Phase.END;
        switch (k.kind) {
            case PORT, BRIG, BAY -> log.accept(p.name + (k.kind == Kind.BRIG ? " is just visiting the Brig." : " rests at " + k.name + "."));
            case STORM -> { log.accept("A storm blows " + p.name + " off course!"); brig(); }
            case TOLL -> { log.accept(p.name + " pays the " + k.name + ", $" + k.price + "."); charge(k.price, -1); }
            case BOTTLE -> draw();
            default -> {
                if (owner[i] < 0) { phase = Phase.BUY; log.accept(p.name + " landed on " + k.name + ". It's for sale for $" + k.price + "."); }
                else if (owner[i] == turn) log.accept(p.name + " is home at " + k.name + ".");
                else if (pawned[i]) log.accept(k.name + " is pawned, so " + p.name + " pays nothing.");
                else { int r = rent(i); log.accept(p.name + " owes " + name(owner[i]) + " $" + r + " for " + k.name + "."); charge(r, owner[i]); }
            }
        }
    }
    private void brig() {
        Seat p = now();
        p.at = BRIG; p.brig = 3; again = false; phase = Phase.END;
        log.accept(p.name + " goes to the Brig.");
    }
    private void draw() {
        if (deck.isEmpty()) {
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < CARDS.size(); i++) all.add(i);
            Collections.shuffle(all, random);
            deck.addAll(all);
        }
        play(CARDS.get(deck.poll()));
    }
    private void play(Card c) {
        Seat p = now();
        log.accept(p.name + " opens a bottle: " + c.text);
        switch (c.does) {
            case GAIN -> p.cash += c.n;
            case PAY -> charge(c.n, -1);
            case GO -> { advance(c.n); arrive(); }
            case STEP -> { p.at = Math.floorMod(p.at + c.n, SIZE); arrive(); }
            case FERRY -> { int to = p.at; do to = (to + 1) % SIZE; while (SPACES.get(to).kind != Kind.FERRY); advance(to); arrive(); }
            case BRIG -> brig();
            case PASS -> p.passes++;
            case EACH -> { for (Seat o : seats) if (o != p && !o.out) { int n = Math.min(c.n, o.cash); o.cash -= n; p.cash += n; } }
            case REPAIR -> { int n = 0; for (int i = 0; i < SIZE; i++) if (owner[i] == turn) n += level[i] == TOP ? 4 * c.n : level[i] * c.n; if (n > 0) charge(n, -1); }
        }
    }
    private void charge(int n, int to) { debt = n; creditor = to; phase = Phase.DEBT; if (now().cash >= n) settle(); else log.accept(now().name + " is $" + (n - now().cash) + " short, and has to sell or pawn something."); }
    private void settle() {
        now().cash -= debt;
        if (creditor >= 0) seats.get(creditor).cash += debt;
        debt = 0; creditor = -1;
        phase = owedMove ? Phase.MOVING : Phase.END;
        owedMove = false;
    }
    void pay(int s) { turnOf(s, Phase.DEBT); need(now().cash >= debt, "You need $" + (debt - now().cash) + " more."); settle(); }
    void payFine(int s) {
        turnOf(s, Phase.ROLL); need(now().brig > 0, "You aren't in the Brig."); need(now().cash >= FINE, "The fine is $" + FINE + ".");
        now().cash -= FINE; now().brig = 0; log.accept(now().name + " paid $" + FINE + " to leave the Brig.");
    }
    void usePass(int s) {
        turnOf(s, Phase.ROLL); need(now().brig > 0, "You aren't in the Brig."); need(now().passes > 0, "You don't have a favor to use.");
        now().passes--; now().brig = 0; log.accept(now().name + " used a favor to leave the Brig.");
    }
    void endTurn(int s) { turnOf(s, Phase.END); next(); }
    private void next() {
        offered = false;
        if (again && !now().out) { again = false; phase = Phase.ROLL; log.accept(now().name + " rolled doubles and goes again."); return; }
        again = false; doubles = 0; turns++;
        do turn = (turn + 1) % seats.size(); while (now().out);
        phase = Phase.ROLL;
        log.accept("It's " + now().name + "'s turn.");
    }

    // ---- buying and auctions ----

    void buy(int s) {
        turnOf(s, Phase.BUY);
        int i = now().at, price = SPACES.get(i).price;
        need(now().cash >= price, "You need $" + (price - now().cash) + " more.");
        now().cash -= price; own(i, s); phase = Phase.END;
        log.accept(now().name + " bought " + at(i) + " for $" + price + ".");
    }
    private void own(int i, int s) {
        owner[i] = s;
        if (s >= 0 && wholeDistrict(s, i)) log.accept(name(s) + " now has the whole " + DISTRICTS[SPACES.get(i).district] + " district!");
    }
    void auction(int s) {
        turnOf(s, Phase.BUY);
        phase = Phase.AUCTION; high = 0; highest = -1; bidders.clear();
        for (int i = 0; i < seats.size(); i++) if (!seats.get(i).out) bidders.add(i);
        log.accept(at(now().at) + " goes to auction!");
        asking = turn; // the next player starts
        ask();
    }
    private void ask() {
        if (bidders.isEmpty() || bidders.size() == 1 && highest >= 0) {
            int i = now().at;
            phase = Phase.END;
            if (highest < 0) { log.accept("Nobody wanted " + at(i) + "."); return; }
            seats.get(highest).cash -= high;
            log.accept(name(highest) + " won " + at(i) + " for $" + high + ".");
            own(i, highest);
            return;
        }
        do asking = (asking + 1) % seats.size(); while (!bidders.contains(asking) || asking == highest);
    }
    void bid(int s, int amount) {
        need(phase == Phase.AUCTION && s == asking, "It isn't your turn to bid.");
        need(amount > high, "Bid more than $" + high + "."); need(amount <= seats.get(s).cash, "You don't have $" + amount + ".");
        high = amount; highest = s;
        log.accept(name(s) + " bids $" + amount + ".");
        ask();
    }
    void passBid(int s) { need(phase == Phase.AUCTION && s == asking, "It isn't your turn to bid."); bidders.remove(s); log.accept(name(s) + " is out of the auction."); ask(); }

    // ---- building and pawning ----

    static final int CABINS = 30, TOWERS = 10;
    int cabinsLeft() { int n = CABINS; for (int l : level) if (l < TOP) n -= l; return n; }
    int towersLeft() { int n = TOWERS; for (int l : level) if (l == TOP) n--; return n; }
    private void mine(int s, int i) { need(owner[i] == s, "That isn't yours."); }
    void build(int s, int i) {
        turnOf(s, Phase.ROLL, Phase.END); mine(s, i);
        need(wholeDistrict(s, i), "You need the whole district to build.");
        List<Integer> all = district(SPACES.get(i).district);
        need(all.stream().noneMatch(o -> pawned[o]), "Something in this district is pawned.");
        need(level[i] < TOP, "It already has a tower.");
        need(all.stream().allMatch(o -> level[o] >= level[i]), "Build evenly: the others in the district come first.");
        need(level[i] == TOP - 1 ? towersLeft() > 0 : cabinsLeft() > 0, "The builders have run out of " + (level[i] == TOP - 1 ? "towers." : "cabins."));
        need(now().cash >= buildCost(i), "That costs $" + buildCost(i) + ".");
        now().cash -= buildCost(i); level[i]++;
        log.accept(now().name + " built a " + (level[i] == TOP ? "tower" : "cabin") + " at " + at(i) + ".");
    }
    void sell(int s, int i) {
        turnOf(s, Phase.ROLL, Phase.BUY, Phase.DEBT, Phase.END); mine(s, i);
        need(level[i] > 0, "There's nothing to sell here.");
        need(district(SPACES.get(i).district).stream().allMatch(o -> level[o] <= level[i]), "Sell evenly: the others in the district come first.");
        level[i]--; now().cash += buildCost(i) / 2;
        log.accept(now().name + " sold a building at " + at(i) + " for $" + buildCost(i) / 2 + ".");
    }
    void pawn(int s, int i) {
        turnOf(s, Phase.ROLL, Phase.BUY, Phase.DEBT, Phase.END); mine(s, i);
        need(!pawned[i], "It's already pawned."); need(!anyBuilt(i), "Sell the buildings in the district first.");
        pawned[i] = true; now().cash += pawnValue(i);
        log.accept(now().name + " pawned " + at(i) + " for $" + pawnValue(i) + ".");
    }
    void redeem(int s, int i) {
        turnOf(s, Phase.ROLL, Phase.END); mine(s, i);
        need(pawned[i], "It isn't pawned."); need(now().cash >= redeemCost(i), "That costs $" + redeemCost(i) + ".");
        pawned[i] = false; now().cash -= redeemCost(i);
        log.accept(now().name + " got " + at(i) + " back for $" + redeemCost(i) + ".");
    }

    // ---- trading ----

    private void fair(Offer o) {
        need(o.from != o.to && !seats.get(o.to).out, "Pick another player.");
        need(!o.give.isEmpty() || !o.get.isEmpty(), "Pick at least one place to trade.");
        need(o.give.stream().allMatch(i -> owner[i] == o.from) && o.get.stream().allMatch(i -> owner[i] == o.to), "Someone doesn't own that any more.");
        need(o.give.stream().noneMatch(this::anyBuilt) && o.get.stream().noneMatch(this::anyBuilt), "Sell the buildings in a district before trading it.");
        need(seats.get(o.from).cash >= o.cash, name(o.from) + " doesn't have $" + o.cash + "."); need(seats.get(o.to).cash >= -o.cash, name(o.to) + " doesn't have $" + -o.cash + ".");
    }
    void propose(Offer o) {
        turnOf(o.from, Phase.ROLL, Phase.END); fair(o); offer = o;
        log.accept(name(o.from) + " offers " + name(o.to) + " a trade: " + side(o.give, o.cash) + " for " + side(o.get, -o.cash) + ".");
    }
    static String side(List<Integer> places, int cash) {
        List<String> out = new ArrayList<>(places.stream().map(Barons::at).toList());
        if (cash > 0) out.add("$" + cash);
        return out.isEmpty() ? "nothing" : String.join(", ", out);
    }
    void answer(int s, boolean yes) {
        need(offer != null && (s == offer.to || !yes && s == offer.from), "There's no trade to answer.");
        Offer o = offer;
        offer = null;
        if (!yes) { log.accept(s == o.to ? name(s) + " said no to the trade." : name(s) + " took the offer back."); return; }
        fair(o);
        seats.get(o.from).cash -= o.cash; seats.get(o.to).cash += o.cash;
        o.give.forEach(i -> owner[i] = o.to); o.get.forEach(i -> owner[i] = o.from);
        log.accept(name(o.from) + " and " + name(o.to) + " made the trade.");
    }

    // ---- going broke ----

    void giveUp(int s) {
        need(playing() && !seats.get(s).out, "You aren't in a game.");
        need(s == turn && phase != Phase.AUCTION && phase != Phase.MOVING && offer == null, "You can give up on your own turn.");
        Seat p = now();
        int to = phase == Phase.DEBT ? creditor : -1;
        for (int i = 0; i < SIZE; i++) if (owner[i] == s) {
            if (level[i] > 0) { p.cash += level[i] * (buildCost(i) / 2); level[i] = 0; }
            owner[i] = to;
            if (to < 0) pawned[i] = false;
        }
        if (to >= 0) { seats.get(to).cash += p.cash; seats.get(to).passes += p.passes; }
        p.cash = 0; p.passes = 0; p.out = true; p.brig = 0; debt = 0; creditor = -1; owedMove = false; again = false;
        log.accept(p.name + " is out of the game." + (to >= 0 ? " Everything goes to " + name(to) + "." : " Their places are for sale again."));
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) if (!seats.get(i).out) left.add(i);
        if (left.size() == 1) win(left.getFirst()); else next();
    }

    // ---- the computer ----

    /** What a place is worth to someone: more if it helps them fill a district. */
    private int value(int s, int i) {
        int price = pawned[i] ? pawnValue(i) : SPACES.get(i).price;
        if (SPACES.get(i).kind != Kind.PLACE) return price + price * count(s, SPACES.get(i).kind) / 4;
        long have = district(SPACES.get(i).district).stream().filter(o -> o != i && owner[o] == s).count();
        return have == 2 ? price * 5 / 2 : have == 1 ? price * 13 / 10 : price;
    }
    /** Makes one move for whoever the game is waiting for. */
    void think() {
        int s = waitingFor();
        Seat p = seats.get(s);
        if (offer != null) {
            Offer o = offer;
            int gain = o.cash, lose = 0;
            for (int i : o.give) gain += value(s, i);
            for (int i : o.get) lose += Math.max(value(s, i), value(o.from, i) * 9 / 10); // helping someone fill a district isn't cheap
            boolean yes = gain * 10 >= lose * 11;
            if (yes) try { fair(o); } catch (No e) { yes = false; }
            answer(s, yes);
            return;
        }
        switch (phase) {
            case AUCTION -> {
                int i = now().at, next = high + Math.max(10, SPACES.get(i).price / 10);
                if (next <= value(s, i) && next <= p.cash - 50) bid(s, next); else passBid(s);
            }
            case BUY -> { int i = p.at, spare = p.cash - SPACES.get(i).price; if (spare >= (value(s, i) > SPACES.get(i).price ? 0 : 100)) buy(s); else auction(s); }
            case DEBT -> raise(s);
            case MOVING -> land();
            case ROLL -> {
                if (p.brig > 0 && p.passes > 0) usePass(s); else if (p.brig > 0 && p.cash > 500 && turns < 40 * seats.size()) payFine(s); else thrower.accept(s);
            }
            case END -> { if (!improve(s) && !deal(s)) endTurn(s); }
            default -> throw new No("No game is going.");
        }
    }
    private void raise(int s) {
        if (now().cash >= debt) { pay(s); return; }
        for (int i = 0; i < SIZE; i++) if (owner[i] == s && !pawned[i] && !anyBuilt(i) && !wholeDistrict(s, i)) { pawn(s, i); return; }
        for (int i = 0; i < SIZE; i++) { int k = i; if (owner[i] == s && level[i] > 0 && district(SPACES.get(i).district).stream().allMatch(o -> level[o] <= level[k])) { sell(s, i); return; } }
        for (int i = 0; i < SIZE; i++) if (owner[i] == s && !pawned[i]) { pawn(s, i); return; }
        giveUp(s);
    }
    private boolean improve(int s) {
        for (int i = SIZE - 1; i >= 0; i--) if (owner[i] == s && pawned[i] && now().cash >= redeemCost(i) + (wholeDistrict(s, i) ? 200 : 600)) { redeem(s, i); return true; }
        for (int i = SIZE - 1; i >= 0; i--) if (owner[i] == s && wholeDistrict(s, i) && now().cash >= buildCost(i) + 300)
            try { build(s, i); return true; } catch (No e) { /* not this one */ }
        return false;
    }
    private boolean deal(int s) {
        if (offered || random.nextInt(3) > 0) return false;
        offered = true;
        for (int i = SIZE - 1; i >= 0; i--) {
            if (owner[i] < 0 || owner[i] == s || SPACES.get(i).kind != Kind.PLACE || anyBuilt(i) || value(s, i) < SPACES.get(i).price * 2 && !pawned[i]) continue;
            int cash = SPACES.get(i).price * 5 / 2 + 10;
            if (district(SPACES.get(i).district).stream().filter(o -> owner[o] == s).count() < 2 || now().cash < cash + 100) continue;
            propose(new Offer(s, owner[i], List.of(), List.of(i), cash));
            return true;
        }
        return false;
    }

    // ---- saving ----

    void save(ConfigurationSection c) {
        c.set("phase", phase.name());
        c.set("numbers", List.of(turn, d1, d2, doubles, debt, creditor, high, highest, asking, turns));
        c.set("again", again); c.set("owed-move", owedMove);
        c.set("bidders", List.copyOf(bidders)); c.set("deck", List.copyOf(deck));
        c.set("owner", Arrays.stream(owner).boxed().toList()); c.set("level", Arrays.stream(level).boxed().toList());
        List<Integer> p = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) if (pawned[i]) p.add(i);
        c.set("pawned", p);
        List<Map<String, Object>> all = new ArrayList<>();
        for (Seat s : seats) {
            Map<String, Object> m = new LinkedHashMap<>();
            if (s.id != null) m.put("id", s.id.toString());
            m.put("name", s.name); m.put("state", List.of(s.cash, s.at, s.brig, s.passes, s.out ? 1 : 0));
            all.add(m);
        }
        c.set("seats", all);
    }
    /** An unanswered trade is forgotten, which changes nothing. */
    static Barons load(ConfigurationSection c, Random r) {
        Barons b = new Barons(r);
        b.phase = Phase.valueOf(c.getString("phase"));
        List<Integer> n = c.getIntegerList("numbers");
        b.turn = n.get(0); b.d1 = n.get(1); b.d2 = n.get(2); b.doubles = n.get(3); b.debt = n.get(4); b.creditor = n.get(5); b.high = n.get(6); b.highest = n.get(7); b.asking = n.get(8); b.turns = n.get(9);
        b.again = c.getBoolean("again"); b.owedMove = c.getBoolean("owed-move");
        b.bidders.addAll(c.getIntegerList("bidders")); b.deck.addAll(c.getIntegerList("deck"));
        List<Integer> o = c.getIntegerList("owner"), l = c.getIntegerList("level");
        for (int i = 0; i < SIZE; i++) { b.owner[i] = o.get(i); b.level[i] = l.get(i); }
        for (int i : c.getIntegerList("pawned")) b.pawned[i] = true;
        for (Map<?, ?> m : c.getMapList("seats")) {
            Seat s = new Seat(m.get("id") == null ? null : UUID.fromString(m.get("id").toString()), m.get("name").toString());
            List<?> v = (List<?>) m.get("state");
            s.cash = (Integer) v.get(0); s.at = (Integer) v.get(1); s.brig = (Integer) v.get(2); s.passes = (Integer) v.get(3); s.out = (Integer) v.get(4) == 1;
            b.seats.add(s);
        }
        return b;
    }
}
