package cashtycoon;

import cashtycoon.Velodrome.Spot;
import io.papermc.paper.math.Angle;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.*;
import org.bukkit.util.Transformation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The bikes parked in each velodrome, and everyone riding one. */
final class Bikes implements Listener {
    private static final String[] COLORS = {"orange_concrete", "red_concrete", "yellow_concrete", "lime_concrete", "light_blue_concrete", "white_concrete"};
    private static final int[] PARKED_X = {-12, -9, -6, 6, 9, 12};
    static final int COUNT = PARKED_X.length;
    private static final double PARKED_OUT = -3.5; // on the blue apron beside the home straight
    private static final Vector3f SEAT = new Vector3f(0, 0.95f, -0.2f);

    /** One box of the bike: its middle, its size and its turn. Forward is +z, up is +y, and the wheels touch y 0. */
    private record Part(Vector3f middle, Vector3f size, Quaternionf turn, String block) {}
    private record Bike(BlockDisplay root, List<BlockDisplay> parts) {
        void remove() { parts.forEach(Entity::remove); root.remove(); }
        boolean valid() { return root.isValid() && parts.stream().allMatch(Entity::isValid); }
    }
    private static final class Parked {
        Bike bike; Interaction touch; TextDisplay sign;
        void remove() { bike.remove(); touch.remove(); if (sign != null) sign.remove(); }
        boolean valid() { return bike.valid() && touch.isValid() && (sign == null || sign.isValid()); }
    }
    private static final class Rider {
        final Player player; final Velodrome track; final World world; final Bike bike; final Ride ride;
        float yaw; Quaternionf pose;
        Rider(Player p, Velodrome v, World w, Bike b, Ride r) { player = p; track = v; world = w; bike = b; ride = r; }
    }

    private final CashTycoon plugin;
    private final Map<String, Parked> parked = new HashMap<>(); // "velodrome/number"
    private final Map<UUID, Rider> riders = new HashMap<>();

    Bikes(CashTycoon plugin) { this.plugin = plugin; }

    boolean riding(Player p) { return riders.containsKey(p.getUniqueId()); }

    // ---- parked bikes ----

    /** Puts out any parked bike that is missing, once its spot is loaded. */
    void park(Velodrome v, World w) {
        for (int i = 0; i < PARKED_X.length; i++) {
            String key = v.id + "/" + i;
            Parked p = parked.get(key);
            if (p != null && p.valid()) continue;
            Spot spot = Velodrome.spot(PARKED_X[i], PARKED_OUT);
            Location ground = at(v, w, spot, 0);
            if (p != null) { p.remove(); parked.remove(key); }
            if (!ground.isChunkLoaded()) continue;
            p = new Parked();
            Quaternionf pose = pose(spot, 0);
            p.bike = spawn(ground.clone().add(0, SEAT.y, 0), COLORS[i], pose);
            p.touch = w.spawn(ground, Interaction.class, t -> {
                t.setPersistent(false); t.setInteractionWidth(1.6f); t.setInteractionHeight(1.2f); t.setResponsive(true);
            });
            if (Math.abs(PARKED_X[i]) == 9) p.sign = w.spawn(ground.clone().add(0, 2.1, 0), TextDisplay.class, t -> {
                t.setPersistent(false); t.setBillboard(Display.Billboard.CENTER);
                t.text(Component.text("Right-click a bike to ride", NamedTextColor.GOLD));
            });
            parked.put(key, p);
        }
    }
    /** Clears away a velodrome's bikes and lets its riders off. */
    void remove(Velodrome v) {
        List.copyOf(riders.values()).forEach(r -> { if (r.track == v) stop(r); });
        parked.entrySet().removeIf(e -> { if (!e.getKey().startsWith(v.id + "/")) return false; e.getValue().remove(); return true; });
    }
    void removeAll() {
        List.copyOf(riders.values()).forEach(this::stop);
        parked.values().forEach(Parked::remove);
        parked.clear();
    }

    @EventHandler(ignoreCancelled = true) public void onClick(PlayerInteractEntityEvent e) {
        for (var p : parked.entrySet()) if (p.getValue().touch.equals(e.getRightClicked())) {
            e.setCancelled(true);
            int cut = p.getKey().lastIndexOf('/'), i = Integer.parseInt(p.getKey().substring(cut + 1));
            Velodrome v = plugin.velodrome(p.getKey().substring(0, cut));
            if (v != null) start(e.getPlayer(), v, i);
            return;
        }
    }

    // ---- riding ----

    Location beside(Velodrome v, World w, int number) {
        Spot spot = Velodrome.spot(PARKED_X[number], PARKED_OUT + 1);
        Location l = at(v, w, spot, 0);
        l.setYaw(yaw(spot));
        return l;
    }
    /** Puts a player who is already near the track on a bike, beside where that bike is parked. */
    void start(Player p, Velodrome v, int number) {
        World w = plugin.getServer().getWorld(v.world);
        if (w == null || !v.built || riding(p) || p.isDead() || p.getGameMode() == GameMode.SPECTATOR || p.getWorld() != w) return;
        p.leaveVehicle();
        Ride ride = new Ride(PARKED_X[number]);
        Spot spot = Velodrome.spot(ride.s, ride.out());
        Quaternionf pose = pose(spot, 0);
        Rider r = new Rider(p, v, w, spawn(seat(v, w, spot, pose), COLORS[number], pose), ride);
        r.pose = pose;
        r.yaw = yaw(spot);
        if (!r.bike.root.addPassenger(p)) { r.bike.remove(); return; }
        riders.put(p.getUniqueId(), r);
        p.setRotation(r.yaw, 10);
        p.sendMessage(Component.text("W pedals, S brakes, A and D steer down and up the track, sprint goes faster. Sneak to get off.", NamedTextColor.AQUA));
    }

    void tick() {
        for (Rider r : List.copyOf(riders.values())) {
            if (!r.bike.root.isValid() || r.player.getVehicle() != r.bike.root) { stop(r); continue; }
            Input in = r.player.getCurrentInput();
            boolean lap = r.ride.tick(in.isForward(), in.isBackward(), in.isLeft(), in.isRight(), in.isSprint());
            move(r);
            if (lap) {
                boolean best = r.ride.lastTicks == r.ride.bestTicks;
                r.player.sendMessage(Component.text("Lap " + r.ride.laps + ": " + Ride.time(r.ride.lastTicks) + (best && r.ride.laps > 1 ? "  New best!" : ""), NamedTextColor.GOLD));
                r.player.playSound(r.player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1, best ? 1.5f : 1);
            }
            if (plugin.getServer().getCurrentTick() % 4 == 0)
                r.player.sendActionBar(Component.text(r.ride.mph() + " mph   " + (r.ride.timing()
                        ? "Lap " + (r.ride.laps + 1) + "  " + Ride.time(r.ride.lapTicks) : "Cross the line to start the clock")
                        + (r.ride.bestTicks > 0 ? "   Best " + Ride.time(r.ride.bestTicks) : ""), NamedTextColor.AQUA));
        }
    }
    private void move(Rider r) {
        Spot spot = Velodrome.spot(r.ride.s, r.ride.out());
        Quaternionf pose = pose(spot, r.ride.speed);
        Location to = seat(r.track, r.world, spot, pose);
        // A Bukkit teleport would also teleport the rider and every part, with an event for each, every tick.
        ((CraftEntity) r.bike.root).getHandle().setPos(to.getX(), to.getY(), to.getZ());
        if (Math.abs(pose.dot(r.pose)) < 0.9999999f) {
            r.pose = pose;
            pose(r.bike.parts, pose);
        }
        float yaw = yaw(spot), turned = Location.normalizeYaw(yaw - r.yaw);
        r.yaw = yaw;
        // Relative, so the rider can still look around while the bike takes the bend.
        if (turned != 0 && plugin.turnCamera()) r.player.setRotation(Angle.relative(turned), Angle.relative(0));
    }

    @EventHandler public void onDismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Rider r = riders.get(p.getUniqueId());
        if (r == null || e.getDismounted() != r.bike.root) return;
        riders.remove(p.getUniqueId());
        // The player hasn't quite left yet, so finish on the next tick.
        plugin.getServer().getScheduler().runTask(plugin, () -> { r.bike.remove(); if (p.isOnline() && !p.isDead()) stepOff(r); });
    }
    /** Leaving saves whatever a player is sitting on, so they have to be off the bike first. */
    @EventHandler public void onQuit(PlayerQuitEvent e) { Rider r = riders.get(e.getPlayer().getUniqueId()); if (r != null) stop(r); }

    private void stop(Rider r) {
        riders.remove(r.player.getUniqueId());
        r.player.leaveVehicle();
        r.bike.remove();
        stepOff(r);
    }
    /** Onto the flat apron beside the track, unless something has already taken the player elsewhere. */
    private void stepOff(Rider r) {
        Spot here = Velodrome.spot(r.ride.s, r.ride.out());
        Location from = at(r.track, r.world, here, 0), now = r.player.getLocation();
        if (now.getWorld() != r.world || now.distanceSquared(from) > 36) return;
        Location to = at(r.track, r.world, Velodrome.spot(r.ride.s, -1.5), 0);
        to.setYaw(now.getYaw());
        to.setPitch(now.getPitch());
        r.player.setFallDistance(0);
        r.player.teleport(to);
    }

    // ---- where things are ----

    private static Location at(Velodrome v, World w, Spot s, double up) { return new Location(w, v.x + 0.5 + s.x(), v.y + 1 + s.y() + up, v.z + 0.5 + s.z()); }
    /** The saddle. The blocks step up under a smooth track, so ride just high enough to clear them. */
    private static Location seat(Velodrome v, World w, Spot s, Quaternionf pose) {
        Vector3f up = pose.transform(new Vector3f(SEAT));
        return at(v, w, s, 0.15 + 0.65 * Math.tan(s.bank())).add(up.x, up.y, up.z);
    }
    private static float yaw(Spot s) { return (float) Math.toDegrees(Math.atan2(-s.tx(), s.tz())); }
    /** Faces along the track, leaning with the banking more and more as the bike speeds up. */
    private static Quaternionf pose(Spot s, double speed) {
        double lean = s.bank() * Math.min(1, speed / 9);
        Vector3f forward = new Vector3f((float) s.tx(), 0, (float) s.tz());
        Vector3f up = new Vector3f((float) (-s.nx() * Math.sin(lean)), (float) Math.cos(lean), (float) (-s.nz() * Math.sin(lean)));
        Vector3f side = new Vector3f(up).cross(forward);
        return new Quaternionf().setFromNormalized(new Matrix3f(side, up, forward));
    }

    // ---- the bike itself ----

    private static List<Part> model(String color) {
        List<Part> out = new ArrayList<>();
        for (float z : new float[] {-0.45f, 0.55f}) {
            wheel(out, z, 0.03f, 0.34f, 6, "black_concrete");
            wheel(out, z, 0.036f, 0.27f, 4, "light_gray_concrete");
        }
        out.add(tube(0, 0.80f, -0.17f, 0.80f, 0.42f, 0.045f, color));  // top tube
        out.add(tube(0, 0.28f, -0.02f, 0.68f, 0.45f, 0.055f, color));  // down tube
        out.add(tube(0, 0.28f, -0.02f, 0.93f, -0.20f, 0.045f, color)); // seat tube
        out.add(tube(0, 0.28f, -0.02f, 0.34f, -0.45f, 0.05f, color));  // chainstay
        out.add(tube(0, 0.34f, -0.45f, 0.78f, -0.16f, 0.05f, color));  // seatstay
        out.add(tube(0, 0.34f, 0.55f, 0.84f, 0.41f, 0.05f, color));    // fork
        out.add(tube(0, 0.84f, 0.41f, 0.86f, 0.54f, 0.035f, "black_concrete")); // stem
        out.add(new Part(new Vector3f(0, 0.86f, 0.54f), new Vector3f(0.42f, 0.035f, 0.035f), new Quaternionf(), "black_concrete"));
        out.add(new Part(new Vector3f(0, 0.94f, -0.18f), new Vector3f(0.12f, 0.04f, 0.27f), new Quaternionf(), "black_concrete"));
        return out;
    }
    /** Bars crossed at the hub, each spanning two opposite edges, fill a disc with twice as many sides. */
    private static void wheel(List<Part> out, float z, float thick, float radius, int bars, String block) {
        double half = Math.PI / (2 * bars);
        Vector3f size = new Vector3f(thick, (float) (2 * radius * Math.sin(half)), (float) (2 * radius * Math.cos(half)));
        for (int i = 0; i < bars; i++) out.add(new Part(new Vector3f(0, 0.34f, z), size, new Quaternionf().rotateX((float) (2 * half * i)), block));
    }
    private static Part tube(float x, float y1, float z1, float y2, float z2, float thick, String block) {
        Vector3f a = new Vector3f(x, y1, z1), line = new Vector3f(x, y2, z2).sub(a);
        return new Part(new Vector3f(line).mul(0.5f).add(a), new Vector3f(thick, thick, line.length()),
                new Quaternionf().rotationTo(new Vector3f(0, 0, 1), new Vector3f(line).normalize()), block);
    }

    private static Bike spawn(Location seat, String color, Quaternionf pose) {
        World w = seat.getWorld();
        BlockDisplay root = w.spawn(seat, BlockDisplay.class, d -> { d.setPersistent(false); d.setTeleportDuration(2); });
        List<BlockDisplay> parts = new ArrayList<>();
        for (Part p : model(color)) parts.add(w.spawn(seat, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.setBlock(Bukkit.createBlockData(p.block()));
            d.setTransformation(place(p, pose));
            d.setInterpolationDuration(2);
        }));
        parts.forEach(root::addPassenger);
        return new Bike(root, parts);
    }
    private static void pose(List<BlockDisplay> parts, Quaternionf pose) {
        for (int i = 0; i < parts.size(); i++) {
            parts.get(i).setInterpolationDelay(0);
            parts.get(i).setTransformation(place(SHAPE.get(i), pose));
        }
    }
    private static final List<Part> SHAPE = model(COLORS[0]); // every color has the same shape

    /** Blocks draw from their corner, so shift each one back by half its size. The saddle is the origin. */
    private static Transformation place(Part p, Quaternionf pose) {
        Quaternionf turn = new Quaternionf(pose).mul(p.turn());
        Vector3f corner = turn.transform(new Vector3f(p.size()).mul(-0.5f)).add(pose.transform(new Vector3f(p.middle()).sub(SEAT)));
        return new Transformation(corner, turn, new Vector3f(p.size()), new Quaternionf());
    }
}
