package cashtycoon;
import cashtycoon.Canvas.Cell;
import java.util.*;
/** Walks into every building from the front and checks that the furniture and ladders can be reached. */
public class WalkTest {
    private static final Map<String, Boolean> OPEN = new HashMap<>(), TALL = new HashMap<>(), FLOATS = new HashMap<>(); // a million blocks, but few kinds
    static boolean open(String b) { return b == null || OPEN.computeIfAbsent(b, k -> k.matches(".*(_door\\[|_gate|carpet|ladder|water$|water\\[|coral\\[|pickle|torch|poppy|dandelion|orchid|allium|daisy|tulip|wheat|carrots|dead_bush|button|_mushroom$|cobweb|bluet|fern|lily_of).*")); }
    static boolean tall(String b) { return b != null && TALL.computeIfAbsent(b, k -> k.matches(".*(_fence|_wall)(\\[.*)?") && !k.contains("gate")); }
    static boolean floats(String b) { return b != null && FLOATS.computeIfAbsent(b, k -> k.contains("ladder") || k.contains("water") && !k.contains("logged") && !k.contains("cauldron")); }
    static Set<Cell> walk(Canvas c) {
        int h = c.height() + 3;
        Set<Cell> seen = new HashSet<>(); Deque<Cell> todo = new ArrayDeque<>();
        for (int x = -1; x <= c.width; x++) todo.add(new Cell(x, 1, c.depth));
        while (!todo.isEmpty()) {
            Cell p = todo.poll();
            if (p.x() < -1 || p.z() < -1 || p.x() > c.width || p.z() > c.depth || p.y() > h || p.y() < c.bottom()) continue;
            if (!open(c.get(p.x(), p.y(), p.z())) || !open(c.get(p.x(), p.y() + 1, p.z())) || !seen.add(p)) continue;
            String here = c.get(p.x(), p.y(), p.z()), below = c.get(p.x(), p.y() - 1, p.z());
            boolean stand = floats(here) || p.y() == 1 && below == null || !open(below) || floats(below);
            if (floats(here)) todo.add(new Cell(p.x(), p.y() + 1, p.z()));
            if (floats(here) || floats(below) || !stand) todo.add(new Cell(p.x(), p.y() - 1, p.z()));
            if (!stand) continue;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                todo.add(new Cell(p.x() + d[0], p.y(), p.z() + d[1]));
                if (!tall(c.get(p.x() + d[0], p.y(), p.z() + d[1])) && open(c.get(p.x(), p.y() + 2, p.z()))) todo.add(new Cell(p.x() + d[0], p.y() + 1, p.z() + d[1]));
            }
        }
        return seen;
    }
    public static void main(String[] a) throws Exception {
        String shop = java.nio.file.Files.readString(java.nio.file.Path.of("resources/shop.yml"));
        for (String id : Buildings.ALL.keySet()) if (!shop.contains("\n  " + id + ": ")) throw new AssertionError(id + " has no price in shop.yml");
        Map<Cell, String> dug = new HashMap<>();
        for (int i = 0; i < 900; i++) dug.put(new Cell(i % 30 - 15, -61 - i / 400, i / 30), i % 7 == 0 ? "minecraft:stone" : "minecraft:grass_block[snowy=false]");
        if (!Placed.unpack(Placed.pack(dug)).equals(dug)) throw new AssertionError("the ground isn't saved right");
        Canvas given = Custom.canvas(4, 3, List.of("minecraft:oak_door[facing=north,half=lower]|1,1,2,1", "stone|0,0,0,4 0,0,1,4", "dirt|2,-3,1,1")).finish();
        if (given.cells.size() != 10 || !"stone".equals(given.get(3, 0, 1)) || given.height() != 1 || given.bottom() != -3) throw new AssertionError("a custom building isn't read right");
        for (String wrong : new String[] {"stone|3,0,0,2", "stone|0,-1,3,1", "stone|0,900,0,1", "stone", "stone|1,2"}) {
            try { Custom.canvas(4, 3, List.of(wrong)); } catch (RuntimeException e) { continue; }
            throw new AssertionError("a custom building with a mistake was accepted: " + wrong);
        }
        Canvas pyramid = Buildings.draw("emeraldmansion");
        if (pyramid.cells.size() != EmeraldMansion.BLOCKS) throw new AssertionError("the pyramid has " + pyramid.cells.size() + " blocks");
        Set<Cell> climbed = walk(pyramid);
        int beacons = 0, middle = pyramid.width / 2;
        for (int s = 0; s <= EmeraldMansion.STORIES; s++) for (int side : new int[] {-1, 1}) { // up to the roof, and out on every terrace
            int out = EmeraldMansion.HALF - EmeraldMansion.SETBACK * s + (s == EmeraldMansion.STORIES ? 4 : 3);
            if (!climbed.contains(new Cell(middle + side * out, 1 + s * EmeraldMansion.STORY, middle)) && s > 0) throw new AssertionError("can't get out on story " + s);
        }
        for (Map.Entry<Cell, String> e : pyramid.cells.entrySet()) if (e.getValue().equals("beacon")) {
            Cell k = e.getKey(); beacons++;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (!"emerald_block".equals(pyramid.get(k.x() + x, k.y() - 1, k.z() + z))) throw new AssertionError("a beacon has no power at " + k);
            for (int y = k.y() + 1; y <= pyramid.height(); y++) if (pyramid.get(k.x(), y, k.z()) != null && !pyramid.get(k.x(), y, k.z()).endsWith("glass")) throw new AssertionError("a beacon is covered at " + k);
        }
        if (beacons != 29) throw new AssertionError(beacons + " beacons");
        int bad = 0, n = 0;
        for (Buildings.Plan p : Buildings.ALL.values()) {
            Canvas c = Buildings.draw(p.id()); Set<Cell> seen = walk(c); List<String> missed = new ArrayList<>();
            for (Map.Entry<Cell, String> e : c.cells.entrySet()) {
                if (!e.getValue().matches(".*(_bed\\[.*foot|chest\\[|crafting_table|furnace|ladder|_door\\[.*lower|enchanting|anvil|smithing).*")) continue;
                n++; Cell k = e.getKey(); boolean ok = false;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -2; dy <= 1; dy++) ok |= seen.contains(new Cell(k.x() + dx, k.y() + dy, k.z() + dz));
                if (e.getValue().contains("ladder")) ok = seen.contains(k);
                if (!ok) missed.add(e.getValue().replaceAll("\\[.*", "") + "@" + k.x() + "," + k.y() + "," + k.z());
            }
            if (!missed.isEmpty()) { bad++; System.out.println("can't reach in " + p.id() + ": " + missed); }
        }
        if (bad > 0) throw new AssertionError(bad + " buildings can't be fully explored");
        System.out.println(n + " things reachable in " + Buildings.ALL.size() + " buildings");
    }
}
