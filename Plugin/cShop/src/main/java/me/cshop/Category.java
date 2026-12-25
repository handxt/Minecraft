package me.cshop;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Category {
    public final String id;
    public final int guiSlot;
    public String name;
    public Material icon;
    public List<String> lore = new ArrayList<>();
    public String title;
    public int rows;
    public String currency; // boleh null = pakai currency default
    public final Map<Integer, ShopItem> items = new LinkedHashMap<>();

    public Category(String id, int guiSlot) {
        this.id = id;
        this.guiSlot = guiSlot;
    }
}
