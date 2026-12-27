package cashtycoon;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

/** The menu for moving and deleting buildings you have put down. */
final class MyBuildings implements Listener {
    private static final int PAGE = 45, BACK = 45, PREVIOUS = 48, NEXT = 50, FIND = 53, MOVE = 11, SHOWN = 13, DELETE = 15, RETURN = 18;

    /** Either the list, or the choices for one building. */
    private static final class Menu implements InventoryHolder {
        final List<Placed> list; final Placed one; final int page; boolean armed; Inventory inv;
        Menu(List<Placed> list, Placed one, int page) { this.list = list; this.one = one; this.page = page; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final CashTycoon plugin;
    MyBuildings(CashTycoon plugin) { this.plugin = plugin; }

    void open(Player p) { list(p, 0); }

    private void list(Player p, int page) {
        Menu m = new Menu(plugin.builder.ownedBy(p.getUniqueId()), null, page);
        m.inv = Bukkit.createInventory(m, 54, Component.text("My Buildings"));
        for (int i = 0; i < PAGE && page * PAGE + i < m.list.size(); i++) m.inv.setItem(i, picture(m.list.get(page * PAGE + i), "Click to move or delete"));
        if (m.list.isEmpty()) m.inv.setItem(22, Shop.icon(new ItemStack(Material.PAPER), "Nothing here yet", NamedTextColor.WHITE, List.of("Buildings you put down show up here")));
        m.inv.setItem(BACK, Shop.icon(new ItemStack(Material.ARROW), "Back", NamedTextColor.WHITE, List.of()));
        if (page > 0) m.inv.setItem(PREVIOUS, Shop.icon(new ItemStack(Material.SPECTRAL_ARROW), "Previous page", NamedTextColor.WHITE, List.of()));
        if ((page + 1) * PAGE < m.list.size()) m.inv.setItem(NEXT, Shop.icon(new ItemStack(Material.SPECTRAL_ARROW), "Next page", NamedTextColor.WHITE, List.of()));
        if (p.hasPermission("tycoon.admin")) m.inv.setItem(FIND, Shop.icon(new ItemStack(Material.SPYGLASS), "Add an older building", NamedTextColor.AQUA, List.of("Look at the building, open this menu,", "then click here")));
        p.openInventory(m.inv);
    }
    private void one(Player p, Placed b) {
        Menu m = new Menu(List.of(), b, 0);
        m.inv = Bukkit.createInventory(m, 27, Component.text(b.name()));
        draw(m);
        p.openInventory(m.inv);
    }
    private static void draw(Menu m) {
        m.inv.setItem(MOVE, Shop.icon(new ItemStack(Material.ENDER_PEARL), "Move", NamedTextColor.GREEN, List.of("Free. Everything inside comes along")));
        m.inv.setItem(SHOWN, picture(m.one, null));
        m.inv.setItem(DELETE, Shop.icon(new ItemStack(m.armed ? Material.TNT : Material.LAVA_BUCKET), m.armed ? "Click again to delete it forever!" : "Delete", NamedTextColor.RED, List.of("You don't get your money back")));
        m.inv.setItem(RETURN, Shop.icon(new ItemStack(Material.ARROW), "Back", NamedTextColor.WHITE, List.of()));
    }
    private static ItemStack picture(Placed b, String hint) {
        Builder.Site s = b.site;
        List<String> lore = new ArrayList<>(List.of("At " + (s.x() + s.wide() / 2) + " " + (s.y() + 1) + " " + (s.z() + s.deep() / 2)));
        if (hint != null) lore.add(hint);
        return Shop.icon(new ItemStack(Material.matchMaterial(Buildings.ALL.get(s.id()).icon())), b.name(), NamedTextColor.GOLD, lore);
    }

    @EventHandler public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder(false) instanceof Menu) e.setCancelled(true); }
    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != m.inv || !(e.getWhoClicked() instanceof Player p) || e.getClick() == ClickType.DOUBLE_CLICK) return;
        int slot = e.getSlot(), at = m.page * PAGE + slot;
        if (m.one == null) {
            if (slot == BACK) later(p, m, () -> plugin.shop.open(p, null));
            else if (slot == FIND && p.hasPermission("tycoon.admin")) later(p, m, () -> { p.closeInventory(); plugin.builder.adopt(p, p.getUniqueId(), p.getName()); });
            else if (slot == PREVIOUS && m.page > 0) later(p, m, () -> list(p, m.page - 1));
            else if (slot == NEXT && (m.page + 1) * PAGE < m.list.size()) later(p, m, () -> list(p, m.page + 1));
            else if (slot < PAGE && at < m.list.size()) later(p, m, () -> one(p, m.list.get(at)));
        } else if (slot == RETURN) later(p, m, () -> list(p, 0));
        else if (slot == MOVE) later(p, m, () -> { p.closeInventory(); giveDeed(p, m.one); });
        else if (slot == DELETE) {
            if (m.armed) later(p, m, () -> { p.closeInventory(); plugin.builder.delete(p, m.one); });
            else { m.armed = true; draw(m); p.playSound(p, Sound.UI_BUTTON_CLICK, 0.5f, 1.4f); }
        }
    }
    /** Menus must not be swapped in the middle of a click. */
    private void later(Player p, Menu from, Runnable r) {
        p.playSound(p, Sound.UI_BUTTON_CLICK, 0.5f, 1);
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder(false) == from) r.run(); });
    }

    private void giveDeed(Player p, Placed b) {
        if (plugin.builder.get(b.key) != b) { CashTycoon.say(p, "That building is gone.", NamedTextColor.RED); return; }
        ItemStack deed = Shop.token(Material.PAPER, "Move " + b.name(), Builder.MOVE, String.valueOf(b.key), "Hold it to see where it goes.", "Right-click to move it.", "Throw it away to leave it where it is.");
        for (ItemStack i : p.getInventory().getStorageContents()) if (deed.isSimilar(i)) { CashTycoon.say(p, "You already have the paper for moving it. Hold it and right-click.", NamedTextColor.YELLOW); return; }
        if (!p.getInventory().addItem(deed).isEmpty()) { CashTycoon.say(p, "Your inventory is full.", NamedTextColor.RED); return; }
        CashTycoon.say(p, "Hold the paper, stand where you want your " + b.name() + " and right-click.", NamedTextColor.GREEN);
    }
}
