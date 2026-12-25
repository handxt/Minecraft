package me.cshop;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class ShopListener implements Listener {

    private final ShopManager manager;

    public ShopListener(ShopManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof ShopHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof ShopHolder holder)) return;
        e.setCancelled(true); // cegah ambil/taruh item & shift-click dari inventory player

        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;

        int slot = e.getSlot();

        // menu utama
        if (holder.category == null) {
            Category cat = manager.categoryAtMainSlot(slot);
            if (cat != null) manager.openCategory(p, cat);
            return;
        }

        // menu kategori
        Category cat = holder.category;
        if (slot == manager.backSlot(cat)) {
            manager.openMain(p);
            return;
        }
        ShopItem si = cat.items.get(slot);
        if (si == null) return;

        ClickType t = e.getClick();
        switch (t) {
            case LEFT -> manager.buy(p, si, 1);
            case SHIFT_LEFT -> manager.buy(p, si, 64);
            case RIGHT -> manager.sell(p, si, 1);
            case SHIFT_RIGHT -> manager.sell(p, si, 64);
            default -> { }
        }
    }
}
