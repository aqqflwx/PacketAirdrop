package org.aqqflwx.packetairdrop.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Gives tests access to the config.yml that ships in the jar. */
public final class BundledConfig {

    private static final Path FILE = Path.of("src/main/resources/config.yml");

    private BundledConfig() {
    }

    public static YamlConfiguration yaml() {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(FILE.toFile());
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The {@code messages} section as text, to be appended to a test config. */
    public static String messagesText() throws IOException {
        String text = Files.readString(FILE).replace("\r\n", "\n");
        return text.substring(text.indexOf("\nmessages:"));
    }
}
