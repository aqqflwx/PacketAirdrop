package org.aqqflwx.packetairdrop.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

/** Gives tests access to the files that ship in the jar. */
public final class BundledConfig {

    public static final File CONFIG = new File("src/main/resources/config.yml");
    public static final File MESSAGES = new File("src/main/resources/messages.yml");

    private BundledConfig() {
    }

    public static YamlConfiguration config() {
        return read(CONFIG);
    }

    public static YamlConfiguration messages() {
        return read(MESSAGES);
    }

    private static YamlConfiguration read(File file) {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(file);
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }
}
