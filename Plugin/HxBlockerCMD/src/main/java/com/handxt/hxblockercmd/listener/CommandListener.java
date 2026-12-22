package com.handxt.hxblockercmd.listener;

import com.handxt.hxblockercmd.HxBlockerCMD;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.server.TabCompleteEvent;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CommandListener implements Listener {

    private final HxBlockerCMD plugin;

    private final Set<String> blockedCommands = new HashSet<>();
    private final Set<String> bypassGroups = new HashSet<>();

    private boolean hideMode;
    private boolean blockMode;

    public CommandListener(HxBlockerCMD plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        blockedCommands.clear();
        bypassGroups.clear();

        plugin.reloadConfig();

        hideMode = plugin.getConfig().getBoolean("mode.hide");
        blockMode = plugin.getConfig().getBoolean("mode.block");

        plugin.getConfig()
                .getStringList("commands")
                .forEach(command -> {
                    String normalized = normalize(command);
                    if (!normalized.isEmpty()) {
                        blockedCommands.add(normalized);
                    }
                });

        plugin.getConfig()
                .getStringList("groups")
                .forEach(group ->
                        bypassGroups.add(group.toLowerCase())
                );

        // Force refresh command list for all online players
        // so PlayerCommandSendEvent fires again with updated blockedCommands
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.updateCommands();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandSend(PlayerCommandSendEvent event) {
        if (!hideMode) {
            return;
        }

        Player player = event.getPlayer();

        if (canBypass(player)) {
            return;
        }

        event.getCommands().removeIf(this::isBlocked);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!blockMode) {
            return;
        }

        Player player = event.getPlayer();

        if (canBypass(player)) {
            return;
        }

        String rawCommand = event.getMessage().split(" ")[0];
        String command = normalize(rawCommand);

        if (!isBlocked(command)) {
            return;
        }

        event.setCancelled(true);

        // Remove leading / for display
        String displayCommand = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;

        // Build vanilla-style error message
        String mmString = "<red>Unknown or incomplete command, see below for error\n"
                + "<underlined>" + displayCommand + "</underlined>"
                + "<italic><--[HERE]</italic>";

        player.sendMessage(MiniMessage.miniMessage().deserialize(mmString));

        showTitle(player);
        playSound(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTabComplete(TabCompleteEvent event) {
        if (!(event.getSender() instanceof Player player)) {
            return;
        }

        if (!hideMode) {
            return;
        }

        if (canBypass(player)) {
            return;
        }

        String buffer = event.getBuffer();
        String command = normalize(buffer.split(" ")[0]);

        // If the command being typed is blocked, clear ALL completions
        if (isBlocked(command)) {
            event.setCompletions(List.of());
            return;
        }

        // Otherwise remove blocked commands from general completions
        event.getCompletions().removeIf(this::isBlocked);
    }

    private boolean canBypass(Player player) {
        return player.isOp()
                || player.hasPermission("hxblockercmd.bypass")
                || plugin.hasGroupBypass(player, bypassGroups);
    }

    /**
     * Checks if a command is blocked.
     * Handles both direct matches and namespaced variants.
     */
    private boolean isBlocked(String command) {
        String normalized = normalize(command);

        // Direct match
        if (blockedCommands.contains(normalized)) {
            return true;
        }

        // Check namespaced version: e.g. "bukkit:plugins" when "plugins" is blocked
        if (normalized.contains(":")) {
            String baseCommand = normalized.substring(normalized.indexOf(':') + 1);
            if (blockedCommands.contains(baseCommand)) {
                return true;
            }
        }

        return false;
    }

    private String normalize(String text) {
        return text.toLowerCase()
                .replace("/", "")
                .trim();
    }

    private void showTitle(Player player) {
        String title = plugin.getConfig().getString("title.text", "&c&lDamn");
        String subtitle = plugin.getConfig().getString("title.subtitle", "");

        int fadeIn = plugin.getConfig().getInt("title.fade-in");
        int stay = plugin.getConfig().getInt("title.stay");
        int fadeOut = plugin.getConfig().getInt("title.fade-out");

        Title.Times times = Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L)
        );

        player.showTitle(
                Title.title(
                        MiniMessage.miniMessage().deserialize(colorize(title)),
                        MiniMessage.miniMessage().deserialize(colorize(subtitle)),
                        times
                )
        );
    }

    private void playSound(Player player) {
        String soundName = plugin.getConfig().getString("sound");

        if (soundName == null || soundName.isEmpty()) {
            return;
        }

        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase());
            player.playSound(player.getLocation(), sound, 1f, 1f);
        } catch (Exception ignored) {
        }
    }

    private String colorize(String text) {
        return text
                .replace("&0", "<black>")
                .replace("&1", "<dark_blue>")
                .replace("&2", "<dark_green>")
                .replace("&3", "<dark_aqua>")
                .replace("&4", "<dark_red>")
                .replace("&5", "<dark_purple>")
                .replace("&6", "<gold>")
                .replace("&7", "<gray>")
                .replace("&8", "<dark_gray>")
                .replace("&9", "<blue>")
                .replace("&a", "<green>")
                .replace("&b", "<aqua>")
                .replace("&c", "<red>")
                .replace("&d", "<light_purple>")
                .replace("&e", "<yellow>")
                .replace("&f", "<white>")
                .replace("&k", "<obfuscated>")
                .replace("&l", "<bold>")
                .replace("&m", "<strikethrough>")
                .replace("&n", "<underlined>")
                .replace("&o", "<italic>")
                .replace("&r", "<reset>");
    }
}
