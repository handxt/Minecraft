package me.cshop;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;

public class CShop extends JavaPlugin {

    private ShopManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveIfMissing("Shops/config.yml");
        saveIfMissing("Shops/category/Example_block.yml");

        manager = new ShopManager(this);
        if (!manager.setupEconomy()) {
            getLogger().severe("Vault / plugin economy tidak ditemukan! cShop dimatikan.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        manager.load();
        getServer().getPluginManager().registerEvents(new ShopListener(manager), this);
        getLogger().info("cShop aktif. Kategori dimuat: " + manager.categoryCount());
    }

    private void saveIfMissing(String path) {
        if (!new File(getDataFolder(), path).exists()) saveResource(path, false);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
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
        manager.openMain(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("cshop.admin")) return List.of("reload");
        return List.of();
    }
}
