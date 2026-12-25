package me.cshop;

import org.bukkit.Material;

public class ShopItem {
    public final Material material;
    public final String name; // boleh null
    public final double buy;  // <0 = nonaktif
    public final double sell; // <0 = nonaktif

    public ShopItem(Material material, String name, double buy, double sell) {
        this.material = material;
        this.name = name;
        this.buy = buy;
        this.sell = sell;
    }

    public boolean canBuy() { return buy >= 0; }
    public boolean canSell() { return sell >= 0; }
}
