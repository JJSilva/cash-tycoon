package cashtycoon;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;

/** Turns a building's deed into real blocks: shows the outline, checks the space, then builds a bit every tick. */
final class Builder implements Listener {
    static final NamespacedKey DEED = new NamespacedKey("cashtycoon", "building");
    private static final int PER_TICK = 2500;

    /** A building at a spot in the world. `turn` is how many quarter turns clockwise it is rotated. */
    record Site(String id, Canvas plan, World world, int x, int y, int z, int turn) {
        int wide() { return turn % 2 == 0 ? plan.width : plan.depth; }
        int deep() { return turn % 2 == 0 ? plan.depth : plan.width; }
        Block at(int px, int py, int pz) {
            int w = plan.width - 1, d = plan.depth - 1;
            return switch (turn) {
                case 1 -> world.getBlockAt(x + d - pz, y + py, z + px);
                case 2 -> world.getBlockAt(x + w - px, y + py, z + d - pz);
                case 3 -> world.getBlockAt(x + pz, y + py, z + w - px);
                default -> world.getBlockAt(x + px, y + py, z + pz);
            };
        }
        boolean covers(Location l) {
            return l.getWorld() == world && l.getX() >= x && l.getX() < x + wide() && l.getZ() >= z && l.getZ() < z + deep()
                    && l.getY() >= y + 1 && l.getY() <= y + plan.height() + 1;
        }
    }
    private record Preview(Site site, String problem) {}
    private record Job(Site site, Iterator<Map.Entry<Canvas.Cell, String>> cells, Map<String, BlockData> parsed, UUID player, String name) {}

    private final CashTycoon plugin;
    private final Map<UUID, Preview> previews = new HashMap<>();
    private final List<Job> jobs = new ArrayList<>();

    Builder(CashTycoon plugin) { this.plugin = plugin; }

    static boolean holdsDeed(Player p) { return Shop.tokenOf(p.getInventory().getItemInMainHand(), DEED) != null; }

    /** The front of the building goes two blocks ahead of the player, facing them. */
    static Site siteFor(Player p, String id) {
        Canvas c = Buildings.draw(id);
        Location l = p.getLocation();
        int turn = Math.floorMod(Math.round(l.getYaw() / 90f) + 2, 4), px = l.getBlockX(), pz = l.getBlockZ(), y = l.getBlockY() - 1;
        int half = c.width / 2;
        // Looking north leaves the plan as drawn, with its front (south side) nearest the player.
        return switch (turn) {
            case 1 -> new Site(id, c, l.getWorld(), px + 2, y, pz - half, 1);
            case 2 -> new Site(id, c, l.getWorld(), px - half, y, pz + 2, 2);
            case 3 -> new Site(id, c, l.getWorld(), px - 1 - c.depth, y, pz - half, 3);
            default -> new Site(id, c, l.getWorld(), px - half, y, pz - 1 - c.depth, 0);
        };
    }

    /** Why it can't go here, or null if it can. */
    String problem(Site s) {
        if (s.y + s.plan.bottom() <= s.world.getMinHeight()) return "The ground isn't deep enough here.";
        if (s.y + s.plan.height() >= s.world.getMaxHeight()) return "It would be too tall here.";
        if (plugin.touchesBase(s.world.getName(), s.x, s.z, s.x + s.wide() - 1, s.z + s.deep() - 1, s.y + s.plan.height())) return "It would touch a tycoon base.";
        for (Job j : jobs) {
            Site o = j.site;
            if (o.world == s.world && s.x < o.x + o.wide() && o.x < s.x + s.wide() && s.z < o.z + o.deep() && o.z < s.z + s.deep()) return "Something is still being built here.";
        }
        int top = s.plan.height();
        for (int x = s.x; x < s.x + s.wide(); x++) for (int z = s.z; z < s.z + s.deep(); z++) {
            if (s.world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING) <= s.y) continue;
            for (int y = 1; y <= top; y++) if (!clearable(s.world.getBlockAt(x, s.y + y, z))) return "Something is in the way. Find a bigger flat space.";
        }
        for (Canvas.Cell c : s.plan.cells.keySet()) if (c.y() <= 0) {
            Block b = s.at(c.x(), c.y(), c.z());
            if (b.getType().getHardness() < 0 || b.getType() == Material.CHEST || b.getState(false) instanceof TileState) return "The ground here can't be dug up.";
        }
        return null;
    }
    private static boolean clearable(Block b) { return b.isEmpty() || (!b.isLiquid() && b.isReplaceable()) || Tag.FLOWERS.isTagged(b.getType()); }

    /** Lets protection plugins such as WorldGuard say no, by asking about spots across the building. */
    @SuppressWarnings("removal")
    private boolean allowed(Player p, Site s) {
        for (int x = 0; ; x = Math.min(x + 6, s.wide() - 1)) {
            for (int z = 0; ; z = Math.min(z + 6, s.deep() - 1)) {
                for (int y : new int[] {0, 1, s.plan.height()}) {
                    Block b = s.world.getBlockAt(s.x + x, s.y + y, s.z + z);
                    BlockPlaceEvent e = new BlockPlaceEvent(b, b.getState(), b.getRelative(BlockFace.DOWN), p.getInventory().getItemInMainHand(), p, true, EquipmentSlot.HAND);
                    if (!e.callEvent() || !e.canBuild()) return false;
                }
                if (z == s.deep() - 1) break;
            }
            if (x == s.wide() - 1) return true;
        }
    }

    @EventHandler public void onUse(PlayerInteractEvent e) {
        String id = Shop.tokenOf(e.getItem(), DEED);
        if (id == null || !e.getAction().isRightClick()) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND || !Buildings.ALL.containsKey(id)) return;
        Player p = e.getPlayer();
        Site s = siteFor(p, id);
        String problem = problem(s);
        if (problem == null) for (Player o : s.world.getPlayers()) if (o.getGameMode() != GameMode.SPECTATOR && s.covers(o.getLocation())) problem = o.getName() + " is standing in the way.";
        if (problem == null && !allowed(p, s)) problem = "You can't build here.";
        if (problem != null) { CashTycoon.say(p, problem, NamedTextColor.RED); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 0.7f, 1); return; }
        e.getItem().subtract();
        previews.remove(p.getUniqueId());
        List<Map.Entry<Canvas.Cell, String>> order = new ArrayList<>(s.plan.cells.entrySet());
        order.sort(java.util.Comparator.comparingInt(c -> c.getKey().y()));
        jobs.add(new Job(s, order.iterator(), new HashMap<>(), p.getUniqueId(), Buildings.ALL.get(id).name()));
        CashTycoon.say(p, "Building your " + Buildings.ALL.get(id).name() + "...", NamedTextColor.GREEN);
    }

    /** Runs every tick. */
    void tick() {
        for (Iterator<Job> i = jobs.iterator(); i.hasNext(); ) {
            Job j = i.next();
            if (!work(j, PER_TICK)) { j.site.world.playSound(j.site.at(j.site.plan.width / 2, 1, j.site.plan.depth - 1).getLocation(), Sound.BLOCK_STONE_PLACE, 1, 0.8f); continue; }
            i.remove();
            Player p = Bukkit.getPlayer(j.player);
            if (p == null) continue;
            CashTycoon.say(p, "Your " + j.name + " is ready!", NamedTextColor.GOLD);
            p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1);
        }
        if (Bukkit.getCurrentTick() % 10 == 0) for (Player p : Bukkit.getOnlinePlayers()) preview(p);
    }
    /** True when the building is done. */
    private static boolean work(Job j, int limit) {
        StructureRotation turn = StructureRotation.values()[j.site.turn];
        for (int n = 0; n < limit; n++) {
            if (!j.cells.hasNext()) return true;
            Map.Entry<Canvas.Cell, String> e = j.cells.next();
            BlockData d = j.parsed.computeIfAbsent(e.getValue(), t -> { BlockData made = Bukkit.createBlockData(t); made.rotate(turn); return made; });
            j.site.at(e.getKey().x(), e.getKey().y(), e.getKey().z()).setBlockData(d, false);
        }
        return !j.cells.hasNext();
    }
    /** The server is stopping, so don't leave half a building. */
    void finishAll() { jobs.forEach(j -> work(j, Integer.MAX_VALUE)); jobs.clear(); }

    private void preview(Player p) {
        String id = Shop.tokenOf(p.getInventory().getItemInMainHand(), DEED);
        if (id == null || !Buildings.ALL.containsKey(id)) { previews.remove(p.getUniqueId()); return; }
        Site s = siteFor(p, id);
        Preview was = previews.get(p.getUniqueId());
        if (was == null || !was.site.equals(s) || Bukkit.getCurrentTick() % 40 == 0) previews.put(p.getUniqueId(), was = new Preview(s, problem(s)));
        p.sendActionBar(was.problem == null ? Component.text("Right-click to build it here", NamedTextColor.GREEN) : Component.text(was.problem, NamedTextColor.RED));
        Particle.DustOptions dust = new Particle.DustOptions(was.problem == null ? Color.LIME : Color.RED, 2);
        double x1 = s.x, z1 = s.z, x2 = x1 + s.wide(), z2 = z1 + s.deep(), y1 = s.y + 1.1, y2 = s.y + 1 + s.plan.height(), step = Math.max(1, (x2 - x1 + z2 - z1) / 50);
        for (double y : new double[] {y1, y2}) {
            for (double x = x1; x <= x2; x += step) { dot(p, x, y, z1, dust); dot(p, x, y, z2, dust); }
            for (double z = z1; z <= z2; z += step) { dot(p, x1, y, z, dust); dot(p, x2, y, z, dust); }
        }
        for (double y = y1; y <= y2; y += step) for (double x : new double[] {x1, x2}) for (double z : new double[] {z1, z2}) dot(p, x, y, z, dust);
    }
    private static void dot(Player p, double x, double y, double z, Particle.DustOptions dust) { p.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust, true); }

    @EventHandler public void onQuit(PlayerQuitEvent e) { previews.remove(e.getPlayer().getUniqueId()); }
}
