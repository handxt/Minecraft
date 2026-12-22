package io.papermc.paper.util;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.slf4j.Logger;

public final class PlayerFiles {

    private static final Logger LOGGER = LogUtils.getLogger();

    // Twice: legacy server-root player files and their locations under player/
    private static final Map<String, String> LEGACY_TO_NEW = Map.of(
        "banned-players.json", "player/playerBannedPlayers.json",
        "banned-ips.json", "player/playerBannedIps.json",
        "ops.json", "player/playerOps.json",
        "whitelist.json", "player/playerWhitelist.json",
        "usercache.json", "player/playerUserCache.json"
    );

    private PlayerFiles() {
    }

    public static void migrateLegacyFiles() {
        for (final Map.Entry<String, String> entry : LEGACY_TO_NEW.entrySet()) {
            final Path legacy = Path.of(entry.getKey());
            final Path target = Path.of(entry.getValue());
            if (!Files.isRegularFile(legacy)) {
                continue;
            }
            if (Files.exists(target)) {
                LOGGER.warn("Both {} and {} exist; keeping {} and leaving the legacy file in place", legacy, target, target);
                continue;
            }
            try {
                Files.createDirectories(target.getParent());
                Files.move(legacy, target);
                LOGGER.info("Migrated {} to {}", legacy, target);
            } catch (final IOException e) {
                LOGGER.error("Failed to migrate {} to {}", legacy, target, e);
            }
        }
    }
}
