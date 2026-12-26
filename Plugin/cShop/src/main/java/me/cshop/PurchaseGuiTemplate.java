package me.cshop;

import java.util.LinkedHashMap;
import java.util.Map;

public class PurchaseGuiTemplate {
    public String title = "&eBeli {item}";
    public final Map<Integer, PurchaseGuiSlot> slots = new LinkedHashMap<>();
}