package org.aqqflwx.packetairdrop.location;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/** Places chosen by administrators, kept in points.yml, which can also be edited by hand. Main thread only. */
@RequiredArgsConstructor
public final class LandingPoints {

    private static final String ROOT = "points";
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final List<String> HEADER = List.of(
            "Точки для режима location.mode: points",
            "Добавить: /airdrop point add <имя>. После ручной правки выполните /airdrop reload");

    private final File file;
    private final Logger logger;

    private Map<String, AirdropPosition> points = Map.of();

    /** Reads the file again. If it is broken, the points that are already known stay. */
    public void load() throws IOException, InvalidConfigurationException {
        points = parse(read());
    }

    public @NotNull @UnmodifiableView Map<String, AirdropPosition> all() {
        return Collections.unmodifiableMap(points);
    }

    public static boolean isValidName(@NotNull String name) {
        return NAME.matcher(name.toLowerCase(Locale.ROOT)).matches();
    }

    /** Returns false if there is such a point already. */
    public boolean add(@NotNull String name, @NotNull AirdropPosition position)
            throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = read();
        String path = pathOf(yaml, name);
        if (yaml.contains(path)) {
            return false;
        }
        yaml.set(path + ".world", position.world());
        yaml.set(path + ".x", position.x());
        yaml.set(path + ".y", position.y());
        yaml.set(path + ".z", position.z());
        save(yaml);
        return true;
    }

    /** Returns false if there is no such point. */
    public boolean remove(@NotNull String name) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = read();
        String path = pathOf(yaml, name);
        if (!yaml.contains(path)) {
            return false;
        }
        yaml.set(path, null);
        save(yaml);
        return true;
    }

    /** Names differ only in case only by mistake, and a point written by hand may have capital letters. */
    private static String pathOf(YamlConfiguration yaml, String name) {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Bad point name: " + name);
        }
        ConfigurationSection section = yaml.getConfigurationSection(ROOT);
        String known = section == null ? null
                : section.getKeys(false).stream().filter(name::equalsIgnoreCase).findFirst().orElse(null);
        return ROOT + "." + (known == null ? name.toLowerCase(Locale.ROOT) : known);
    }

    /** Always starts from the file, so a change made by hand is never lost. */
    private YamlConfiguration read() throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        if (file.exists()) {
            try {
                yaml.load(file);
            } catch (InvalidConfigurationException e) {
                throw new InvalidConfigurationException(file.getName() + ": " + e.getMessage(), e);
            }
        }
        return yaml;
    }

    private void save(YamlConfiguration yaml) throws IOException {
        if (!file.exists()) {
            yaml.options().setHeader(HEADER);
        }
        // Written aside and then moved: a crash in the middle must not destroy the points
        Path target = file.toPath();
        Path temporary = target.resolveSibling(file.getName() + ".tmp");
        yaml.save(temporary.toFile());
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        points = parse(yaml);
    }

    private Map<String, AirdropPosition> parse(YamlConfiguration yaml) {
        Map<String, AirdropPosition> result = new TreeMap<>();
        ConfigurationSection section = yaml.getConfigurationSection(ROOT);
        if (section == null) {
            return result;
        }
        for (String name : section.getKeys(false)) {
            if (isValidName(name) && section.get(name + ".world") instanceof String world
                    && section.get(name + ".x") instanceof Integer x && section.get(name + ".y") instanceof Integer y
                    && section.get(name + ".z") instanceof Integer z) {
                result.put(name, new AirdropPosition(world, x, y, z));
            } else {
                logger.warning(file.getName() + ": " + ROOT + "." + name
                        + ": expected a world and whole x, y, z; skipped");
            }
        }
        return result;
    }
}
