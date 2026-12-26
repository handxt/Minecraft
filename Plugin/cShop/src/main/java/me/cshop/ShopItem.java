package me.cshop;

import org.bukkit.Material;

import java.util.List;

public class ShopItem {
    public final Material material;
    public final String name; // boleh null
    public final List<String> lore;
    public double buy;  // <0 = nonaktif
    public double sell; // <0 = nonaktif
    public final String currency; // boleh null = pakai currency kategori/default

    public ShopItem(Material material, String name, double buy, double sell) {
        this(material, name, buy, sell, null);
    }

    public ShopItem(Material material, String name, double buy, double sell, String currency) {
        this(material, name, buy, sell, currency, List.of());
    }

    public ShopItem(Material material, String name, double buy, double sell, String currency, List<String> lore) {
        this.material = material;
        this.name = name;
        this.buy = buy;
        this.sell = sell;
        this.currency = currency;
        this.lore = List.copyOf(lore == null ? List.of() : lore);
    }

    public boolean canBuy() { return buy >= 0; }
    public boolean canSell() { return sell >= 0; }
}
