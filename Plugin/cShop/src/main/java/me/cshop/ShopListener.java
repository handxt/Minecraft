package me.cshop;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ShopListener implements Listener {

    private final CShop plugin;
    private final ShopManager manager;
    private final long cooldownMs;
    private final Map<UUID, Long> lastClick = new HashMap<>();

    public ShopListener(CShop plugin, ShopManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.cooldownMs = Math.max(0, plugin.getConfig().getInt("click-cooldown-ms", 250));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof ShopHolder
                || e.getView().getTopInventory().getHolder() instanceof PurchaseHolder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        InventoryHolder rawHolder = e.getView().getTopInventory().getHolder();
        if (rawHolder instanceof PurchaseHolder purchaseHolder) {
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p)) return;
            if (e.getClickedInventory() == null || !e.getClickedInventory().equals(p.getOpenInventory().getTopInventory())) return;
            manager.handlePurchaseClick(p, purchaseHolder.getSession(), e.getSlot());
            return;
        }
        if (!(rawHolder instanceof ShopHolder holder)) return;
        e.setCancelled(true); // cegah ambil/taruh item & shift-click dari inventory player

        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || !e.getClickedInventory().equals(p.getOpenInventory().getTopInventory())) return;

        long now = System.currentTimeMillis();
        Long last = lastClick.get(p.getUniqueId());
        if (last != null && now - last < cooldownMs) return;
        lastClick.put(p.getUniqueId(), now);

        int slot = e.getSlot();

        // menu utama
        if (holder.category == null) {
            Category cat = manager.categoryAtMainSlot(slot);
            if (cat != null) manager.openCategory(p, cat);
            return;
        }

        // menu kategori
        Category cat = holder.category;
        if (cat.pages.isEmpty()) return;

        String action = manager.categoryButtonAction(cat, holder.page, slot);
        if ("back".equals(action)) {
            manager.openMain(p);
            return;
        }
        if ("previous".equals(action)) {
            if (holder.page > 0) manager.openCategory(p, cat, holder.page - 1);
            else p.sendMessage(ShopManager.c(manager.msg("page-nav-unavailable")));
            return;
        }
        if ("next".equals(action)) {
            if (holder.page + 1 < cat.pages.size()) manager.openCategory(p, cat, holder.page + 1);
            else p.sendMessage(ShopManager.c(manager.msg("page-nav-unavailable")));
            return;
        }

        Category.Page page = cat.pages.get(Math.max(0, Math.min(cat.pages.size() - 1, holder.page)));
        ShopItem si = page.items.get(slot);
        if (si == null) return;

        if (si.canBuy()) {
            manager.openPurchaseGui(p, cat, holder.page, si);
        } else {
            p.sendMessage(ShopManager.c(manager.msg("not-for-sale")));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        if (e.getView().getTopInventory().getHolder() instanceof PurchaseHolder purchaseHolder) {
            ShopManager.PurchaseSession s = purchaseHolder.getSession();
            if (s != null && !s.processing) manager.removePurchaseSession(p);
            return;
        }
        if (!(e.getView().getTopInventory().getHolder() instanceof SellHolder)) return;
        ShopManager.SellSession s = manager.getSession(p);
        if (s == null || s.processing) return;
        Bukkit.getScheduler().runTask(plugin, () -> finishSellGui(p, s));
    }

    private void finishSellGui(Player p, ShopManager.SellSession s) {
        if (manager.getSession(p) != s) return;
        if (!p.isOnline()) {
            manager.returnAllGuiItems(p, s);
            manager.removeSession(p);
            return;
        }
        if (manager.processSellGui(p, s)) {
            manager.removeSession(p);
        } else {
            p.sendMessage(ShopManager.c(manager.msg("sell-gui-partial")));
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && manager.getSession(p) == s) p.openInventory(s.gui);
            });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        ShopManager.PurchaseSession purchase = manager.getPurchaseSession(e.getPlayer());
        if (purchase != null) {
            manager.removePurchaseSession(e.getPlayer());
            return;
        }
        ShopManager.SellSession s = manager.getSession(e.getPlayer());
        if (s == null) return;
        if (!manager.returnAllGuiItems(e.getPlayer(), s)) {
            plugin.getLogger().warning("Gagal mengembalikan semua item pada quit untuk " + e.getPlayer().getName() + "; sisa item ada di GUI jual.");
        }
        manager.removeSession(e.getPlayer());
    }
}
