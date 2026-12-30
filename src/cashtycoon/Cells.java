package cashtycoon;

import cashtycoon.Canvas.Cell;
import java.util.*;

/**
 * The blocks of a drawing. It works like a map from cell to block, but takes two bytes a cell instead of about a hundred,
 * so a million blocks fit easily. Going through it always runs bottom to top, then north to south, then west to east.
 */
final class Cells extends AbstractMap<Cell, String> {
    private final int width, depth;
    private final TreeMap<Integer, char[]> layers = new TreeMap<>();
    private final List<String> blocks = new ArrayList<>(Collections.singletonList(null)); // number 0 is nothing
    private final Map<String, Character> numbers = new HashMap<>();
    private int size;

    Cells(int width, int depth) { this.width = width; this.depth = depth; }

    String at(int x, int y, int z) {
        if (x < 0 || z < 0 || x >= width || z >= depth) return null;
        char[] layer = layers.get(y);
        return layer == null ? null : blocks.get(layer[z * width + x]);
    }
    private String set(int x, int y, int z, String block) {
        char[] layer = layers.computeIfAbsent(y, k -> new char[width * depth]);
        int i = z * width + x;
        String was = blocks.get(layer[i]);
        layer[i] = block == null ? 0 : numbers.computeIfAbsent(block, b -> {
            if (blocks.size() > Character.MAX_VALUE) throw new IllegalArgumentException("too many kinds of block");
            blocks.add(b);
            return (char) (blocks.size() - 1);
        });
        size += (block == null ? 0 : 1) - (was == null ? 0 : 1);
        return was;
    }

    @Override public int size() { return size; }
    @Override public String get(Object o) { return o instanceof Cell c ? at(c.x(), c.y(), c.z()) : null; }
    @Override public boolean containsKey(Object o) { return get(o) != null; }
    @Override public String put(Cell c, String block) {
        if (c.x() < 0 || c.z() < 0 || c.x() >= width || c.z() >= depth) throw new IllegalArgumentException(c + " is outside the plan");
        return set(c.x(), c.y(), c.z(), Objects.requireNonNull(block));
    }
    @Override public String remove(Object o) { return o instanceof Cell c && containsKey(c) ? set(c.x(), c.y(), c.z(), null) : null; }

    @Override public Set<Map.Entry<Cell, String>> entrySet() {
        return new AbstractSet<>() {
            @Override public int size() { return size; }
            @Override public Iterator<Map.Entry<Cell, String>> iterator() { return new Walk(); }
        };
    }
    private final class Walk implements Iterator<Map.Entry<Cell, String>> {
        private final Iterator<Map.Entry<Integer, char[]>> up = layers.entrySet().iterator();
        private int y, i;
        private char[] layer = {};

        @Override public boolean hasNext() {
            while (true) {
                while (i < layer.length) { if (layer[i] != 0) return true; i++; }
                if (!up.hasNext()) return false;
                Map.Entry<Integer, char[]> next = up.next();
                y = next.getKey(); layer = next.getValue(); i = 0;
            }
        }
        @Override public Map.Entry<Cell, String> next() {
            if (!hasNext()) throw new NoSuchElementException();
            Cell c = new Cell(i % width, y, i / width);
            return new SimpleEntry<>(c, blocks.get(layer[i++])) {
                @Override public String setValue(String block) { put(c, block); return super.setValue(block); }
            };
        }
    }
}
