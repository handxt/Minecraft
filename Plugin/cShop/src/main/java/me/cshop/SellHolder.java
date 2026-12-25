package me.cshop;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class SellHolder implements InventoryHolder {
    private Inventory inventory;

    public Inventory create(int rows, Component title) {
        inventory = Bukkit.createInventory(this, rows * 9, title);
        return inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}