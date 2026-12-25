package me.cshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ShopManager {

    private final CShop plugin;
    private Economy economy;
    private String mainTitle = "&8Shop";
    private int mainRows = 6;
    private final Map<String, Category> categories = new LinkedHashMap<>();

    public ShopManager(CShop plugin) {
        this.plugin = plugin;
    }

    /* ---------------- util ---------------- */

    public static Component c(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s)
                .decoration(TextDecoration.ITALIC, false);
    }

    public String money(double v) {
        String sym = plugin.getConfig().getString("currency-symbol", "$");
        if (v == Math.floor(v)) return sym + (long) v;
        return sym + String.format(Locale.US, "%.2f", v);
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

    public boolean setupEconomy() {
        RegisteredServiceProvider<Economy> rsp =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return true;
    }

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

            ConfigurationSection items = y.getConfigurationSection("items");
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    ConfigurationSection is = items.getConfigurationSection(key);
                    if (is == null) continue;
                    Material mat = Material.matchMaterial(is.getString("material", ""));
                    if (mat == null || !mat.isItem()) {
                        plugin.getLogger().warning("Material tidak valid di " + f.getName() + " > " + key);
                        continue;
                    }
                    int slot = is.getInt("slot", -1);
                    if (slot < 0 || slot >= cat.rows * 9) {
                        plugin.getLogger().warning("Slot tidak valid di " + f.getName() + " > " + key);
                        continue;
                    }
                    cat.items.put(slot, new ShopItem(mat, is.getString("name"),
                            is.getDouble("buy", -1), is.getDouble("sell", -1)));
                }
            }
            categories.put(id, cat);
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
        ShopHolder holder = new ShopHolder(cat);
        Inventory inv = holder.create(cat.rows, c(cat.title));

        for (Map.Entry<Integer, ShopItem> e : cat.items.entrySet()) {
            ShopItem si = e.getValue();
            ItemStack it = new ItemStack(si.material);
            ItemMeta meta = it.getItemMeta();
            meta.displayName(c(si.name != null ? si.name : "&f" + pretty(si.material)));
            List<Component> lore = new ArrayList<>();
            lore.add(c(""));
            lore.add(c(si.canBuy()
                    ? plugin.getConfig().getString("lore.buy", "").replace("{price}", money(si.buy))
                    : plugin.getConfig().getString("lore.cannot-buy", "")));
            lore.add(c(si.canSell()
                    ? plugin.getConfig().getString("lore.sell", "").replace("{price}", money(si.sell))
                    : plugin.getConfig().getString("lore.cannot-sell", "")));
            lore.add(c(""));
            if (si.canBuy()) lore.add(c(plugin.getConfig().getString("lore.hint-buy", "")));
            if (si.canSell()) lore.add(c(plugin.getConfig().getString("lore.hint-sell", "")));
            meta.lore(lore);
            it.setItemMeta(meta);
            inv.setItem(e.getKey(), it);
        }

        // tombol kembali
        Material bm = Material.matchMaterial(plugin.getConfig().getString("back-button.material", "ARROW"));
        ItemStack back = new ItemStack(bm == null ? Material.ARROW : bm);
        ItemMeta bmeta = back.getItemMeta();
        bmeta.displayName(c(plugin.getConfig().getString("back-button.name", "&cKembali")));
        back.setItemMeta(bmeta);
        inv.setItem(backSlot(cat), back);

        p.openInventory(inv);
    }

    public int backSlot(Category cat) {
        int off = Math.max(0, Math.min(8, plugin.getConfig().getInt("back-button.slot-in-last-row", 4)));
        return (cat.rows - 1) * 9 + off;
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

    public void buy(Player p, ShopItem si, int amount) {
        if (!si.canBuy()) {
            p.sendMessage(c(msg("not-for-sale")));
            return;
        }
        double total = si.buy * amount;
        if (economy.getBalance(p) < total) {
            p.sendMessage(c(msg("not-enough-money", "price", money(total))));
            return;
        }
        if (freeSpace(p, si.material) < amount) {
            p.sendMessage(c(msg("inventory-full")));
            return;
        }
        economy.withdrawPlayer(p, total);
        int left = amount;
        while (left > 0) {
            int n = Math.min(left, si.material.getMaxStackSize());
            p.getInventory().addItem(new ItemStack(si.material, n));
            left -= n;
        }
        p.sendMessage(c(msg("bought", "amount", String.valueOf(amount),
                "item", pretty(si.material), "price", money(total))));
    }

    public void sell(Player p, ShopItem si, int amount) {
        if (!si.canSell()) {
            p.sendMessage(c(msg("not-for-sell")));
            return;
        }
        int have = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (s != null && s.getType() == si.material && s.isSimilar(new ItemStack(si.material))) have += s.getAmount();
        }
        if (have <= 0) {
            p.sendMessage(c(msg("not-enough-items", "item", pretty(si.material))));
            return;
        }
        int sellAmount = Math.min(have, amount);
        int toRemove = sellAmount;
        ItemStack[] contents = p.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && toRemove > 0; i++) {
            ItemStack s = contents[i];
            if (s == null || s.getType() != si.material || !s.isSimilar(new ItemStack(si.material))) continue;
            if (s.getAmount() <= toRemove) {
                toRemove -= s.getAmount();
                contents[i] = null;
            } else {
                s.setAmount(s.getAmount() - toRemove);
                toRemove = 0;
            }
        }
        p.getInventory().setStorageContents(contents);
        double total = si.sell * sellAmount;
        economy.depositPlayer(p, total);
        p.sendMessage(c(msg("sold", "amount", String.valueOf(sellAmount),
                "item", pretty(si.material), "price", money(total))));
    }
}
