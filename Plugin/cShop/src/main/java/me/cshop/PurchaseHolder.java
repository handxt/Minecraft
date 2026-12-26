package me.cshop;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class PurchaseHolder implements InventoryHolder {
    private final ShopManager.PurchaseSession session;
    private Inventory inventory;

    public PurchaseHolder(ShopManager.PurchaseSession session) {
        this.session = session;
    }

    public ShopManager.PurchaseSession getSession() {
        return session;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}