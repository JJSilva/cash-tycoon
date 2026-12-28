package cashtycoon;

import java.io.File;
import java.util.*;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;

/** Buildings that belong to one server. Each is a file in plugins/CashTycoon/custom, and none of them are part of the plugin. */
record Custom(Buildings.Plan plan, long price) {
    static final int WIDEST = 128, TALLEST = 200, DEEPEST = 40;

    /** Reads every file. One with a mistake is skipped and reported, so it can't stop the others. */
    static List<Custom> readAll(File folder, Consumer<String> problem) {
        File[] files = folder.listFiles((d, n) -> n.endsWith(".yml"));
        List<Custom> out = new ArrayList<>();
        if (files == null) return out;
        Arrays.sort(files);
        for (File f : files) {
            try { out.add(read(f)); } catch (Exception e) { problem.accept("Skipped custom/" + f.getName() + ": " + e.getMessage()); }
        }
        return out;
    }
    private static Custom read(File f) throws Exception {
        String id = f.getName().substring(0, f.getName().length() - 4);
        if (!id.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("use only small letters, numbers, - and _ in the file name");
        if (Buildings.builtIn(id)) throw new IllegalArgumentException("the shop already has a building called " + id);
        YamlConfiguration c = new YamlConfiguration();
        c.load(f);
        Material icon = Material.matchMaterial(c.getString("icon", "OAK_DOOR"));
        if (icon == null || !icon.isItem() || icon.isAir()) throw new IllegalArgumentException("icon is not an item");
        if (!(c.get("price", 0) instanceof Number n) || n.longValue() < 0) throw new IllegalArgumentException("the price must be a whole number, 0 or more");
        Canvas plan = canvas(c.getInt("width"), c.getInt("depth"), c.getStringList("blocks"));
        for (String block : new HashSet<>(plan.cells.values())) {
            try { Bukkit.createBlockData(block); } catch (IllegalArgumentException e) { throw new IllegalArgumentException(block + " is not a block"); }
        }
        return new Custom(new Buildings.Plan(id, c.getString("name", id), icon.name(), !c.getBoolean("big"), () -> plan), n.longValue());
    }
    /** Blocks are written like the ground in buildings.yml: "block|x,y,z,length x,y,z,length". */
    static Canvas canvas(int width, int depth, List<String> blocks) {
        if (width < 1 || depth < 1 || width > WIDEST || depth > WIDEST) throw new IllegalArgumentException("width and depth must be 1 to " + WIDEST);
        if (blocks.isEmpty()) throw new IllegalArgumentException("it has no blocks");
        Canvas c = new Canvas(width, depth);
        Placed.unpack(blocks).forEach((at, block) -> {
            if (at.y() < -DEEPEST || at.y() > TALLEST) throw new IllegalArgumentException(block + " is too high or too low");
            c.set(at.x(), at.y(), at.z(), block);
        });
        return c;
    }
}
