package org.aqqflwx.packetairdrop.config;

import lombok.RequiredArgsConstructor;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Reads single values. A bad one is replaced with a default and reported with its path. */
@RequiredArgsConstructor
final class ConfigReader {

    private final ConfigurationSection root;
    private final List<String> problems;

    /** A config from an older version may lack a whole section: one warning about it is enough. */
    boolean hasSection(String path, String consequence) {
        if (root.getConfigurationSection(path) != null) {
            return true;
        }
        problems.add(path + ": no such section; " + consequence);
        return false;
    }

    Object raw(String path) {
        return root.get(path);
    }

    int integer(String path, int min, int max, int fallback) {
        Object value = root.get(path);
        if (isIntBetween(value, min, max)) {
            return (int) value;
        }
        report(path, "a whole number from " + min + " to " + max, value, fallback);
        return fallback;
    }

    boolean flag(String path, boolean fallback) {
        if (root.get(path) instanceof Boolean value) {
            return value;
        }
        report(path, "true or false", root.get(path), fallback);
        return fallback;
    }

    String text(String path, String fallback) {
        if (root.get(path) instanceof String text && !text.isBlank()) {
            return text;
        }
        report(path, "text", root.get(path), fallback);
        return fallback;
    }

    <E extends Enum<E>> E choice(String path, E fallback) {
        E[] choices = fallback.getDeclaringClass().getEnumConstants();
        Object value = root.get(path);
        for (E choice : choices) {
            if (choice.name().equalsIgnoreCase(String.valueOf(value))) {
                return choice;
            }
        }
        report(path, "one of " + Arrays.toString(choices).toLowerCase(Locale.ROOT), value,
                fallback.name().toLowerCase(Locale.ROOT));
        return fallback;
    }

    void report(String path, String expected, Object value, Object fallback) {
        problems.add(path + ": expected " + expected + ", got " + describe(value) + "; using " + fallback);
    }

    void report(String problem) {
        problems.add(problem);
    }

    static boolean isIntBetween(Object value, int min, int max) {
        return value instanceof Integer number && number >= min && number <= max;
    }

    static String describe(Object value) {
        return value == null ? "nothing" : "'" + value + "'";
    }
}
