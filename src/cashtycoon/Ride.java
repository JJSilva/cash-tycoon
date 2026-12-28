package cashtycoon;

/** How a bike moves around the track. Knows nothing about the server, so it can be tested alone. */
final class Ride {
    static final double CRUISE = 15, SPRINT = 20; // top speeds in meters per second
    static final double LOWEST = 0.06, HIGHEST = 0.85;
    private static final double TICK = 1 / 20.0, GRAVITY = 9.8;

    double s, lane = 0.1, speed; // meters along the inner edge, how far up the banking (0 to 1), meters per second
    int laps, lapTicks, lastTicks, bestTicks;
    private boolean timing;

    Ride(double s) { this.s = Velodrome.wrap(s); }

    double out() { return lane * Velodrome.widthAt(s); }

    /** One tick. Returns true when a full timed lap was just finished. */
    boolean tick(boolean pedal, boolean brake, boolean left, boolean right, boolean sprint) {
        double top = sprint ? SPRINT : CRUISE;
        if (brake) speed -= 8 * TICK;
        else if (pedal && speed < top) speed = Math.min(top, speed + (0.6 + 4.5 * (1 - speed / top)) * TICK);
        else speed -= (0.3 + 0.002 * speed * speed) * TICK;
        speed = Math.max(0, speed);

        // Left is down toward the infield. Climbing costs speed and diving gives it back.
        double before = out(), bank = Velodrome.spot(s, before).bank();
        double steer = (right ? 1 : 0) - (left ? 1 : 0);
        double drift = steer * 0.45 * Math.min(1, speed / 5);
        if (speed < 5) drift -= Math.sin(bank) * (5 - speed) * 0.08; // too slow to hold the banking
        lane = Math.clamp(lane + drift * TICK, LOWEST, HIGHEST);
        double climbed = (out() - before) * Math.tan(bank);
        speed = Math.sqrt(Math.max(0, speed * speed - 2 * GRAVITY * climbed));

        // The higher you ride in a turn, the farther it is around.
        double along = speed * TICK * (Velodrome.inTurn(s) ? Velodrome.RADIUS / (Velodrome.RADIUS + out()) : 1);
        lapTicks++;
        s += along;
        if (s < Velodrome.EDGE) return false;
        s -= Velodrome.EDGE;
        boolean lap = timing;
        if (lap) { laps++; if (bestTicks == 0 || lapTicks < bestTicks) bestTicks = lapTicks; }
        lastTicks = lapTicks;
        timing = true; // the clock starts the first time you cross the line
        lapTicks = 0;
        return lap;
    }
    boolean timing() { return timing; }

    static String time(int ticks) { return String.format(java.util.Locale.US, "%d:%05.2f", ticks / 1200, ticks % 1200 / 20.0); }
    int mph() { return (int) Math.round(speed * 2.23694); }
}
