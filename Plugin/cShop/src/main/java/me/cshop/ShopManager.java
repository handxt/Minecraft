package me.cshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public class ShopManager {

    private final CShop plugin;
    private final CurrencyService currencyService;
    private String mainTitle = "&8Shop";
    private int mainRows = 6;
    private final Map<String, Category> categories = new LinkedHashMap<>();
    private final Map<UUID, SellSession> sellSessions = new HashMap<>();
    private final Map<UUID, PurchaseSession> purchaseSessions = new HashMap<>();
    private final Map<String, PurchaseGuiTemplate> purchaseGuiOverrides = new LinkedHashMap<>();
    private PurchaseGuiTemplate globalPurchaseGui;

    private static final int SELL_ROWS = 6;
    private static final int PURCHASE_ROWS = 4;

    public ShopManager(CShop plugin, CurrencyService currencyService) {
        this.plugin = plugin;
        this.currencyService = currencyService;
    }

    /* ---------------- util ---------------- */

    public static Component c(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s)
                .decoration(TextDecoration.ITALIC, false);
    }

    public String msg(String key, String... pairs) {
        String s = plugin.getConfig().getString("messages." + key, key);
        for (int i = 0; i + 1 < pairs.length; i += 2) s = s.replace("{" + pairs[i] + "}", pairs[i + 1]);
        return plugin.getConfig().getString("prefix", "") + s;
    }

    public static String pretty(Material m) {
        String[] parts = m.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    public int categoryCount() { return categories.size(); }

    /* ---------------- load ---------------- */

    public void load() {
        categories.clear();
        File shopsDir = new File(plugin.getDataFolder(), "Shops");
        File mainFile = new File(shopsDir, "config.yml");
        YamlConfiguration main = YamlConfiguration.loadConfiguration(mainFile);

        mainTitle = main.getString("title", "&8Shop");
        mainRows = Math.max(1, Math.min(6, main.getInt("rows", 6)));

        ConfigurationSection cats = main.getConfigurationSection("categories");
        if (cats == null) return;

        for (String id : cats.getKeys(false)) {
            ConfigurationSection cs = cats.getConfigurationSection(id);
            if (cs == null) continue;
            int guiSlot = Integer.parseInt(String.valueOf(cs.get("gui-slot", 0)).trim());
            String path = cs.getString("file");
            if (path == null) {
                plugin.getLogger().warning("Kategori '" + id + "' tidak punya 'file'.");
                continue;
            }
            File f = new File(shopsDir, path);
            if (!f.exists()) {
                plugin.getLogger().warning("File kategori tidak ditemukan: " + f.getPath());
                continue;
            }
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            Category cat = new Category(id, guiSlot);
            cat.name = y.getString("name", "&f" + id);
            Material icon = Material.matchMaterial(y.getString("icon", "CHEST"));
            cat.icon = icon == null ? Material.CHEST : icon;
            cat.lore = y.getStringList("lore");
            cat.title = y.getString("title", cat.name);
            cat.rows = Math.max(1, Math.min(6, y.getInt("rows", 6)));
            cat.currency = y.getString("currency");

            ConfigurationSection pagesSection = y.getConfigurationSection("pages");
            if (pagesSection != null) {
                for (String key : pagesSection.getKeys(false)) {
                    ConfigurationSection ps = pagesSection.getConfigurationSection(key);
                    if (ps == null) continue;
                    Category.Page page = new Category.Page();
                    page.title = ps.getString("title");
                    page.rows = Math.max(1, Math.min(6, ps.getInt("rows", cat.rows)));
                    loadPageItems(ps, page, f.getName(), cat.currency);
                    cat.pages.add(page);
                }
            }
            if (cat.pages.isEmpty()) {
                Category.Page page = new Category.Page();
                page.title = null;
                page.rows = cat.rows;
                loadPageItems(y, page, f.getName(), cat.currency);
                cat.pages.add(page);
            }

            ConfigurationSection buttons = y.getConfigurationSection("button");
            if (buttons != null) {
                cat.previousButton = parseButton(buttons.getConfigurationSection("previous_button"));
                cat.backButton = parseButton(buttons.getConfigurationSection("back_button"));
                cat.nextButton = parseButton(buttons.getConfigurationSection("next_button"));
            }
            categories.put(id, cat);
        }
        loadPurchaseGuis();
        unifyPrices();
    }

    private void loadPageItems(ConfigurationSection source, Category.Page page, String file, String categoryCurrency) {
        ConfigurationSection items = source.getConfigurationSection("items");
        if (items == null) return;
        for (String key : items.getKeys(false)) {
            ConfigurationSection is = items.getConfigurationSection(key);
            if (is == null) continue;
            Material mat = Material.matchMaterial(is.getString("material", ""));
            if (mat == null || !mat.isItem()) {
                plugin.getLogger().warning("Material tidak valid di " + file + " > " + key);
                continue;
            }
            int slot = is.getInt("slot", -1);
            if (slot < 0 || slot >= page.rows * 9) {
                plugin.getLogger().warning("Slot tidak valid di " + file + " > " + key);
                continue;
            }
            if (page.items.containsKey(slot)) {
                plugin.getLogger().warning("Slot " + slot + " duplikat di " + file + " > " + key);
                continue;
            }
            double buy = is.getDouble("buy", -1);
            double sell = is.getDouble("sell", -1);
            if (buy < -1 || sell < -1) {
                plugin.getLogger().warning("Harga tidak valid di " + file + " > " + key);
                continue;
            }
            String itemCurrency = is.getString("currency");
            if (itemCurrency == null || itemCurrency.isBlank()) {
                itemCurrency = categoryCurrency;
            }
            page.items.put(slot, new ShopItem(mat, is.getString("name"), buy, sell, itemCurrency, parseLore(is)));
        }
    }

    private List<String> parseLore(ConfigurationSection sec) {
        if (sec == null) return new ArrayList<>();
        if (sec.isList("lore")) return new ArrayList<>(sec.getStringList("lore"));
        if (sec.isString("lore")) return new ArrayList<>(List.of(sec.getString("lore")));
        return new ArrayList<>();
    }

    private Category.ButtonSpec parseButton(ConfigurationSection sec) {
        if (sec == null) return null;
        int slot = sec.getInt("slot", -1);
        Material mat = Material.matchMaterial(sec.getString("item", sec.getString("material", "")));
        if (slot < 0 || slot >= 54 || mat == null) {
            plugin.getLogger().warning("Button tidak valid (slot/item): " + sec.getKeys(false) + " di " + "button");
            return null;
        }
        Category.ButtonSpec button = new Category.ButtonSpec();
        button.slot = slot;
        button.item = mat;
        button.displayName = sec.getString("display_name", "&f");
        button.lore = parseLore(sec);
        return button;
    }

    private void unifyPrices() {
        Map<Material, Double> buyPrices = new HashMap<>();
        Map<Material, Double> sellPrices = new HashMap<>();
        for (Category cat : categories.values()) {
            forEachShopItem(cat, si -> {
                if (si.buy >= 0) {
                    Double old = buyPrices.putIfAbsent(si.material, si.buy);
                    if (old != null && old != si.buy) {
                        plugin.getLogger().warning("Harga beli " + si.material + " disamakan ke " + old + " (kategori pertama).");
                        si.buy = old;
                    }
                }
                if (si.sell >= 0) {
                    Double old = sellPrices.putIfAbsent(si.material, si.sell);
                    if (old != null && old != si.sell) {
                        plugin.getLogger().warning("Harga jual " + si.material + " disamakan ke " + old + " (kategori pertama).");
                        si.sell = old;
                    }
                }
            });
        }
    }

    private void forEachShopItem(Category cat, Consumer<ShopItem> action) {
        for (Category.Page page : cat.pages) {
            for (ShopItem si : page.items.values()) action.accept(si);
        }
    }

    /* ---------------- GUI ---------------- */

    public void openMain(Player p) {
        ShopHolder holder = new ShopHolder(null);
        Inventory inv = holder.create(mainRows, c(mainTitle));

        String fm = plugin.getConfig().getString("filler.material", "");
        if (!fm.isEmpty()) {
            Material m = Material.matchMaterial(fm);
            if (m != null) {
                ItemStack filler = new ItemStack(m);
                ItemMeta meta = filler.getItemMeta();
                meta.displayName(c(plugin.getConfig().getString("filler.name", " ")));
                filler.setItemMeta(meta);
                for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);
            }
        }

        for (Category cat : categories.values()) {
            if (cat.guiSlot < 0 || cat.guiSlot >= inv.getSize()) continue;
            ItemStack it = new ItemStack(cat.icon);
            ItemMeta meta = it.getItemMeta();
            meta.displayName(c(cat.name));
            List<Component> lore = new ArrayList<>();
            for (String l : cat.lore) lore.add(c(l));
            meta.lore(lore);
            it.setItemMeta(meta);
            inv.setItem(cat.guiSlot, it);
        }
        p.openInventory(inv);
    }

    public void openCategory(Player p, Category cat) {
        openCategory(p, cat, 0);
    }

    public void openCategory(Player p, Category cat, int pageIndex) {
        if (cat.pages.isEmpty()) return;
        int page = Math.max(0, Math.min(cat.pages.size() - 1, pageIndex));
        Category.Page pg = cat.pages.get(page);
        ShopHolder holder = new ShopHolder(cat, page);
        Inventory inv = holder.create(pg.rows, c(pageTitle(cat, pg, page)));

        for (Map.Entry<Integer, ShopItem> e : pg.items.entrySet()) {
            ShopItem si = e.getValue();
            ItemStack it = new ItemStack(si.material);
            ItemMeta meta = it.getItemMeta();
            meta.displayName(c(si.name != null ? si.name : "&f" + pretty(si.material)));
            List<Component> lore = new ArrayList<>();
            if (!si.lore.isEmpty()) {
                for (String l : si.lore) lore.add(c(l));
                lore.add(c(""));
            } else {
                lore.add(c(""));
            }
            lore.add(c(si.canBuy()
                    ? plugin.getConfig().getString("lore.buy", "").replace("{price}", priceFor(si, si.buy))
                    : plugin.getConfig().getString("lore.cannot-buy", "")));
            lore.add(c(si.canSell()
                    ? plugin.getConfig().getString("lore.sell", "").replace("{price}", priceFor(si, si.sell))
                    : plugin.getConfig().getString("lore.cannot-sell", "")));
            if (si.lore.isEmpty()) {
                lore.add(c(""));
                String hintBuy = plugin.getConfig().getString("lore.hint-buy", "");
                String hintSell = plugin.getConfig().getString("lore.hint-sell", "");
                if (si.canBuy() && !hintBuy.isBlank()) lore.add(c(hintBuy));
                if (si.canSell() && !hintSell.isBlank()) lore.add(c(hintSell));
            }
            meta.lore(lore);
            it.setItemMeta(meta);
            inv.setItem(e.getKey(), it);
        }

        if (page == 0) {
            if (cat.backButton != null) {
                placeButton(inv, cat.backButton);
            } else {
                inv.setItem(backSlot(cat, page), defaultBackButton(cat));
            }
        }
        if (page > 0 && cat.previousButton != null) placeButton(inv, cat.previousButton);
        if (page < cat.pages.size() - 1 && cat.nextButton != null) placeButton(inv, cat.nextButton);
        p.openInventory(inv);
    }

    public void openPurchaseGui(Player p, Category cat, int page, ShopItem si) {
        if (cat == null || si == null) return;
        if (!si.canBuy()) {
            p.sendMessage(c(msg("not-for-sale")));
            return;
        }
        if (purchaseSessions.containsKey(p.getUniqueId())) {
            p.sendMessage(c(msg("purchase-gui-open")));
            return;
        }
        int safePage = Math.max(0, Math.min(cat.pages.size() - 1, page));
        PurchaseGuiTemplate template = purchaseGuiFor(cat.id);
        PurchaseSession session = new PurchaseSession(cat, safePage, si, template, 1);
        PurchaseHolder holder = new PurchaseHolder(session);
        Inventory inv = Bukkit.createInventory(holder, PURCHASE_ROWS * 9, c(resolvePurchaseTitle(template.title, si)));
        session.gui = inv;
        holder.setInventory(inv);
        purchaseSessions.put(p.getUniqueId(), session);
        refreshPurchaseGui(p, session);
        p.openInventory(inv);
    }

    private String resolvePurchaseTitle(String template, ShopItem si) {
        String name = si.name != null && !si.name.isBlank() ? si.name : pretty(si.material);
        return (template == null ? "&eBeli {item}" : template).replace("{item}", name);
    }

    private PurchaseGuiTemplate purchaseGuiFor(String categoryId) {
        PurchaseGuiTemplate override = purchaseGuiOverrides.get(categoryId);
        return override != null ? override : globalPurchaseGui;
    }

    private void loadPurchaseGuis() {
        File file = new File(plugin.getDataFolder(), "Shops/gui.yml");
        PurchaseGuiTemplate global = defaultPurchaseGui();
        purchaseGuiOverrides.clear();
        if (file.exists()) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection globalSection = y.getConfigurationSection("global");
            if (globalSection != null) global = parsePurchaseGuiSection(globalSection);
            if (global.title == null || global.title.isBlank()) global.title = "&eBeli {item}";

            ConfigurationSection categories = y.getConfigurationSection("categories");
            if (categories != null) {
                for (String id : categories.getKeys(false)) {
                    ConfigurationSection section = categories.getConfigurationSection(id);
                    if (section == null) continue;
                    PurchaseGuiTemplate override = parsePurchaseGuiSection(section);
                    PurchaseGuiTemplate merged = new PurchaseGuiTemplate();
                    merged.title = override.title == null ? global.title : override.title;
                    merged.slots.putAll(global.slots);
                    merged.slots.putAll(override.slots);
                    purchaseGuiOverrides.put(id, merged);
                }
            }
        }
        globalPurchaseGui = global;
    }

    private PurchaseGuiTemplate parsePurchaseGuiSection(ConfigurationSection section) {
        PurchaseGuiTemplate template = new PurchaseGuiTemplate();
        if (section == null) return template;
        template.title = section.contains("title") ? section.getString("title") : null;
        ConfigurationSection slots = section.getConfigurationSection("slots");
        if (slots == null) return template;
        for (String key : slots.getKeys(false)) {
            int slot;
            try {
                slot = Integer.parseInt(key);
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Slot GUI pembelian bukan angka: " + key);
                continue;
            }
            if (slot < 0 || slot >= PURCHASE_ROWS * 9) {
                plugin.getLogger().warning("Slot GUI pembelian di luar 4 baris: " + key);
                continue;
            }
            ConfigurationSection s = slots.getConfigurationSection(key);
            if (s == null) continue;
            PurchaseGuiSlot slotDef = new PurchaseGuiSlot();
            slotDef.action = s.getString("action", "none");
            slotDef.item = s.getBoolean("item", false) || "item".equals(slotDef.action);
            if (slotDef.item) {
                slotDef.material = Material.AIR;
                slotDef.name = "&f";
                slotDef.lore = new ArrayList<>();
            } else {
                Material material = Material.matchMaterial(s.getString("material", "AIR"));
                if (material == null) {
                    plugin.getLogger().warning("Material GUI pembelian tidak valid di slot " + slot);
                    continue;
                }
                slotDef.material = material;
                slotDef.name = s.getString("name", "&f");
                slotDef.lore = parseLore(s);
            }
            template.slots.put(slot, slotDef);
        }
        return template;
    }

    private PurchaseGuiTemplate defaultPurchaseGui() {
        PurchaseGuiTemplate template = new PurchaseGuiTemplate();
        template.title = "&eBeli {item}";
        addDefaultPurchaseSlot(template, 10, "lime_stained_glass_pane", "&a+32", List.of("&7Tambah 32"), "add-32");
        addDefaultPurchaseSlot(template, 11, "lime_stained_glass_pane", "&a+16", List.of("&7Tambah 16"), "add-16");
        addDefaultPurchaseSlot(template, 12, "lime_stained_glass_pane", "&a+1", List.of("&7Tambah 1"), "add-1");
        PurchaseGuiSlot item = new PurchaseGuiSlot();
        item.item = true;
        item.action = "item";
        template.slots.put(13, item);
        addDefaultPurchaseSlot(template, 14, "red_stained_glass_pane", "&c-1", List.of("&7Kurang 1"), "remove-1");
        addDefaultPurchaseSlot(template, 15, "red_stained_glass_pane", "&c-16", List.of("&7Kurang 16"), "remove-16");
        addDefaultPurchaseSlot(template, 16, "red_stained_glass_pane", "&c-32", List.of("&7Kurang 32"), "remove-32");
        addDefaultPurchaseSlot(template, 31, "compass", "&cBack", List.of("&7Kembali ke kategori"), "back");
        addDefaultPurchaseSlot(template, 32, "chest", "&7Chest", List.of("&7Fitur segera"), "chest");
        addDefaultPurchaseSlot(template, 33, "emerald", "&aBeli", List.of(), "confirm");
        return template;
    }

    private void addDefaultPurchaseSlot(PurchaseGuiTemplate template, int slot, String material, String name, List<String> lore, String action) {
        PurchaseGuiSlot slotDef = new PurchaseGuiSlot();
        slotDef.material = Material.matchMaterial(material);
        slotDef.name = name;
        slotDef.lore = new ArrayList<>(lore);
        slotDef.action = action;
        template.slots.put(slot, slotDef);
    }

    private void refreshPurchaseGui(Player p, PurchaseSession session) {
        session.processing = true;
        try {
            Inventory inv = session.gui;
            if (inv == null) return;
            inv.clear();
            int max = maxPurchaseQuantity(session.item);
            for (Map.Entry<Integer, PurchaseGuiSlot> entry : session.template.slots.entrySet()) {
                int slot = entry.getKey();
                PurchaseGuiSlot slotDef = entry.getValue();
                if (slot < 0 || slot >= inv.getSize()) continue;
                if (slotDef.item) {
                    placePurchaseItem(inv, slot, session, max);
                } else if (slotDef.material == Material.AIR) {
                    continue;
                } else if (!isPurchaseButtonVisible(slotDef.action, max)) {
                    continue;
                } else {
                    placePurchaseButton(inv, slot, slotDef, p, session);
                }
            }
        } finally {
            session.processing = false;
        }
    }

    private void placePurchaseItem(Inventory inv, int slot, PurchaseSession session, int max) {
        ShopItem si = session.item;
        int amount = Math.max(1, Math.min(max, session.quantity));
        ItemStack it = new ItemStack(si.material, amount);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        meta.displayName(c(si.name != null && !si.name.isBlank() ? si.name : pretty(si.material)));
        List<Component> lore = new ArrayList<>();
        for (String l : si.lore) lore.add(c(l));
        if (!si.lore.isEmpty()) lore.add(c(""));
        String currencyId = effectiveCurrency(si);
        CurrencyProvider provider = providerFor(si);
        String unit = provider != null ? provider.format(currencyId, si.buy) : String.valueOf(si.buy);
        String total = provider != null
                ? provider.format(currencyId, si.buy * session.quantity)
                : String.valueOf(si.buy * session.quantity);
        lore.add(c("&7Jumlah: &f" + session.quantity));
        lore.add(c("&7Harga/unit: &f" + unit));
        lore.add(c("&7Total: &f" + total));
        meta.lore(lore);
        it.setItemMeta(meta);
        inv.setItem(slot, it);
    }

    private void placePurchaseButton(Inventory inv, int slot, PurchaseGuiSlot slotDef, Player p, PurchaseSession session) {
        ItemStack it = new ItemStack(slotDef.material);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        meta.displayName(c(slotDef.name));
        List<Component> lore = new ArrayList<>();
        for (String l : slotDef.lore) lore.add(c(l));
        if ("confirm".equals(slotDef.action)) {
            String currencyId = effectiveCurrency(session.item);
            CurrencyProvider provider = providerFor(session.item);
            double total = session.item.buy * session.quantity;
            String price = provider != null ? provider.format(currencyId, total) : String.valueOf(total);
            boolean affordable = provider != null && provider.hasBalance(p, currencyId, total);
            if (!lore.isEmpty()) lore.add(c(""));
            lore.add(c(affordable ? "&a" + price : "&c" + price));
            lore.add(c(affordable ? "&7Klik untuk membeli" : "&7Kurang uang"));
        }
        meta.lore(lore);
        it.setItemMeta(meta);
        inv.setItem(slot, it);
    }

    static boolean isPurchaseButtonVisible(String action, int max) {
        if (action == null || "none".equals(action)) return true;
        return switch (action) {
            case "add-32", "remove-32" -> max >= 32;
            case "add-16", "remove-16" -> max >= 16;
            case "add-1", "remove-1", "back", "chest", "confirm", "item" -> true;
            default -> true;
        };
    }

    static int maxPurchaseQuantity(ShopItem si) {
        return maxPurchaseQuantity(si.material.getMaxStackSize());
    }

    static int maxPurchaseQuantity(int stackSize) {
        return Math.max(1, Math.min(64, stackSize));
    }

    void handlePurchaseClick(Player p, PurchaseSession session, int slot) {
        if (session.processing) return;
        PurchaseGuiSlot slotDef = session.template.slots.get(slot);
        if (slotDef == null || slotDef.item) return;
        String action = slotDef.action;
        if (action == null || "none".equals(action)) return;
        switch (action) {
            case "add-32" -> changePurchaseQuantity(p, session, 32);
            case "add-16" -> changePurchaseQuantity(p, session, 16);
            case "add-1" -> changePurchaseQuantity(p, session, 1);
            case "remove-32" -> changePurchaseQuantity(p, session, -32);
            case "remove-16" -> changePurchaseQuantity(p, session, -16);
            case "remove-1" -> changePurchaseQuantity(p, session, -1);
            case "back" -> closeAndReturnToCategory(p, session);
            case "confirm" -> purchaseItem(p, session);
            case "chest" -> {
                // Placeholder; fitur chest akan ditambahkan nanti.
            }
            default -> {
                // Tombol dekoratif.
            }
        }
    }

    private void changePurchaseQuantity(Player p, PurchaseSession session, int delta) {
        if (session.processing) return;
        int max = maxPurchaseQuantity(session.item);
        if (delta > 0) session.quantity = Math.min(max, session.quantity + delta);
        else session.quantity = Math.max(1, session.quantity + delta);
        refreshPurchaseGui(p, session);
    }

    private void closeAndReturnToCategory(Player p, PurchaseSession session) {
        purchaseSessions.remove(p.getUniqueId());
        p.closeInventory();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) openCategory(p, session.category, session.page);
        });
    }

    private void purchaseItem(Player p, PurchaseSession session) {
        if (session.processing) return;
        session.processing = true;
        try {
            ShopItem si = session.item;
            if (!si.canBuy()) {
                p.sendMessage(c(msg("not-for-sale")));
                refreshPurchaseGui(p, session);
                return;
            }
            String currencyId = effectiveCurrency(si);
            CurrencyProvider provider = providerFor(si);
            if (provider == null) {
                p.sendMessage(c(msg("currency-unavailable", "currency", currencyId)));
                refreshPurchaseGui(p, session);
                return;
            }
            int amount = Math.max(1, Math.min(maxPurchaseQuantity(si), session.quantity));
            double total = si.buy * amount;
            if (!provider.hasBalance(p, currencyId, total)) {
                p.sendMessage(c(msg("not-enough-money", "price", provider.format(currencyId, total))));
                refreshPurchaseGui(p, session);
                return;
            }
            if (!provider.withdraw(p, currencyId, total)) {
                p.sendMessage(c(msg("transaction-failed")));
                refreshPurchaseGui(p, session);
                return;
            }
            ItemStack[] snapshot = snapshotInventory(p);
            int left = amount;
            while (left > 0) {
                int stack = Math.min(left, si.material.getMaxStackSize());
                Map<Integer, ItemStack> leftover = p.getInventory().addItem(new ItemStack(si.material, stack));
                int leftoverAmount = leftoverAmount(leftover);
                if (leftoverAmount > 0) {
                    left = leftoverAmount;
                    break;
                }
                left -= stack;
            }
            if (left > 0) {
                Item spawned = p.getWorld().dropItemNaturally(p.getLocation(), new ItemStack(si.material, left));
                if (spawned == null) {
                    restoreInventory(p, snapshot);
                    if (!provider.deposit(p, currencyId, total)) {
                        plugin.getLogger().severe("Gagal refund " + total + " " + currencyId + " untuk " + p.getName());
                    }
                    p.sendMessage(c(msg("transaction-failed")));
                    refreshPurchaseGui(p, session);
                    return;
                }
            }
            if (left > 0) {
                p.sendMessage(c(msg("bought-dropped",
                        "amount", String.valueOf(amount),
                        "item", pretty(si.material),
                        "price", provider.format(currencyId, total),
                        "dropped", String.valueOf(left))));
            } else {
                p.sendMessage(c(msg("bought",
                        "amount", String.valueOf(amount),
                        "item", pretty(si.material),
                        "price", provider.format(currencyId, total))));
            }
            refreshPurchaseGui(p, session);
        } finally {
            session.processing = false;
        }
    }

    private String pageTitle(Category cat, Category.Page page, int index) {
        if (page.title != null && !page.title.isBlank()) return page.title;
        if (cat.pages.size() > 1) return cat.title + " &7| &fPage &e" + (index + 1) + "/" + cat.pages.size();
        return cat.title;
    }

    private void placeButton(Inventory inv, Category.ButtonSpec button) {
        if (button == null || button.item == null || button.slot < 0 || button.slot >= inv.getSize()) return;
        ItemStack it = new ItemStack(button.item);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.displayName(c(button.displayName));
            List<Component> lore = new ArrayList<>();
            for (String l : button.lore) lore.add(c(l));
            meta.lore(lore);
            it.setItemMeta(meta);
        }
        inv.setItem(button.slot, it);
    }

    private ItemStack defaultBackButton(Category cat) {
        Material bm = Material.matchMaterial(plugin.getConfig().getString("back-button.material", "ARROW"));
        ItemStack back = new ItemStack(bm == null ? Material.ARROW : bm);
        ItemMeta bmeta = back.getItemMeta();
        bmeta.displayName(c(plugin.getConfig().getString("back-button.name", "&cKembali")));
        back.setItemMeta(bmeta);
        return back;
    }

    public int backSlot(Category cat, int page) {
        if (cat.backButton != null) return cat.backButton.slot;
        int off = Math.max(0, Math.min(8, plugin.getConfig().getInt("back-button.slot-in-last-row", 4)));
        return (pageRows(cat, page) - 1) * 9 + off;
    }

    public int pageRows(Category cat, int page) {
        if (cat.pages.isEmpty()) return cat.rows;
        int index = Math.max(0, Math.min(cat.pages.size() - 1, page));
        return Math.max(1, Math.min(6, cat.pages.get(index).rows));
    }

    public String categoryButtonAction(Category cat, int page, int slot) {
        if (page == 0 && cat.backButton != null && cat.backButton.slot == slot) return "back";
        if (page > 0 && cat.previousButton != null && cat.previousButton.slot == slot) return "previous";
        if (page < cat.pages.size() - 1 && cat.nextButton != null && cat.nextButton.slot == slot) return "next";
        if (page == 0 && slot == backSlot(cat, page)) return "back";
        return null;
    }

    public Category categoryAtMainSlot(int slot) {
        for (Category c : categories.values()) if (c.guiSlot == slot) return c;
        return null;
    }

    /* ---------------- transaksi ---------------- */

    private int freeSpace(Player p, Material m) {
        int free = 0;
        ItemStack[] contents = p.getInventory().getStorageContents();
        for (ItemStack s : contents) {
            if (s == null || s.getType() == Material.AIR) free += m.getMaxStackSize();
            else if (s.getType() == m && s.isSimilar(new ItemStack(m))) free += Math.max(0, s.getMaxStackSize() - s.getAmount());
        }
        return free;
    }

    private String effectiveCurrency(ShopItem si) {
        return si.currency == null || si.currency.isBlank() ? currencyService.getDefaultId() : si.currency;
    }

    private CurrencyProvider providerFor(ShopItem si) {
        return currencyService.resolve(effectiveCurrency(si));
    }

    private String priceFor(ShopItem si, double amount) {
        CurrencyProvider provider = providerFor(si);
        if (provider == null) return String.valueOf(amount);
        return provider.format(effectiveCurrency(si), amount);
    }

    private int countItems(Player p, Material material) {
        int total = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (s != null && s.getType() == material && s.isSimilar(new ItemStack(material))) {
                total += s.getAmount();
            }
        }
        return total;
    }

    private ItemStack[] snapshotInventory(Player p) {
        ItemStack[] contents = p.getInventory().getStorageContents();
        ItemStack[] copy = new ItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            copy[i] = contents[i] == null ? null : contents[i].clone();
        }
        return copy;
    }

    private void restoreInventory(Player p, ItemStack[] snapshot) {
        ItemStack[] copy = new ItemStack[snapshot.length];
        for (int i = 0; i < snapshot.length; i++) {
            copy[i] = snapshot[i] == null ? null : snapshot[i].clone();
        }
        p.getInventory().setStorageContents(copy);
    }

    private void removeItems(Player p, Material material, int amount) {
        if (amount <= 0) return;
        ItemStack[] contents = p.getInventory().getStorageContents();
        int left = amount;
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack s = contents[i];
            if (s == null || s.getType() != material || !s.isSimilar(new ItemStack(material))) continue;
            int take = Math.min(left, s.getAmount());
            if (s.getAmount() == take) {
                contents[i] = null;
            } else {
                s.setAmount(s.getAmount() - take);
            }
            left -= take;
        }
        p.getInventory().setStorageContents(contents);
    }

    private int leftoverAmount(Map<Integer, ItemStack> items) {
        int total = 0;
        if (items == null) return 0;
        for (ItemStack s : items.values()) {
            if (s != null) total += s.getAmount();
        }
        return total;
    }

    public void buy(Player p, ShopItem si, int amount) {
        if (!si.canBuy()) {
            p.sendMessage(c(msg("not-for-sale")));
            return;
        }
        if (amount <= 0) return;
        String currencyId = effectiveCurrency(si);
        CurrencyProvider provider = providerFor(si);
        if (provider == null) {
            p.sendMessage(c(msg("currency-unavailable", "currency", currencyId)));
            return;
        }
        double total = si.buy * amount;
        if (!provider.hasBalance(p, currencyId, total)) {
            p.sendMessage(c(msg("not-enough-money", "price", provider.format(currencyId, total))));
            return;
        }
        if (freeSpace(p, si.material) < amount) {
            p.sendMessage(c(msg("inventory-full")));
            return;
        }
        ItemStack[] snapshot = snapshotInventory(p);
        if (!provider.withdraw(p, currencyId, total)) {
            p.sendMessage(c(msg("transaction-failed")));
            return;
        }
        int left = amount;
        boolean success = true;
        while (left > 0) {
            int stack = Math.min(left, si.material.getMaxStackSize());
            Map<Integer, ItemStack> leftover = p.getInventory().addItem(new ItemStack(si.material, stack));
            if (leftoverAmount(leftover) > 0) {
                success = false;
                break;
            }
            left -= stack;
        }
        if (!success) {
            restoreInventory(p, snapshot);
            if (!provider.deposit(p, currencyId, total)) {
                plugin.getLogger().severe("Gagal mengembalikan saldo setelah gagal memberi item: " + total);
            }
            p.sendMessage(c(msg("inventory-full")));
            return;
        }
        p.sendMessage(c(msg("bought", "amount", String.valueOf(amount),
                "item", pretty(si.material), "price", provider.format(currencyId, total))));
    }

    public void sell(Player p, ShopItem si, int amount) {
        if (!si.canSell()) {
            p.sendMessage(c(msg("not-for-sell")));
            return;
        }
        if (amount <= 0) return;
        String currencyId = effectiveCurrency(si);
        CurrencyProvider provider = providerFor(si);
        if (provider == null) {
            p.sendMessage(c(msg("currency-unavailable", "currency", currencyId)));
            return;
        }
        int have = countItems(p, si.material);
        if (have < amount) {
            p.sendMessage(c(msg("not-enough-items", "item", pretty(si.material))));
            return;
        }
        double total = si.sell * amount;
        ItemStack[] snapshot = snapshotInventory(p);
        removeItems(p, si.material, amount);
        if (!provider.deposit(p, currencyId, total)) {
            restoreInventory(p, snapshot);
            p.sendMessage(c(msg("transaction-failed")));
            return;
        }
        p.sendActionBar(c("+" + provider.format(currencyId, total)));
    }

    /* ---------------- penjualan / GUI jual ---------------- */

    public ShopItem findSellableItem(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) return null;
        if (!stack.isSimilar(new ItemStack(stack.getType()))) return null;
        for (Category cat : categories.values()) {
            for (Category.Page page : cat.pages) {
                for (ShopItem si : page.items.values()) {
                    if (si.canSell() && si.material == stack.getType()) return si;
                }
            }
        }
        return null;
    }

    private boolean matchesSellable(ItemStack stack, ShopItem si) {
        if (stack == null || stack.getType() == Material.AIR) return false;
        if (stack.getType() != si.material) return false;
        return stack.isSimilar(new ItemStack(si.material));
    }

    public ShopItem findSellByName(String input) {
        if (input == null) return null;
        String n = input.trim();
        if (n.isEmpty()) return null;
        Material m = Material.matchMaterial(n);
        if (m == null && n.startsWith("minecraft:")) m = Material.matchMaterial(n.substring("minecraft:".length()));
        if (m != null) return firstSellable(m);
        for (Category cat : categories.values()) {
            for (Category.Page page : cat.pages) {
                for (ShopItem si : page.items.values()) {
                    if (si.name != null && si.name.equalsIgnoreCase(n)) return si;
                }
            }
        }
        return null;
    }

    public List<String> sellableSuggestions() {
        Set<String> values = new LinkedHashSet<>();
        for (Category cat : categories.values()) {
            for (Category.Page page : cat.pages) {
                for (ShopItem si : page.items.values()) {
                    if (si.canSell()) {
                        values.add(si.material.name());
                    }
                }
            }
        }
        return new ArrayList<>(values);
    }

    private ShopItem firstSellable(Material material) {
        for (Category cat : categories.values()) {
            for (Category.Page page : cat.pages) {
                for (ShopItem si : page.items.values()) {
                    if (si.canSell() && si.material == material) return si;
                }
            }
        }
        return null;
    }

    public boolean sellHand(Player p) {
        if (sellSessions.containsKey(p.getUniqueId())) {
            p.sendMessage(c(msg("sell-gui-open")));
            return false;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand == null || hand.getType() == Material.AIR || hand.getAmount() == 0) {
            p.sendMessage(c(msg("sell-hand-empty")));
            return false;
        }
        ShopItem si = findSellableItem(hand);
        if (si == null) {
            p.sendMessage(c(msg("not-for-sell")));
            return false;
        }
        String currencyId = effectiveCurrency(si);
        CurrencyProvider provider = providerFor(si);
        if (provider == null) {
            p.sendMessage(c(msg("currency-unavailable", "currency", currencyId)));
            return false;
        }
        int amount = hand.getAmount();
        double total = si.sell * amount;
        ItemStack snapshot = hand.clone();
        p.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        if (!provider.deposit(p, currencyId, total)) {
            p.getInventory().setItemInMainHand(snapshot);
            p.sendMessage(c(msg("transaction-failed")));
            return false;
        }
        p.sendActionBar(c("+" + provider.format(currencyId, total)));
        return true;
    }

    public boolean sellNamed(Player p, String input, int amount) {
        if (amount <= 0) {
            p.sendMessage(c(msg("sell-amount-invalid")));
            return false;
        }
        if (sellSessions.containsKey(p.getUniqueId())) {
            p.sendMessage(c(msg("sell-gui-open")));
            return false;
        }
        ShopItem si = findSellByName(input);
        if (si == null) {
            p.sendMessage(c(msg("sell-item-not-found")));
            return false;
        }
        if (!si.canSell()) {
            p.sendMessage(c(msg("not-for-sell")));
            return false;
        }
        return sellSelected(p, si, amount);
    }

    public boolean sellSelected(Player p, ShopItem si, int amount) {
        if (amount <= 0) return false;
        if (!si.canSell()) {
            p.sendMessage(c(msg("not-for-sell")));
            return false;
        }
        String currencyId = effectiveCurrency(si);
        CurrencyProvider provider = providerFor(si);
        if (provider == null) {
            p.sendMessage(c(msg("currency-unavailable", "currency", currencyId)));
            return false;
        }
        int have = countSellableFull(p, si);
        if (have < amount) {
            p.sendMessage(c(msg("sell-insufficient", "amount", String.valueOf(amount),
                    "available", String.valueOf(have), "item", pretty(si.material))));
            return false;
        }
        double total = si.sell * amount;
        ItemStack[] snapshot = snapshotFullInventory(p);
        int removed = removeSellableFull(p, si, amount);
        if (removed < amount) {
            restoreFullInventory(p, snapshot);
            p.sendMessage(c(msg("inventory-full")));
            return false;
        }
        if (!provider.deposit(p, currencyId, total)) {
            restoreFullInventory(p, snapshot);
            p.sendMessage(c(msg("transaction-failed")));
            return false;
        }
        p.sendActionBar(c("+" + provider.format(currencyId, total)));
        return true;
    }

    public boolean sellHands(Player p) {
        if (sellSessions.containsKey(p.getUniqueId())) {
            p.sendMessage(c(msg("sell-gui-open")));
            return false;
        }
        Map<ShopItem, Integer> lots = new LinkedHashMap<>();
        addSellLot(p.getInventory().getItemInMainHand(), lots);
        addSellLot(p.getInventory().getItemInOffHand(), lots);
        if (lots.isEmpty()) {
            p.sendMessage(c(msg("sell-nothing")));
            return false;
        }
        return sellLots(p, lots);
    }

    public boolean sellAll(Player p) {
        if (sellSessions.containsKey(p.getUniqueId())) {
            p.sendMessage(c(msg("sell-gui-open")));
            return false;
        }
        Map<ShopItem, Integer> lots = new LinkedHashMap<>();
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isArmorSlot(i)) continue;
            addSellLot(contents[i], lots);
        }
        if (lots.isEmpty()) {
            p.sendMessage(c(msg("sell-nothing")));
            return false;
        }
        return sellLots(p, lots);
    }

    private void addSellLot(ItemStack stack, Map<ShopItem, Integer> lots) {
        if (stack == null || stack.getType() == Material.AIR) return;
        ShopItem si = findSellableItem(stack);
        if (si != null) lots.merge(si, stack.getAmount(), Integer::sum);
    }

    private static boolean isArmorSlot(int index) {
        return index >= 36 && index <= 39;
    }

    private boolean sellLots(Player p, Map<ShopItem, Integer> lots) {
        if (lots.isEmpty()) return false;

        for (Map.Entry<ShopItem, Integer> entry : lots.entrySet()) {
            if (entry.getValue() <= 0) return false;
            if (!entry.getKey().canSell()) {
                p.sendMessage(c(msg("not-for-sell")));
                return false;
            }
            if (providerFor(entry.getKey()) == null) {
                p.sendMessage(c(msg("currency-unavailable", "currency", effectiveCurrency(entry.getKey()))));
                return false;
            }
            int available = countSellableFull(p, entry.getKey());
            if (available < entry.getValue()) {
                p.sendMessage(c(msg("sell-insufficient", "amount", String.valueOf(entry.getValue()),
                        "available", String.valueOf(available), "item", pretty(entry.getKey().material))));
                return false;
            }
        }

        ItemStack[] snapshot = snapshotFullInventory(p);
        List<String> currencies = new ArrayList<>();
        List<Double> amounts = new ArrayList<>();
        List<CurrencyProvider> providers = new ArrayList<>();

        try {
            for (Map.Entry<ShopItem, Integer> entry : lots.entrySet()) {
                int removed = removeSellableFull(p, entry.getKey(), entry.getValue());
                if (removed != entry.getValue()) {
                    restoreFullInventory(p, snapshot);
                    p.sendMessage(c(msg("inventory-full")));
                    return false;
                }
            }

            for (Map.Entry<ShopItem, Integer> entry : lots.entrySet()) {
                String currencyId = effectiveCurrency(entry.getKey());
                CurrencyProvider provider = providerFor(entry.getKey());
                double total = entry.getKey().sell * entry.getValue();
                if (!provider.deposit(p, currencyId, total)) {
                    boolean refunded = refundDeposits(p, currencies, amounts, providers);
                    restoreFullInventory(p, snapshot);
                    p.sendMessage(c(msg(refunded ? "transaction-failed" : "sell-refund-failed")));
                    return false;
                }
                currencies.add(currencyId);
                amounts.add(total);
                providers.add(provider);
            }
        } catch (RuntimeException e) {
            plugin.getLogger().severe("Gagal proses sell batch: " + e.getMessage());
            refundDeposits(p, currencies, amounts, providers);
            restoreFullInventory(p, snapshot);
            p.sendMessage(c(msg("transaction-failed")));
            return false;
        }

        Map<String, Double> totals = new LinkedHashMap<>();
        for (int i = 0; i < currencies.size(); i++) {
            totals.merge(currencies.get(i), amounts.get(i), Double::sum);
        }
        sendSellActionBar(p, totals);
        return true;
    }

    private boolean refundDeposits(Player p, List<String> currencies, List<Double> amounts, List<CurrencyProvider> providers) {
        boolean allRefunded = true;
        for (int i = providers.size() - 1; i >= 0; i--) {
            if (!providers.get(i).withdraw(p, currencies.get(i), amounts.get(i))) {
                allRefunded = false;
                plugin.getLogger().severe("Gagal refund " + amounts.get(i) + " " + currencies.get(i)
                        + " untuk " + p.getName());
            }
        }
        return allRefunded;
    }

    private int countSellableFull(Player p, ShopItem si) {
        int total = 0;
        for (ItemStack s : p.getInventory().getContents()) {
            if (matchesSellable(s, si)) total += s.getAmount();
        }
        return total;
    }

    private int removeSellableFull(Player p, ShopItem si, int amount) {
        ItemStack[] contents = p.getInventory().getContents();
        int left = amount;
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack s = contents[i];
            if (matchesSellable(s, si)) {
                int take = Math.min(left, s.getAmount());
                if (s.getAmount() == take) contents[i] = null;
                else s.setAmount(s.getAmount() - take);
                left -= take;
            }
        }
        p.getInventory().setContents(contents);
        return amount - left;
    }

    private ItemStack[] snapshotFullInventory(Player p) {
        ItemStack[] contents = p.getInventory().getContents();
        ItemStack[] copy = new ItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            copy[i] = contents[i] == null ? null : contents[i].clone();
        }
        return copy;
    }

    private void restoreFullInventory(Player p, ItemStack[] snapshot) {
        ItemStack[] copy = new ItemStack[snapshot.length];
        for (int i = 0; i < snapshot.length; i++) {
            copy[i] = snapshot[i] == null ? null : snapshot[i].clone();
        }
        p.getInventory().setContents(copy);
    }

    public void openSellGui(Player p) {
        if (sellSessions.containsKey(p.getUniqueId())) {
            p.sendMessage(c(msg("sell-gui-open")));
            return;
        }
        SellHolder holder = new SellHolder();
        Inventory gui = holder.create(SELL_ROWS, c("&8Sell"));
        sellSessions.put(p.getUniqueId(), new SellSession(gui));
        p.openInventory(gui);
    }

    public boolean processSellGui(Player p, SellSession s) {
        if (s.processing) return false;
        s.processing = true;

        boolean all = true;
        Map<String, Double> totals = new LinkedHashMap<>();
        for (int i = 0; i < s.gui.getSize(); i++) {
            ItemStack stack = s.gui.getItem(i);
            if (stack == null || stack.getType() == Material.AIR) continue;
            ShopItem si = findSellableItem(stack);
            if (si != null) {
                s.gui.setItem(i, null);
                if (!sellStack(p, si, stack)) {
                    s.gui.setItem(i, stack);
                    all = false;
                } else {
                    totals.merge(effectiveCurrency(si), si.sell * stack.getAmount(), Double::sum);
                }
            } else {
                int dest = firstEmptyInventory(p);
                if (dest >= 0) {
                    ItemStack[] contents = p.getInventory().getContents();
                    contents[dest] = stack.clone();
                    p.getInventory().setContents(contents);
                    s.gui.setItem(i, null);
                } else {
                    Item spawned = p.getWorld().dropItemNaturally(p.getLocation(), stack.clone());
                    if (spawned == null) all = false;
                    else s.gui.setItem(i, null);
                }
            }
        }

        s.processing = false;
        if (!totals.isEmpty()) sendSellActionBar(p, totals);
        return all;
    }

    private boolean sellStack(Player p, ShopItem si, ItemStack stack) {
        String currencyId = effectiveCurrency(si);
        CurrencyProvider provider = providerFor(si);
        if (provider == null) {
            p.sendMessage(c(msg("currency-unavailable", "currency", currencyId)));
            return false;
        }
        double total = si.sell * stack.getAmount();
        if (!provider.deposit(p, currencyId, total)) {
            p.sendMessage(c(msg("transaction-failed")));
            return false;
        }
        return true;
    }

    private void sendSellActionBar(Player p, Map<String, Double> totals) {
        if (totals.isEmpty()) return;
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Double> entry : totals.entrySet()) {
            CurrencyProvider provider = currencyService.resolve(entry.getKey());
            String amount = provider != null ? provider.format(entry.getKey(), entry.getValue()) : String.valueOf(entry.getValue());
            parts.add("+" + amount);
        }
        p.sendActionBar(c(String.join(" | ", parts)));
    }

    private int countEmptyInventory(Player p) {
        ItemStack[] contents = p.getInventory().getContents();
        int empty = 0;
        int limit = Math.min(36, contents.length);
        for (int i = 0; i < limit; i++) {
            if (contents[i] == null || contents[i].getType() == Material.AIR) empty++;
        }
        return empty;
    }

    public boolean returnAllGuiItems(Player p, SellSession s) {
        int needed = 0;
        for (int i = 0; i < s.gui.getSize(); i++) {
            ItemStack stack = s.gui.getItem(i);
            if (stack != null && stack.getType() != Material.AIR) needed++;
        }
        if (needed > countEmptyInventory(p)) return false;
        for (int i = 0; i < s.gui.getSize(); i++) {
            ItemStack stack = s.gui.getItem(i);
            if (stack == null || stack.getType() == Material.AIR) continue;
            int dest = firstEmptyInventory(p);
            if (dest < 0) return false;
            ItemStack[] contents = p.getInventory().getContents();
            contents[dest] = stack.clone();
            p.getInventory().setContents(contents);
            s.gui.setItem(i, null);
        }
        return true;
    }

    private int firstEmptyInventory(Player p) {
        ItemStack[] contents = p.getInventory().getContents();
        int limit = Math.min(36, contents.length);
        for (int i = 0; i < limit; i++) {
            if (contents[i] == null || contents[i].getType() == Material.AIR) return i;
        }
        return -1;
    }

    public SellSession getSession(Player p) {
        return sellSessions.get(p.getUniqueId());
    }

    public void removeSession(Player p) {
        sellSessions.remove(p.getUniqueId());
    }

    public PurchaseSession getPurchaseSession(Player p) {
        return purchaseSessions.get(p.getUniqueId());
    }

    public void removePurchaseSession(Player p) {
        purchaseSessions.remove(p.getUniqueId());
    }

    public static class PurchaseSession {
        public final Category category;
        public final int page;
        public final ShopItem item;
        public final PurchaseGuiTemplate template;
        public int quantity;
        public Inventory gui;
        public boolean processing;

        public PurchaseSession(Category category, int page, ShopItem item, PurchaseGuiTemplate template, int quantity) {
            this.category = category;
            this.page = page;
            this.item = item;
            this.template = template;
            this.quantity = quantity;
        }
    }

    public static class SellSession {
        public final Inventory gui;
        public boolean processing;

        public SellSession(Inventory gui) {
            this.gui = gui;
        }
    }
}
