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
    public final List<Page> pages = new ArrayList<>();
    public ButtonSpec previousButton;
    public ButtonSpec backButton;
    public ButtonSpec nextButton;

    public static class Page {
        public String title;
        public int rows;
        public final Map<Integer, ShopItem> items = new LinkedHashMap<>();
    }

    public static class ButtonSpec {
        public int slot = -1;
        public String displayName = "&f";
        public List<String> lore = new ArrayList<>();
        public Material item;
    }

    public Category(String id, int guiSlot) {
        this.id = id;
        this.guiSlot = guiSlot;
    }
}
