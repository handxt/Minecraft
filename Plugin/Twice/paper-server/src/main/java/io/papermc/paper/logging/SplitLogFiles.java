package io.papermc.paper.logging;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.FileAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.layout.PatternLayout;

public final class SplitLogFiles {

    private static final Path LATEST_DIR = Path.of("logs", "latest");

    private SplitLogFiles() {
    }

    public static void install() {
        if (Boolean.getBoolean("twice.disableSplitLogs")) {
            return;
        }
        try {
            rotateLatest();
            Files.createDirectories(LATEST_DIR);

            final FileAppender allAppender = createFileAppender("TwiceAllFile", LATEST_DIR.resolve("all.log"));
            final FileAppender playersAppender = createFileAppender("TwicePlayersFile", LATEST_DIR.resolve("players.log"));
            final FileAppender pluginsAppender = createFileAppender("TwicePluginsFile", LATEST_DIR.resolve("plugins.log"));

            final SplitLogAppender splitAppender = new SplitLogAppender("TwiceSplitFiles", createLayout(), allAppender, playersAppender, pluginsAppender);
            splitAppender.start();

            final LoggerContext context = (LoggerContext) LogManager.getContext(false);
            final Configuration configuration = context.getConfiguration();
            configuration.addAppender(splitAppender);
            configuration.getRootLogger().addAppender(splitAppender, null, null);
            context.updateLoggers();
        } catch (final Throwable t) {
            System.err.println("Failed to install Twice split log files:");
            t.printStackTrace();
        }
    }

    // Moves the previous session's logs/latest/ folder to logs/<yyyy-MM-dd>/ (with -2, -3, ... on collisions)
    private static void rotateLatest() throws java.io.IOException {
        if (!Files.isDirectory(LATEST_DIR)) {
            return;
        }
        final Path logsDir = LATEST_DIR.getParent();
        final String date = LocalDate.now().toString();
        Path target = logsDir.resolve(date);
        int suffix = 2;
        while (Files.exists(target)) {
            target = logsDir.resolve(date + "-" + suffix++);
        }
        Files.move(LATEST_DIR, target);
    }

    private static PatternLayout createLayout() {
        // Same pattern as the main File appender in log4j2.xml, always showing the logger name
        return PatternLayout.newBuilder()
            .withPattern("[%d{HH:mm:ss}] [%t/%level]: [%logger] %stripAnsi{%msg}%n%xEx{full}")
            .build();
    }

    private static FileAppender createFileAppender(final String name, final Path file) throws java.io.IOException {
        final FileAppender appender = FileAppender.newBuilder()
            .withName(name)
            .withFileName(file.toString())
            .withAppend(true)
            .withImmediateFlush(true)
            .withLayout(createLayout())
            .build();
        appender.start();
        if (!appender.isStarted()) {
            throw new java.io.IOException("Failed to start split log appender for " + file);
        }
        return appender;
    }
}
