package cashtycoon;

import java.util.*;

/** A building someone has put down, and the ground that was there before it. */
final class Placed {
    final int key;
    final UUID owner;
    Builder.Site site;
    /** World block to what it was, for every block the building dug out. */
    Map<Canvas.Cell, String> ground;

    Placed(int key, UUID owner, Builder.Site site, Map<Canvas.Cell, String> ground) { this.key = key; this.owner = owner; this.site = site; this.ground = ground; }

    String name() { return Buildings.ALL.get(site.id()).name(); }

    /** One line per kind of block: the block, then runs of "x,y,z,length" going east. */
    static List<String> pack(Map<Canvas.Cell, String> ground) {
        Map<String, List<Canvas.Cell>> kinds = new TreeMap<>();
        ground.forEach((c, b) -> kinds.computeIfAbsent(b, k -> new ArrayList<>()).add(c));
        List<String> out = new ArrayList<>();
        kinds.forEach((block, cells) -> {
            cells.sort(Comparator.comparingInt(Canvas.Cell::y).thenComparingInt(Canvas.Cell::z).thenComparingInt(Canvas.Cell::x));
            StringBuilder line = new StringBuilder(block).append('|');
            for (int i = 0, n; i < cells.size(); i += n) {
                Canvas.Cell c = cells.get(i);
                for (n = 1; i + n < cells.size() && cells.get(i + n).equals(new Canvas.Cell(c.x() + n, c.y(), c.z())); ) n++;
                line.append(i == 0 ? "" : " ").append(c.x()).append(',').append(c.y()).append(',').append(c.z()).append(',').append(n);
            }
            out.add(line.toString());
        });
        return out;
    }
    static Map<Canvas.Cell, String> unpack(List<String> lines) {
        Map<Canvas.Cell, String> out = new HashMap<>();
        for (String line : lines) {
            int bar = line.lastIndexOf('|');
            String block = line.substring(0, bar);
            for (String run : line.substring(bar + 1).split(" ")) {
                int[] v = Arrays.stream(run.split(",")).mapToInt(Integer::parseInt).toArray();
                for (int i = 0; i < v[3]; i++) out.put(new Canvas.Cell(v[0] + i, v[1], v[2]), block);
            }
        }
        return out;
    }
}
