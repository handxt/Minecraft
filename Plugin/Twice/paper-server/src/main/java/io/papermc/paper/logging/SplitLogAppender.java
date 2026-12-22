package io.papermc.paper.logging;

import java.io.Serializable;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.appender.FileAppender;
import org.apache.logging.log4j.core.Layout;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

public final class SplitLogAppender extends AbstractAppender {

    // Loggers that emit player-facing join/leave/chat/death/advancement lines
    private static final Set<String> PLAYER_LOGGERS = Set.of(
        "net.minecraft.server.players.PlayerList",
        "net.minecraft.server.level.ServerPlayer",
        "net.minecraft.server.network.ServerGamePacketListenerImpl",
        "net.minecraft.advancements.PlayerAdvancements",
        "org.bukkit.craftbukkit.entity.CraftPlayer"
    );

    private final FileAppender allAppender;
    private final FileAppender playersAppender;
    private final FileAppender pluginsAppender;

    private volatile Set<String> pluginNames = Set.of();
    private volatile int pluginCount = -1;

    SplitLogAppender(
        final String name,
        final Layout<? extends Serializable> layout,
        final FileAppender allAppender,
        final FileAppender playersAppender,
        final FileAppender pluginsAppender
    ) {
        super(name, null, layout, true);
        this.allAppender = allAppender;
        this.playersAppender = playersAppender;
        this.pluginsAppender = pluginsAppender;
    }

    @Override
    public void append(final LogEvent event) {
        try {
            this.allAppender.append(event);
            final String loggerName = event.getLoggerName();
            if (isPlayerLogger(loggerName)) {
                this.playersAppender.append(event);
            } else if (isPluginLogger(loggerName)) {
                this.pluginsAppender.append(event);
            }
        } catch (final Throwable ignored) {
            // Logging must never break the server
        }
    }

    static boolean isPlayerLogger(final String loggerName) {
        return loggerName != null && PLAYER_LOGGERS.contains(loggerName);
    }

    boolean isPluginLogger(final String loggerName) {
        if (loggerName == null) {
            return false;
        }
        try {
            final Server server = Bukkit.getServer();
            if (server == null) {
                return false;
            }
            final Plugin[] plugins = server.getPluginManager().getPlugins();
            if (plugins.length != this.pluginCount) {
                final java.util.Set<String> names = new java.util.HashSet<>();
                for (final Plugin plugin : plugins) {
                    names.add(plugin.getDescription().getName());
                }
                this.pluginNames = Set.copyOf(names);
                this.pluginCount = plugins.length;
            }
            return this.pluginNames.contains(loggerName);
        } catch (final Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean stop(final long timeout, final TimeUnit timeUnit) {
        this.allAppender.stop(timeout, timeUnit);
        this.playersAppender.stop(timeout, timeUnit);
        this.pluginsAppender.stop(timeout, timeUnit);
        return super.stop(timeout, timeUnit);
    }
}
