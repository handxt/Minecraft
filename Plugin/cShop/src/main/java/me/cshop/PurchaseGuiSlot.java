package me.cshop;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

public class PurchaseGuiSlot {
    public Material material = Material.AIR;
    public String name = "&f";
    public List<String> lore = new ArrayList<>();
    public String action = "none";
    public boolean item;
}