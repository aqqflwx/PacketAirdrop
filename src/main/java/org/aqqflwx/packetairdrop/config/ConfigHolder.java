package org.aqqflwx.packetairdrop.config;

import lombok.RequiredArgsConstructor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.logging.Logger;

/** Keeps the current config snapshot. Main thread only. */
@RequiredArgsConstructor
public final class ConfigHolder {

    private final ConfigParser parser;
    private final File file;
    private final Logger logger;

    private PluginConfig current;

    /** Reads the file again and logs its problems. If the file cannot be read, the previous snapshot stays. */
    public @NotNull ConfigResult load() throws IOException, InvalidConfigurationException {
        ConfigResult result = parser.load(file);
        current = result.config();
        result.problems().forEach(problem -> logger.warning("config.yml: " + problem));
        logger.info("Loaded " + current.loot().entries().size() + " loot entries");
        return result;
    }

    /** @throws IllegalStateException if the config has never been loaded */
    public @NotNull PluginConfig get() {
        if (current == null) {
            throw new IllegalStateException("Config is not loaded");
        }
        return current;
    }
}
