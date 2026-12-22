package io.papermc.paper.console;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.plugins.Plugin;
import org.apache.logging.log4j.core.pattern.ConverterKeys;
import org.apache.logging.log4j.core.pattern.LogEventPatternConverter;
import org.apache.logging.log4j.core.pattern.PatternConverter;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;

@Plugin(name = "twiceCategory", category = PatternConverter.CATEGORY)
@ConverterKeys({"twiceCategory"})
public final class CategoryConverter extends LogEventPatternConverter {

    // Keep in sync with io.papermc.paper.logging.SplitLogAppender
    private static final Set<String> PLAYER_LOGGERS = Set.of(
        "net.minecraft.server.players.PlayerList",
        "net.minecraft.server.level.ServerPlayer",
        "net.minecraft.server.network.ServerGamePacketListenerImpl",
        "net.minecraft.advancements.PlayerAdvancements",
        "org.bukkit.craftbukkit.entity.CraftPlayer"
    );

    private static final Set<String> SYSTEM_LOGGERS = Set.of(
        "bootstrap",
        "spark",
        "PluginInitializerManager",
        "MoonriseCommon"
    );

    private static final List<String> SYSTEM_PREFIXES = List.of(
        "io.papermc.paper.",
        "org.bukkit.craftbukkit.",
        "net.minecraft.server.",
        "ca.spottedleaf.moonrise.",
        "ca.spottedleaf.dataconverter.",
        "com.destroystokyo.paper.",
        "org.spigotmc."
    );

    private static volatile Set<String> pluginNames = Set.of();
    private static volatile int pluginCount = -1;

    private CategoryConverter() {
        super("twiceCategory", null);
    }

    @Override
    public void format(final LogEvent event, final StringBuilder toAppendTo) {
        toAppendTo.append(headerFor(event.getLoggerName())).append('\n');
    }

    private static String headerFor(final String loggerName) {
        if (isPlayerLogger(loggerName)) {
            return "\u001B[1;38;5;214mPLAYER\u001B[0m"; // bold gold
        }
        if (isPluginLogger(loggerName)) {
            return "\u001B[1;36mPLUGIN\u001B[0m"; // bold cyan
        }
        if (isSystemLogger(loggerName)) {
            return "\u001B[1;90mSYSTEM\u001B[0m"; // bold gray
        }
        return "\u001B[1;35mUNKNOWN\u001B[0m"; // bold magenta
    }

    private static boolean isPlayerLogger(final String loggerName) {
        return loggerName != null && PLAYER_LOGGERS.contains(loggerName);
    }

    private static boolean isPluginLogger(final String loggerName) {
        if (loggerName == null) {
            return false;
        }
        try {
            final Server server = Bukkit.getServer();
            if (server == null) {
                return false;
            }
            final PluginManager pluginManager = server.getPluginManager();
            final org.bukkit.plugin.Plugin[] plugins = pluginManager.getPlugins();
            if (plugins.length != pluginCount) {
                final Set<String> names = new HashSet<>();
                for (final org.bukkit.plugin.Plugin plugin : plugins) {
                    names.add(plugin.getDescription().getName());
                }
                pluginNames = Set.copyOf(names);
                pluginCount = plugins.length;
            }
            return pluginNames.contains(loggerName);
        } catch (final Throwable ignored) {
            return false;
        }
    }

    private static boolean isSystemLogger(final String loggerName) {
        if (loggerName == null) {
            return false;
        }
        if (SYSTEM_LOGGERS.contains(loggerName)) {
            return true;
        }
        for (final String prefix : SYSTEM_PREFIXES) {
            if (loggerName.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public static CategoryConverter newInstance(final Configuration config, final String[] options) {
        return new CategoryConverter();
    }
}
