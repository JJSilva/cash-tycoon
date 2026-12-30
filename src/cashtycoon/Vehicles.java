package cashtycoon;

import java.util.*;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.RideableMinecart;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.*;
import org.bukkit.potion.*;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.joml.*;
import java.lang.Math;

/**
 * Things to drive. Each one is a real minecart (so everyone, Bedrock players included, can see and ride it)
 * hidden inside a model made of item displays. All of them steer the same way: they go where you look.
 */
final class Vehicles implements Listener {
    static final NamespacedKey ITEM = key("vehicle-item"), KIND = key("vehicle"), OWNER = key("vehicle-owner"), SPIN = key("vehicle-spin"), PART = key("vehicle-part");
    private static NamespacedKey key(String s) { return new NamespacedKey("cashtycoon", s); }

    /** One block of a model. x is right to left, y up from the ground, z towards the nose. spin: x for wheels, y for rotors, z for propellers. tilt: degrees it leans forward. */
    record Part(String block, double x, double y, double z, double w, double h, double l, String spin, double tilt) {
        Part(String block, double x, double y, double z, double w, double h, double l, String spin) { this(block, x, y, z, w, h, l, spin, 0); }
    }
    private static Part part(String block, double x, double y, double z, double w, double h, double l) { return new Part(block, x, y, z, w, h, l, null); }

    enum Kind {
        JETSKI("Jet Ski", Material.HEART_OF_THE_SEA, "RED_CONCRETE", 2.2f, 1.4f, List.of("Needs water, like the Jet Ski Lake", "Forward and back, steer by looking"), List.of(
                part("WHITE_CONCRETE", 0, 0.3, -0.1, 1.4, 0.5, 2.6), part("RED_CONCRETE", 0, 0.38, 1.45, 1.1, 0.42, 0.6), part("RED_CONCRETE", 0, 0.42, 1.9, 0.7, 0.3, 0.5),
                part("RED_CONCRETE", 0.72, 0.42, 0.1, 0.08, 0.2, 2.2), part("RED_CONCRETE", -0.72, 0.42, 0.1, 0.08, 0.2, 2.2),
                part("RED_CONCRETE", 0, 0.72, 1.0, 0.7, 0.5, 0.7), part("BLACK_CONCRETE", 0, 1.05, 0.85, 0.14, 0.3, 0.14), part("BLACK_CONCRETE", 0, 1.2, 0.8, 1.1, 0.1, 0.1),
                part("BLACK_CONCRETE", 0, 0.7, -0.85, 0.7, 0.35, 0.9), part("GRAY_CONCRETE", 0, 0.3, -1.45, 0.5, 0.3, 0.2))),
        SUBMARINE("Submarine", Material.NAUTILUS_SHELL, "YELLOW_CONCRETE", 3, 2.4f, List.of("Needs deep water, like the Submarine Tank", "Goes where you look, jump to rise"), List.of(
                part("YELLOW_CONCRETE", 0, 0.5, -0.2, 2, 1, 4.4), part("YELLOW_CONCRETE", 0, 0.5, 2.3, 1.5, 0.75, 0.7), part("YELLOW_CONCRETE", 0, 0.6, -2.7, 1.3, 0.7, 0.7),
                part("ORANGE_CONCRETE", 0, 0.5, -0.2, 2.06, 0.25, 4.46), part("LIGHT_BLUE_STAINED_GLASS", 0, 1.65, 0.1, 1.8, 1.4, 2),
                part("YELLOW_CONCRETE", 0, 1.35, -1.6, 1.5, 0.75, 1.4), part("YELLOW_CONCRETE", 0, 2.4, 0.1, 1.9, 0.12, 2.1), part("GRAY_CONCRETE", 0.4, 2.35, -1.5, 0.14, 1.4, 0.14), part("GRAY_CONCRETE", 0.4, 3, -1.35, 0.16, 0.16, 0.4),
                part("ORANGE_CONCRETE", 0, 0.6, -2.4, 3, 0.12, 0.7), part("ORANGE_CONCRETE", 0, 1.2, -2.7, 0.12, 1.3, 0.7), part("SEA_LANTERN", 0.55, 0.6, 2.7, 0.3, 0.3, 0.15), part("SEA_LANTERN", -0.55, 0.6, 2.7, 0.3, 0.3, 0.15),
                new Part("GRAY_CONCRETE", 0, 0.6, -3.15, 1.4, 0.2, 0.08, "z"), new Part("GRAY_CONCRETE", 0, 0.6, -3.15, 0.2, 1.4, 0.08, "z"))),
        HELICOPTER("Helicopter", Material.PHANTOM_MEMBRANE, "BLUE_CONCRETE", 3, 2.6f, List.of("Goes where you look, jump to rise", "Look down and go forward to land"), List.of(
                part("BLUE_CONCRETE", 0, 0.5, 0, 1.7, 0.7, 2.6), part("BLUE_CONCRETE", 0, 0.5, 1.55, 1.4, 0.6, 0.6), part("LIGHT_BLUE_STAINED_GLASS", 0, 1.45, 1.25, 1.6, 1.2, 0.1),
                part("BLUE_CONCRETE", 0, 1.4, -1.1, 1.7, 1.5, 0.6), part("BLUE_CONCRETE", 0, 2.25, 0, 1.75, 0.2, 2.7), part("GRAY_CONCRETE", 0.8, 1.5, 1.2, 0.1, 1.4, 0.1), part("GRAY_CONCRETE", -0.8, 1.5, 1.2, 0.1, 1.4, 0.1),
                part("BLUE_CONCRETE", 0, 1.5, -3, 0.45, 0.5, 3.4), part("WHITE_CONCRETE", 0, 2.1, -4.6, 0.14, 1.4, 0.7), part("WHITE_CONCRETE", 0, 1.5, -4.4, 1.6, 0.1, 0.5), part("WHITE_CONCRETE", 0, 0.5, 0, 1.76, 0.18, 2.66),
                part("GRAY_CONCRETE", 0, 2.55, 0, 0.2, 0.5, 0.2), part("GRAY_CONCRETE", 0.85, 0.06, 0.1, 0.12, 0.1, 3), part("GRAY_CONCRETE", -0.85, 0.06, 0.1, 0.12, 0.1, 3),
                new Part("LIGHT_GRAY_CONCRETE", 0, 2.82, 0, 7.5, 0.07, 0.35, "y"), new Part("LIGHT_GRAY_CONCRETE", 0, 2.82, 0, 0.35, 0.07, 7.5, "y"), new Part("LIGHT_GRAY_CONCRETE", 0.15, 2.3, -4.6, 0.06, 1.4, 0.16, "x"))),
        AIRPLANE("Airplane", Material.FEATHER, "WHITE_CONCRETE", 3, 2, List.of("Hold forward to speed up, then look up to take off", "Goes where you look, back to slow down"), List.of(
                part("WHITE_CONCRETE", 0, 0.55, 0.2, 1.5, 0.7, 4), part("RED_CONCRETE", 0, 0.58, 2.5, 1.3, 0.66, 0.7), part("GRAY_CONCRETE", 0, 0.6, 2.95, 0.4, 0.4, 0.3), part("WHITE_CONCRETE", 0, 0.7, -2.6, 1.1, 0.7, 1.8), part("WHITE_CONCRETE", 0, 0.8, -4.1, 0.7, 0.5, 1.4),
                part("RED_CONCRETE", 0, 0.55, 0.2, 1.56, 0.2, 4.06), part("WHITE_CONCRETE", 0, 0.4, 0.9, 10, 0.16, 1.6), part("RED_CONCRETE", 4.7, 0.41, 0.9, 0.8, 0.2, 1.64), part("RED_CONCRETE", -4.7, 0.41, 0.9, 0.8, 0.2, 1.64),
                part("WHITE_CONCRETE", 0, 0.95, -4.4, 3.8, 0.12, 0.9), part("RED_CONCRETE", 0, 1.7, -4.5, 0.14, 1.5, 0.9), part("LIGHT_BLUE_STAINED_GLASS", 0, 1.15, 1.3, 1.3, 0.55, 0.08), part("WHITE_CONCRETE", 0, 1.15, -1.1, 1.2, 0.5, 0.9),
                part("BLACK_CONCRETE", 0.9, 0.15, 1.2, 0.2, 0.35, 0.45), part("BLACK_CONCRETE", -0.9, 0.15, 1.2, 0.2, 0.35, 0.45), part("BLACK_CONCRETE", 0, 0.35, -4.4, 0.14, 0.5, 0.3),
                new Part("BLACK_CONCRETE", 0, 0.6, 3.15, 2.4, 0.2, 0.08, "z"), new Part("BLACK_CONCRETE", 0, 0.6, 3.15, 0.2, 2.4, 0.08, "z"))),
        MOTORCYCLE("Motorcycle", Material.LEATHER, "ORANGE_CONCRETE", 1.6f, 1.3f, List.of("Forward and back, steer by looking", "Turns the tightest"), Cars.motorcycle(), Cars.MOTORCYCLE),
        CAR("Car", Material.COMPASS, "CYAN_CONCRETE", 2.6f, 1.6f, List.of("Forward and back, steer by looking", "Easy to drive"), Cars.car(), Cars.CAR),
        SPORTSCAR("Sports Car", Material.BLAZE_POWDER, "RED_CONCRETE", 2.6f, 1.5f, List.of("Forward and back, steer by looking", "The fastest thing on wheels"), Cars.sportsCar(), Cars.SPORTSCAR),
        MONSTERTRUCK("Monster Truck", Material.NETHERITE_SCRAP, "LIME_CONCRETE", 3.4f, 2, List.of("Forward and back, steer by looking", "Drives up 2-block ledges"), Cars.monsterTruck(), Cars.MONSTERTRUCK);

        final String title; final Material icon; final String color; final float width, height; final List<String> help; final List<Part> parts;
        final Cars.Spec wheels; // null if it swims or flies
        Kind(String title, Material icon, String color, float width, float height, List<String> help, List<Part> parts) { this(title, icon, color, width, height, help, parts, null); }
        Kind(String title, Material icon, String color, float width, float height, List<String> help, List<Part> parts, Cars.Spec wheels) {
            this.title = title; this.icon = icon; this.color = color; this.width = width; this.height = height; this.help = help; this.parts = parts; this.wheels = wheels;
        }
        boolean needsWater() { return this == JETSKI || this == SUBMARINE; }
        double lift() { return wheels == null ? 0 : wheels.lift(); }
        /** Left where it is when nobody is in it, instead of dropping like a minecart. */
        boolean hovers() { return needsWater() || lift() > 0; }
        String controls() { return needsWater() ? help.getLast() : String.join(". ", help); }
        static Kind of(String s) { try { return s == null ? null : valueOf(s.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return null; } }
    }

    /** Where a driven vehicle is heading. Forgotten when the driver gets out. */
    private static final class Drive {
        float yaw, pitch; double speed, wanted, fall, rolled; float lean, leaned; Vector velocity = new Vector(); Location last; int ticks;
    }
    private final Map<UUID, Drive> drives = new HashMap<>();
    private final Map<Minecart, Double> settling = new HashMap<>(); // monster trucks coming down, and how fast
    private final CashTycoon plugin;

    Vehicles(CashTycoon plugin) { this.plugin = plugin; }

    static ItemStack item(Kind k) {
        List<String> lore = new ArrayList<>(k.help);
        lore.add("Sneak to get out. Hit it to pick it up.");
        return Shop.token(k.icon, k.title, ITEM, k.name(), lore.toArray(String[]::new));
    }

    // ---- placing, boarding and picking up ----

    @EventHandler public void onUse(PlayerInteractEvent e) {
        Kind k = Kind.of(Shop.tokenOf(e.getItem(), ITEM));
        if (k == null || !e.getAction().isRightClick()) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        RayTraceResult hit = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 8, k.needsWater() ? FluidCollisionMode.ALWAYS : FluidCollisionMode.NEVER, true);
        if (hit == null || hit.getHitBlock() == null) { CashTycoon.say(p, "Look at the " + (k.needsWater() ? "water" : "ground") + " and right-click.", NamedTextColor.RED); return; }
        if (k.needsWater() && !wet(hit.getHitBlock())) { CashTycoon.say(p, "The " + k.title + " needs water. The shop sells a lake and a submarine tank.", NamedTextColor.RED); return; }
        Location at = hit.getHitPosition().toLocation(p.getWorld());
        at.setYaw(p.getLocation().getYaw());
        if (hit.getHitBlockFace() != null && !k.needsWater() && hit.getHitBlockFace() != org.bukkit.block.BlockFace.UP) at.add(hit.getHitBlockFace().getDirection().multiply(0.6));
        if (k == Kind.JETSKI && surface(at) instanceof Double top) at.setY(top - FLOAT);
        if (k.wheels != null) {
            if (wet(at.getBlock())) { CashTycoon.say(p, "The " + k.title + " doesn't float. Put it on dry land.", NamedTextColor.RED); return; }
            at.add(0, k.lift(), 0);
            if (!Cars.fits(k.wheels, at)) { CashTycoon.say(p, "There isn't enough room there. Try somewhere more open.", NamedTextColor.RED); return; }
        }
        if (!at.clone().add(0, 0.5, 0).getBlock().isPassable() || !at.clone().add(0, 1.5, 0).getBlock().isPassable()) { CashTycoon.say(p, "There isn't enough room there.", NamedTextColor.RED); return; }
        if (!plugin.mayUse(p, at)) { CashTycoon.say(p, "You can't put that in someone else's base.", NamedTextColor.RED); return; }
        e.getItem().subtract();
        spawn(k, at, p.getUniqueId());
        CashTycoon.say(p, "Right-click your " + k.title + " to get in. " + k.controls() + ". Sneak to get out.", NamedTextColor.GREEN);
    }

    static Minecart spawn(Kind k, Location at, UUID owner) {
        Minecart cart = at.getWorld().spawn(at, RideableMinecart.class, c -> {
            c.getPersistentDataContainer().set(KIND, PersistentDataType.STRING, k.name());
            c.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, owner.toString());
            c.setMaxSpeed(8);
            c.setGravity(!k.hovers());
            c.setSlowWhenEmpty(true);
            c.setDisplayBlockData(Bukkit.createBlockData(k.color.toLowerCase(Locale.ROOT)));
            c.setDisplayBlockOffset(1);
        });
        for (Part part : k.parts) cart.addPassenger(at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(new ItemStack(Material.valueOf(part.block)));
            d.setTransformation(shape(part, 0, k.lift(), 0));
            d.setTeleportDuration(3);
            d.setViewRange(3);
            d.getPersistentDataContainer().set(PART, PersistentDataType.INTEGER, k.parts.indexOf(part));
            if (part.spin != null) d.getPersistentDataContainer().set(SPIN, PersistentDataType.INTEGER, k.parts.indexOf(part));
        }));
        cart.addPassenger(at.getWorld().spawn(at, Interaction.class, i -> { i.setInteractionWidth(k.width); i.setInteractionHeight(k.height); i.setResponsive(true); }));
        return cart;
    }
    private static final double FLOAT = 0.25; // how deep a jet ski sits
    private static final float SEAT = 0.1875f; // riders, and so the model, sit this far above the bottom of a minecart
    /** lean tips the whole model sideways, in degrees, to the right if it is more than 0. */
    private static Transformation shape(Part p, double angle, double lift, float lean) {
        Quaternionf over = new Quaternionf().rotateZ((float) Math.toRadians(lean)), q = new Quaternionf(over);
        if (p.spin != null) switch (p.spin) { case "x" -> q.rotateX((float) angle); case "y" -> q.rotateY((float) angle); default -> q.rotateZ((float) angle); }
        q.rotateX((float) Math.toRadians(p.tilt));
        return new Transformation(over.transform(new Vector3f((float) p.x, (float) p.y, (float) p.z)).sub(0, SEAT + (float) lift, 0), q, new Vector3f((float) p.w, (float) p.h, (float) p.l), new Quaternionf());
    }

    static Kind kindOf(Entity e) { return e == null ? null : Kind.of(e.getPersistentDataContainer().get(KIND, PersistentDataType.STRING)); }
    /** The vehicle this belongs to, whether the click landed on the cart or on part of the model. */
    private static Entity rootOf(Entity e) {
        for (Entity at = e; at != null; at = at.getVehicle()) if (kindOf(at) != null) return at;
        return null;
    }

    @EventHandler public void onBoard(PlayerInteractEntityEvent e) {
        Entity cart = rootOf(e.getRightClicked());
        if (cart == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || p.isInsideVehicle() || p.isSneaking()) return;
        if (cart.getPassengers().stream().anyMatch(r -> r instanceof Player)) { CashTycoon.say(p, "Someone is already driving it.", NamedTextColor.RED); return; }
        cart.addPassenger(p);
    }
    @EventHandler public void onEnter(VehicleEnterEvent e) { if (kindOf(e.getVehicle()) != null && e.getEntered() instanceof Mob) e.setCancelled(true); }
    @EventHandler public void onBump(VehicleEntityCollisionEvent e) { if (kindOf(e.getVehicle()) != null) e.setCancelled(true); }
    @EventHandler public void onDamage(VehicleDamageEvent e) { if (kindOf(e.getVehicle()) != null) e.setCancelled(true); }
    @EventHandler public void onDestroy(VehicleDestroyEvent e) { if (kindOf(e.getVehicle()) != null) e.setCancelled(true); }

    @EventHandler public void onHit(PrePlayerAttackEntityEvent e) {
        Entity cart = rootOf(e.getAttacked());
        if (cart == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.getVehicle() == cart) return;
        if (cart.getPassengers().stream().anyMatch(r -> r instanceof Player)) return;
        if (!p.getUniqueId().toString().equals(cart.getPersistentDataContainer().get(OWNER, PersistentDataType.STRING)) && !p.hasPermission("tycoon.admin")) {
            CashTycoon.say(p, "This isn't yours, but you can drive it.", NamedTextColor.RED);
            return;
        }
        ItemStack back = item(kindOf(cart));
        if (p.getInventory().firstEmpty() < 0) { CashTycoon.say(p, "Your inventory is full.", NamedTextColor.RED); return; }
        remove(cart);
        p.getInventory().addItem(back);
        p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1, 1);
    }
    static void remove(Entity cart) { for (Entity r : cart.getPassengers()) if (!(r instanceof Player)) r.remove(); cart.remove(); }
    /** If a cart is ever removed some other way (/kill, for example), don't leave its model floating. */
    @EventHandler public void onGone(EntityRemoveEvent e) {
        if (kindOf(e.getEntity()) == null || e.getCause() == EntityRemoveEvent.Cause.UNLOAD) return;
        for (Entity r : e.getEntity().getPassengers()) if (!(r instanceof Player)) r.remove();
    }

    @EventHandler public void onExit(EntityDismountEvent e) {
        Kind k = kindOf(e.getDismounted());
        if (k == null || !(e.getEntity() instanceof Player p)) return;
        drives.remove(e.getDismounted().getUniqueId());
        camera(p, 0);
        e.getDismounted().setGravity(!k.hovers());
        if (k.wheels != null && e.getDismounted() instanceof Minecart c) park(c, k);
        e.getDismounted().setVelocity(new Vector());
        if (k == Kind.SUBMARINE) {
            p.removePotionEffect(PotionEffectType.NIGHT_VISION);
            p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 20 * 30, 0, false, false));
        }
        // Jumping out of a plane should be fun, not fatal.
        if (!k.needsWater()) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, height(p.getLocation()) > 4 ? 20 * 60 : 20, 0, false, false));
    }
    /** Moves the outside (F5) view further back, so the driver can see the vehicle. */
    private static void camera(Player p, double extra) {
        AttributeInstance a = p.getAttribute(Attribute.CAMERA_DISTANCE);
        if (a == null) return;
        a.removeModifier(KIND);
        if (extra > 0) a.addTransientModifier(new AttributeModifier(KIND, extra, AttributeModifier.Operation.ADD_NUMBER));
    }
    private static double height(Location l) {
        RayTraceResult r = l.getWorld().rayTraceBlocks(l, new Vector(0, -1, 0), 64, FluidCollisionMode.ALWAYS, true);
        return r == null ? 64 : l.getY() - r.getHitPosition().getY();
    }
    @EventHandler(priority = EventPriority.LOWEST) public void onQuit(PlayerQuitEvent e) { if (kindOf(e.getPlayer().getVehicle()) != null) e.getPlayer().leaveVehicle(); }
    @EventHandler public void onLand(EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL && kindOf(e.getEntity().getVehicle()) != null) e.setCancelled(true); }

    // ---- driving ----

    /** Runs every tick. */
    void tick() {
        settle();
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getVehicle() instanceof Minecart c && kindOf(c) != null) drive(p, c, kindOf(c));
    }

    private void drive(Player p, Minecart cart, Kind k) {
        Location at = cart.getLocation();
        Drive d = drives.computeIfAbsent(cart.getUniqueId(), u -> {
            Drive n = new Drive();
            for (Entity r : cart.getPassengers()) if (r instanceof ItemDisplay) { n.yaw = r.getLocation().getYaw(); break; }
            cart.setGravity(false);
            if (k.wheels != null) cart.setDerailedVelocityMod(new Vector(1, 1, 1)); // roll freely, not like a cart dragged over grass
            settling.remove(cart);
            camera(p, k == Kind.JETSKI || k == Kind.MOTORCYCLE ? 3 : k == Kind.CAR || k == Kind.SPORTSCAR ? 5 : 8);
            return n;
        });
        d.ticks++;
        Input in = p.getCurrentInput();
        int go = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0), side = (in.isLeft() ? 1 : 0) - (in.isRight() ? 1 : 0);
        float lookYaw = p.getLocation().getYaw(), lookPitch = p.getLocation().getPitch();
        // Ran into something: lose most of the speed.
        if (k.wheels == null && d.last != null && d.last.getWorld() == at.getWorld() && d.wanted > 0.25 && Math.hypot(at.getX() - d.last.getX(), at.getZ() - d.last.getZ()) < d.wanted * 0.4) { d.speed *= 0.3; d.velocity.multiply(0.3); }
        d.last = at;

        Vector v;
        switch (k) {
            case JETSKI -> {
                Double surface = surface(at);
                double max = surface == null ? 0.1 : 1.0;
                d.speed = go == 0 ? d.speed * 0.95 : d.speed + go * 0.035;
                d.speed = Math.clamp(d.speed, -0.3 * max, max);
                if (go != 0 || Math.abs(d.speed) > 0.05) d.yaw = turn(d.yaw, lookYaw, 6);
                d.pitch = turn(d.pitch, (float) (-10 * Math.max(0, d.speed)), 1);
                v = forward(d.yaw, 0).multiply(d.speed);
                v.setY(surface == null ? -0.35 : Math.clamp((surface - FLOAT - at.getY()) * 0.4, -0.3, 0.3));
                if (surface != null && Math.abs(d.speed) > 0.2) at.getWorld().spawnParticle(Particle.SPLASH, at.clone().add(forward(d.yaw, 0).multiply(-1.6)).add(0, 0.4, 0), 12, 0.3, 0.1, 0.3, 0);
            }
            case AIRPLANE -> {
                boolean ground = cart.isOnGround();
                d.speed = Math.clamp(d.speed + (go > 0 ? 0.02 : go < 0 ? -0.035 : ground ? -0.01 : 0), 0, 1.6);
                if (d.speed > 0.02 || !ground) d.yaw = turn(d.yaw, lookYaw, ground ? 3 : 4);
                if (d.speed >= 0.55) {
                    float want = Math.clamp(lookPitch, -45f, 45f);
                    if (at.getY() > at.getWorld().getMaxHeight() + 40) want = Math.max(want, 0);
                    if (ground && want > -5) want = 0;
                    d.pitch = turn(d.pitch, want, 3);
                    v = forward(d.yaw, d.pitch).multiply(d.speed);
                    if (ground && d.pitch >= 0) v.setY(-0.05);
                } else {
                    d.pitch = turn(d.pitch, ground ? 0 : 15, 2);
                    v = forward(d.yaw, 0).multiply(d.speed).setY(ground ? -0.05 : -0.35);
                }
            }
            case MOTORCYCLE, CAR, SPORTSCAR, MONSTERTRUCK -> v = roll(d, k.wheels, at, go, lookYaw);
            default -> { // helicopter and submarine
                boolean sub = k == Kind.SUBMARINE, afloat = !sub || wet(at.clone().add(0, 0.4, 0).getBlock());
                double max = sub ? 0.45 : 0.9;
                Vector want = new Vector();
                if (go > 0) want.add(forward(lookYaw, lookPitch)); else if (go < 0) want.add(forward(lookYaw, 0).multiply(-0.6));
                if (side != 0) want.add(forward(lookYaw - 90 * side, 0).multiply(0.6));
                if (want.lengthSquared() > 1) want.normalize();
                want.multiply(max);
                if (in.isJump()) want.setY(sub ? 0.3 : 0.5);
                if (!sub && at.getY() > at.getWorld().getMaxHeight() + 40) want.setY(Math.min(want.getY(), 0));
                d.velocity.add(want.subtract(d.velocity).multiply(0.12));
                if (!afloat) d.velocity.multiply(new Vector(0.7, 1, 0.7)).setY(-0.35);
                else if (sub && d.velocity.getY() > 0 && !wet(at.clone().add(0, 1.1, 0).getBlock())) d.velocity.setY(0);
                v = d.velocity.clone();
                d.yaw = turn(d.yaw, lookYaw, sub ? 5 : 7);
                d.pitch = turn(d.pitch, sub ? Math.clamp(lookPitch, -35f, 35f) * (go > 0 ? 1 : 0) : go * 12, 2);
                if (sub) {
                    if (d.ticks % 40 == 1) { p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 300, 0, false, false)); p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, false, false)); }
                    if (v.lengthSquared() > 0.01) at.getWorld().spawnParticle(Particle.BUBBLE, at.clone().add(forward(d.yaw, 0).multiply(-3.2)).add(0, 0.6, 0), 6, 0.3, 0.3, 0.3, 0);
                }
            }
        }
        d.wanted = Math.hypot(v.getX(), v.getZ());
        cart.setVelocity(v);
        p.setFallDistance(0);
        if (k.wheels != null) { if (d.ticks % 2 == 0) wheels(cart, k, d); }
        boolean spin = d.ticks % 2 == 0 && k != Kind.JETSKI && k.wheels == null;
        double turnBy = k == Kind.SUBMARINE ? 0.3 + d.wanted : k == Kind.AIRPLANE ? 0.5 + d.speed : 1.3;
        for (Entity r : cart.getPassengers()) if (r instanceof ItemDisplay m) {
            m.setRotation(d.yaw, d.pitch);
            Integer i = !spin ? null : m.getPersistentDataContainer().get(SPIN, PersistentDataType.INTEGER);
            if (i == null || i >= k.parts.size()) continue;
            m.setInterpolationDelay(0);
            m.setInterpolationDuration(2);
            m.setTransformation(shape(k.parts.get(i), (d.ticks / 2 * turnBy) % (2 * Math.PI), 0, 0));
        }
        sound(at, k, d);
        if (d.ticks % 10 == 0 && !(k.needsWater() && d.ticks > 100)) p.sendActionBar(Component.text(k == Kind.AIRPLANE
                ? "Speed " + Math.round(d.speed * 72) + " km/h" + (d.speed < 0.55 ? (cart.isOnGround() ? "   Hold forward to speed up" : "   Too slow! Hold forward") : cart.isOnGround() ? "   Look up to take off" : "   Height " + Math.round(height(at)))
                : k == Kind.HELICOPTER ? "Height " + Math.round(height(at)) + "   Jump to rise, look down and go forward to land"
                : k.wheels != null ? "Speed " + Math.round(Math.abs(d.speed) * 72) + " km/h" : k.controls(), NamedTextColor.AQUA));
    }
    /** One tick of driving on wheels. */
    private static Vector roll(Drive d, Cars.Spec s, Location at, int go, float lookYaw) {
        boolean wet = wet(at.clone().subtract(0, s.lift() - 0.2, 0).getBlock()), ground = d.fall == 0;
        double top = wet ? s.speed() * 0.25 : s.speed();
        if (ground) d.speed = go == 0 ? d.speed * 0.96 : d.speed + go * s.accel() * (go * d.speed < 0 ? 2.5 : 1);
        if (go == 0 && Math.abs(d.speed) < 0.01) d.speed = 0;
        d.speed = Math.clamp(d.speed, -0.3 * top, top);
        float before = d.yaw;
        d.yaw = turn(d.yaw, lookYaw, s.turn() * (float) Math.min(1, Math.abs(d.speed) / 0.25));
        d.lean = turn(d.lean, Math.clamp((d.yaw - before) * 5 * (float) Math.min(1, Math.abs(d.speed)), -35f, 35f), 4);
        Vector want = forward(d.yaw, 0).multiply(d.speed), v = want.lengthSquared() == 0 ? want : Cars.go(s, at, want.getX(), want.getZ());
        if (Math.hypot(v.getX(), v.getZ()) < Math.abs(d.speed) * 0.4) d.speed *= 0.5; // ran into something
        if (v.getY() > 0) d.fall = 0;
        else {
            double most = Math.min(d.fall + (wet ? 0.03 : 0.08), wet ? 0.2 : 1.5), down = Cars.drop(s, at.clone().add(v), most);
            d.fall = down < most ? 0 : most;
            v.setY(-down);
        }
        float slope = (float) -Math.toDegrees(Math.atan2(Math.clamp(v.getY(), -0.6, 0.6), Math.max(0.5, Math.abs(d.speed)))) * (d.speed < 0 ? -1 : 1);
        d.pitch = turn(d.pitch, Math.clamp(slope, -25f, 25f), 3);
        return v;
    }
    /** Turns the wheels, and leans a motorcycle into its corners. */
    private static void wheels(Minecart cart, Kind k, Drive d) {
        float lean = k == Kind.MOTORCYCLE ? d.lean : 0;
        boolean leaning = Math.abs(lean - d.leaned) > 0.5;
        if (Math.abs(d.speed) < 0.01 && !leaning) return;
        d.rolled = (d.rolled + Math.clamp(2 * d.speed / k.wheels.wheel(), -0.9, 0.9)) % (2 * Math.PI); // any faster would look like spinning backwards
        if (leaning) d.leaned = lean;
        for (Entity r : cart.getPassengers()) if (r instanceof ItemDisplay m) {
            Integer i = m.getPersistentDataContainer().get(SPIN, PersistentDataType.INTEGER);
            if (i == null && !leaning) continue;
            if (i == null) i = m.getPersistentDataContainer().get(PART, PersistentDataType.INTEGER);
            if (i == null || i >= k.parts.size()) continue;
            m.setInterpolationDelay(0);
            m.setInterpolationDuration(2);
            m.setTransformation(shape(k.parts.get(i), k.parts.get(i).spin == null ? 0 : d.rolled, k.lift(), d.leaned));
        }
    }
    /** Nobody is driving any more: stand up straight, and come down if it was left in the air. */
    private void park(Minecart cart, Kind k) {
        for (Entity r : cart.getPassengers()) if (r instanceof ItemDisplay m) {
            m.setRotation(m.getLocation().getYaw(), 0);
            Integer i = m.getPersistentDataContainer().get(PART, PersistentDataType.INTEGER);
            if (k == Kind.MOTORCYCLE && i != null && i < k.parts.size()) m.setTransformation(shape(k.parts.get(i), 0, k.lift(), 0));
        }
        if (k.lift() > 0) settling.put(cart, 0.0);
    }
    private void settle() {
        settling.entrySet().removeIf(e -> {
            Minecart cart = e.getKey();
            if (!cart.isValid()) return true;
            double most = Math.min(e.getValue() + 0.08, 1.5), down = Cars.drop(kindOf(cart).wheels, cart.getLocation(), most);
            cart.setVelocity(new Vector(0, -down, 0));
            e.setValue(down < most ? 0 : most);
            return down == 0; // only once it has stopped, or it would keep sinking
        });
    }
    private static void sound(Location at, Kind k, Drive d) {
        switch (k) {
            case HELICOPTER -> { if (d.ticks % 4 == 0) at.getWorld().playSound(at, Sound.ENTITY_PHANTOM_FLAP, 0.6f, 1.6f); }
            case AIRPLANE -> { if (d.speed > 0.05 && d.ticks % 3 == 0) at.getWorld().playSound(at, Sound.ENTITY_BEE_LOOP, 0.5f, (float) (0.5 + d.speed * 0.4)); }
            case JETSKI -> { if (Math.abs(d.speed) > 0.1 && d.ticks % 6 == 0) at.getWorld().playSound(at, Sound.ENTITY_PLAYER_SWIM, 0.4f, 1.3f); }
            case MOTORCYCLE, CAR, SPORTSCAR, MONSTERTRUCK -> {
                double low = k == Kind.MONSTERTRUCK ? 0.5 : k == Kind.CAR ? 0.6 : 0.8;
                if (d.ticks % 3 == 0 && Math.abs(d.speed) > 0.02) at.getWorld().playSound(at, Sound.ENTITY_BEE_LOOP, k == Kind.MONSTERTRUCK ? 0.8f : 0.4f, (float) (low + Math.abs(d.speed) * 0.6));
            }
            case SUBMARINE -> { if (d.ticks % 100 == 1) at.getWorld().playSound(at, Sound.BLOCK_BEACON_AMBIENT, 0.8f, 0.6f); }
        }
    }

    // ---- helpers ----

    /** Minecraft's yaw 0 looks south (+z) and positive pitch looks down. */
    private static Vector forward(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vector(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }
    static float turn(float from, float to, float most) {
        float by = ((to - from) % 360 + 540) % 360 - 180;
        return from + Math.clamp(by, -most, most);
    }
    private static boolean wet(Block b) {
        return b.getType() == Material.WATER || b.getType() == Material.KELP || b.getType() == Material.KELP_PLANT || b.getType() == Material.SEAGRASS || b.getType() == Material.TALL_SEAGRASS
                || b.getBlockData() instanceof Waterlogged w && w.isWaterlogged();
    }
    /** Height of the water surface near here, or null on dry land. */
    private static Double surface(Location at) {
        Block b = at.getBlock();
        for (int i = 1; i >= -1; i--) {
            Block here = b.getRelative(0, i, 0);
            if (wet(here) && !wet(here.getRelative(0, 1, 0))) return here.getY() + 0.89;
        }
        return wet(b) ? (Double) (at.getY() + 1) : null;
    }
}
