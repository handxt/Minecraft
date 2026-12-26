package me.cshop;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import net.kyori.adventure.text.Component;

public class ShopHolder implements InventoryHolder {
    public final Category category; // null = menu utama
    public int page;
    private Inventory inventory;

    public ShopHolder(Category category) {
        this(category, 0);
    }

    public ShopHolder(Category category, int page) {
        this.category = category;
        this.page = page;
    }

    public Inventory create(int rows, Component title) {
        inventory = Bukkit.createInventory(this, rows * 9, title);
        return inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
