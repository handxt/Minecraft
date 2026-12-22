package io.papermc.paper.util;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;

public final class PaperCacheDir {

    private static final Path PATH = Path.of(".twice");
    private static final Path LEGACY_PATH = Path.of(".paper");
    private static final Logger LOGGER = LogUtils.getLogger();

    public static Path get() {
        migrateLegacy();
        if (!Files.exists(PATH)) {
            try {
                Files.createDirectories(PATH);
            } catch (final IOException e) {
                throw new RuntimeException("Error creating .twice cache dir", e);
            }
        }
        if (!Files.isDirectory(PATH)) {
            throw new RuntimeException(".twice cache dir is not a directory");
        }
        return PATH;
    }

    private static void migrateLegacy() {
        if (!Files.isDirectory(LEGACY_PATH)) {
            return;
        }
        try {
            if (!Files.exists(PATH)) {
                Files.move(LEGACY_PATH, PATH);
                return;
            }
            try (var stream = Files.list(LEGACY_PATH)) {
                for (final Path entry : stream.toList()) {
                    final Path target = PATH.resolve(entry.getFileName());
                    if (!Files.exists(target)) {
                        Files.move(entry, target);
                    } else if (Files.isRegularFile(entry)) {
                        Files.deleteIfExists(entry);
                    }
                }
            }
            Files.deleteIfExists(LEGACY_PATH);
        } catch (final IOException e) {
            LOGGER.error("Error migrating legacy .paper dir to .twice", e);
        }
    }

    public static Path get(final String child) {
        return get().resolve(child);
    }

    public static Path moveFromServerRootAndGet(final String child, final String newName) {
        // Keep this for individual use until a more unified migration place is made for larger config migrations
        final Path path = Path.of(child);
        final Path target = get(newName);
        if (!Files.isRegularFile(path)) {
            return target;
        }

        if (Files.exists(target)) {
            // Delete the one in the server root
            try {
                Files.deleteIfExists(path);
            } catch (final IOException e) {
                LOGGER.error("Error deleting file: {}", child, e);
            }
        } else {
            // Move into .twice
            try {
                Files.move(path, target);
            } catch (final IOException e) {
                LOGGER.error("Error moving file: {}", child, e);
            }
        }
        return target;
    }
}
