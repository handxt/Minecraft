package com.handxt.hxblockercmd;

import com.handxt.hxblockercmd.command.HxBlockerCommand;
import com.handxt.hxblockercmd.listener.CommandListener;
import net.luckperms.api.LuckPerms;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Set;
import java.util.UUID;

public final class HxBlockerCMD extends JavaPlugin {

    private static HxBlockerCMD instance;

    private LuckPerms luckPerms;
    private CommandListener commandListener;

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();
        reloadConfig();

        if (!getConfig().getBoolean("enable")) {
            getLogger().info("ʜxʙʟᴏᴄᴋᴇʀᴄᴍᴅ ɪѕ ᴅɪѕᴀʙʟᴇᴅ.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        setupLuckPerms();

        commandListener = new CommandListener(this);

        Bukkit.getPluginManager().registerEvents(commandListener, this);

        if (getCommand("hxblockercmd") != null) {
            getCommand("hxblockercmd").setExecutor(new HxBlockerCommand(this));
        }

        getLogger().info("ʜxʙʟᴏᴄᴋᴇʀᴄᴍᴅ ᴇɴᴀʙʟᴇᴅ.");
    }

    @Override
    public void onDisable() {
        getLogger().info("ʜxʙʟᴏᴄᴋᴇʀᴄᴍᴅ ᴅɪѕᴀʙʟᴇᴅ.");
    }

    public void reload() {
        reloadConfig();

        if (commandListener != null) {
            commandListener.reload();
        }
    }

    private void setupLuckPerms() {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) {
            getLogger().warning("ʟᴜᴄᴋᴘᴇʀᴍѕ ɴᴏᴛ ꜰᴏᴜɴᴅ.");
            return;
        }

        RegisteredServiceProvider<LuckPerms> provider =
                Bukkit.getServicesManager().getRegistration(LuckPerms.class);

        if (provider != null) {
            luckPerms = provider.getProvider();
            getLogger().info("ʟᴜᴄᴋᴘᴇʀᴍѕ ʜᴏᴏᴋᴇᴅ.");
        }
    }

    /**
     * Check if player has a bypass group via LuckPerms.
     * Uses reflection so CommandListener does not need to import LuckPerms classes.
     */
    public boolean hasGroupBypass(Player player, Set<String> bypassGroups) {
        if (luckPerms == null || bypassGroups.isEmpty()) {
            return false;
        }

        try {
            // luckPerms.getUserManager().getUser(player.getUniqueId())
            Object userManager = luckPerms.getClass()
                    .getMethod("getUserManager")
                    .invoke(luckPerms);

            Object user = userManager.getClass()
                    .getMethod("getUser", UUID.class)
                    .invoke(userManager, player.getUniqueId());

            if (user == null) {
                return false;
            }

            // Check primary group
            String primaryGroup = (String) user.getClass()
                    .getMethod("getPrimaryGroup")
                    .invoke(user);

            if (bypassGroups.contains(primaryGroup.toLowerCase())) {
                return true;
            }

            // Check inherited groups: user.getInheritedGroups(user.getQueryOptions())
            Object queryOptions = user.getClass()
                    .getMethod("getQueryOptions")
                    .invoke(user);

            Object inheritedGroups = user.getClass()
                    .getMethod("getInheritedGroups", queryOptions.getClass())
                    .invoke(user, queryOptions);

            // Iterate Collection<Group> and getName()
            for (Object group : (Iterable<?>) inheritedGroups) {
                String groupName = (String) group.getClass()
                        .getMethod("getName")
                        .invoke(group);

                if (bypassGroups.contains(groupName.toLowerCase())) {
                    return true;
                }
            }

        } catch (Exception e) {
            getLogger().warning("LuckPerms group check failed: " + e.getMessage());
        }

        return false;
    }

    public static HxBlockerCMD getInstance() {
        return instance;
    }

    public LuckPerms getLuckPerms() {
        return luckPerms;
    }
}
