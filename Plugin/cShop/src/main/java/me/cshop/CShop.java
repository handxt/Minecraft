package me.cshop;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.Plugin;
import su.nightexpress.excellenteconomy.api.ExcellentEconomyAPI;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class CShop extends JavaPlugin {

    private ShopManager manager;
    private Economy economy;
    private CurrencyService currencyService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveIfMissing("Shops/config.yml");
        saveIfMissing("Shops/category/Example_block.yml");
        saveIfMissing("Shops/category/food.yml");

        if (!setupEconomy()) {
            getLogger().severe("Vault / plugin economy tidak ditemukan! cShop dimatikan.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        currencyService = new CurrencyService();
        currencyService.register(new VaultCurrencyProvider(economy, getConfig().getString("vault-currency-id", "money")));

        Plugin excellent = getServer().getPluginManager().getPlugin("ExcellentEconomy");
        if (excellent != null) {
            RegisteredServiceProvider<ExcellentEconomyAPI> rsp =
                    getServer().getServicesManager().getRegistration(ExcellentEconomyAPI.class);
            if (rsp != null) {
                currencyService.register(new ExcellentEconomyCurrencyProvider(rsp.getProvider()));
            } else {
                getLogger().warning("ExcellentEconomy terpasang, tetapi API-nya tidak ditemukan. cShop memakai Vault.");
            }
        } else {
            getLogger().info("ExcellentEconomy tidak ditemukan; cShop memakai Vault saja.");
        }

        currencyService.setDefault(getConfig().getString("default-currency", "money"));
        manager = new ShopManager(this, currencyService);
        manager.load();
        getServer().getPluginManager().registerEvents(new ShopListener(this, manager), this);
        getLogger().info("cShop aktif. Kategori dimuat: " + manager.categoryCount());
    }

    private boolean setupEconomy() {
        RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return true;
    }

    private void saveIfMissing(String path) {
        if (!new File(getDataFolder(), path).exists()) saveResource(path, false);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String command = cmd.getName().toLowerCase();
        if (args.length > 0 && args[0].equalsIgnoreCase("reload") && command.equals("shop")) {
            if (!sender.hasPermission("cshop.admin")) {
                sender.sendMessage(ShopManager.c(manager.msg("no-permission")));
                return true;
            }
            reloadConfig();
            manager.load();
            sender.sendMessage(ShopManager.c(manager.msg("reloaded", "count", String.valueOf(manager.categoryCount()))));
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage(ShopManager.c(manager.msg("only-player")));
            return true;
        }
        if (!p.hasPermission("cshop.use")) {
            p.sendMessage(ShopManager.c(manager.msg("no-permission")));
            return true;
        }
        if (command.equals("sellhand")) {
            if (args.length != 0) {
                p.sendMessage(ShopManager.c(manager.msg("sell-usage")));
                return true;
            }
            manager.sellHand(p);
            return true;
        }
        if (command.equals("sell")) {
            if (args.length == 0) {
                manager.openSellGui(p);
                return true;
            }
            String first = args[0].toLowerCase();
            if (args.length == 1) {
                switch (first) {
                    case "hand" -> {
                        manager.sellHand(p);
                        return true;
                    }
                    case "handall" -> {
                        manager.sellHands(p);
                        return true;
                    }
                    case "all" -> {
                        manager.sellAll(p);
                        return true;
                    }
                    default -> manager.sellNamed(p, args[0], 1);
                }
                return true;
            }
            if (args.length == 2) {
                if (first.equals("hand") || first.equals("handall") || first.equals("all")) {
                    p.sendMessage(ShopManager.c(manager.msg("sell-usage")));
                    return true;
                }
                int amount;
                try {
                    amount = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    p.sendMessage(ShopManager.c(manager.msg("sell-amount-invalid")));
                    return true;
                }
                manager.sellNamed(p, args[0], amount);
                return true;
            }
            p.sendMessage(ShopManager.c(manager.msg("sell-usage")));
            return true;
        }
        manager.openMain(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        String command = cmd.getName().toLowerCase();
        if (args.length == 1 && sender.hasPermission("cshop.admin")
                && (command.equals("shop") || command.equals("cshop")
                    || (alias != null && (alias.equals("shop") || alias.equals("cshop"))))) {
            return List.of("reload");
        }
        if (!(sender instanceof Player p) || !p.hasPermission("cshop.use")) return List.of();
        if (command.equals("sellhand")) return List.of();
        if (command.equals("sell")) {
            if (args.length == 1) {
                String prefix = args[0].toLowerCase();
                List<String> options = new ArrayList<>();
                for (String sub : List.of("hand", "handall", "all")) {
                    if (sub.startsWith(prefix)) options.add(sub);
                }
                manager.sellableSuggestions().stream()
                        .filter(s -> s.toLowerCase().startsWith(prefix))
                        .forEach(options::add);
                return options.stream().distinct().limit(50).toList();
            }
            if (args.length == 2) {
                String first = args[0].toLowerCase();
                if (first.equals("hand") || first.equals("handall") || first.equals("all")) return List.of();
                return List.of("1", "16", "64");
            }
        }
        return List.of();
    }
}
