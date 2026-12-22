package org.aqqflwx.packetairdrop.config;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.IntRange;
import org.aqqflwx.packetairdrop.loot.ItemCatalog;
import org.aqqflwx.packetairdrop.loot.LootEntry;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.aqqflwx.packetairdrop.render.VisualSettings;
import org.aqqflwx.packetairdrop.storage.StorageSettings;
import org.aqqflwx.packetairdrop.storage.StorageType;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Turns config.yml and messages.yml into a {@link PluginConfig}. A bad value never fails the whole config: phases,
 * visuals, rolls, storage and messages fall back to defaults, loot entries are skipped, and each case is reported with
 * the path to the value.
 */
@RequiredArgsConstructor
public final class ConfigParser {

    private static final int DEFAULT_ANNOUNCE_SECONDS = 60;
    private static final int DEFAULT_SEALED_SECONDS = 120;
    private static final int DEFAULT_OPEN_SECONDS = 90;
    private static final int MAX_PHASE_SECONDS = 3600;

    private static final VisualSettings DEFAULT_VISUAL =
            new VisualSettings(96, 45, true, NamespacedKey.minecraft("crying_obsidian"));
    private static final IntRange VIEW_DISTANCE_LIMITS = new IntRange(16, 160);
    private static final IntRange HEIGHT_LIMITS = new IntRange(15, 100);

    private static final IntRange DEFAULT_ROLLS = new IntRange(5, 9);
    private static final int MAX_ENCHANTMENT_LEVEL = 255;

    private static final StorageSettings DEFAULT_STORAGE =
            new StorageSettings(StorageType.SQLITE, "localhost", 5432, "airdrop", "airdrop", "", 4);
    private static final int MAX_PORT = 65535;
    private static final int MAX_POOL_SIZE = 32;
    private static final String PASSWORD_VARIABLE = "AIRDROP_DB_PASSWORD";

    private static final Pattern AMOUNT = Pattern.compile("(\\d{1,4})(?:\\s*-\\s*(\\d{1,4}))?");

    private final ItemCatalog items;
    /** The messages.yml from the jar, the only place where default messages are written. */
    private final ConfigurationSection defaultMessages;
    /** Returns the value of an environment variable or null. */
    private final UnaryOperator<String> environment;

    public ConfigParser(@NotNull ItemCatalog items, @NotNull ConfigurationSection defaultMessages) {
        this(items, defaultMessages, System::getenv);
    }

    /**
     * @throws InvalidConfigurationException if one of the files is not valid YAML.
     *         {@link YamlConfiguration#loadConfiguration(File)} would log this and return an empty config
     */
    public @NotNull ConfigResult load(@NotNull File config, @NotNull File messages)
            throws IOException, InvalidConfigurationException {
        return parse(read(config), read(messages));
    }

    private static YamlConfiguration read(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (InvalidConfigurationException e) {
            throw new InvalidConfigurationException(file.getName() + ": " + e.getMessage(), e);
        }
        return yaml;
    }

    public @NotNull ConfigResult parse(@NotNull ConfigurationSection root, @NotNull ConfigurationSection texts) {
        List<String> problems = new ArrayList<>();
        PhaseDurations phases = PhaseDurations.ofSeconds(
                parseSeconds(root, "phases.announce", DEFAULT_ANNOUNCE_SECONDS, problems),
                parseSeconds(root, "phases.sealed", DEFAULT_SEALED_SECONDS, problems),
                parseSeconds(root, "phases.open", DEFAULT_OPEN_SECONDS, problems));
        LootTable loot = new LootTable(parseRolls(root, problems), parseEntries(root, problems));
        VisualSettings visual = parseVisual(root, problems);
        StorageSettings storage = parseStorage(root, problems);
        boolean debug = parseDebug(root, problems);
        if (root.contains("messages")) {
            problems.add("messages: this section has moved to messages.yml and is ignored here");
        }
        List<String> textProblems = new ArrayList<>();
        Messages messages = new Messages(parseTemplates(texts, textProblems), debug);
        return new ConfigResult(new PluginConfig(phases, visual, loot, messages, storage), Stream.concat(
                problems.stream().map(problem -> "config.yml: " + problem),
                textProblems.stream().map(problem -> "messages.yml: " + problem)).toList());
    }

    private int parseSeconds(ConfigurationSection root, String path, int fallback, List<String> problems) {
        Object value = root.get(path);
        if (isIntBetween(value, 1, MAX_PHASE_SECONDS)) {
            return (int) value;
        }
        problems.add(path + ": expected seconds from 1 to " + MAX_PHASE_SECONDS + ", got " + describe(value)
                + "; using " + fallback);
        return fallback;
    }

    private IntRange parseRolls(ConfigurationSection root, List<String> problems) {
        Object min = root.get("loot.rolls.min");
        Object max = root.get("loot.rolls.max");
        if (isIntBetween(min, 1, LootTable.MAX_ROLLS) && isIntBetween(max, 1, LootTable.MAX_ROLLS) && (int) min <= (int) max) {
            return new IntRange((int) min, (int) max);
        }
        problems.add("loot.rolls: expected min and max from 1 to " + LootTable.MAX_ROLLS + " with min not above max, got min "
                + describe(min) + " and max " + describe(max) + "; using " + DEFAULT_ROLLS.min() + " and "
                + DEFAULT_ROLLS.max());
        return DEFAULT_ROLLS;
    }

    private List<LootEntry> parseEntries(ConfigurationSection root, List<String> problems) {
        List<LootEntry> entries = new ArrayList<>();
        Object value = root.get("loot.entries");
        if (value instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                parseEntry(list.get(i), "loot.entries[" + i + "]", entries, problems);
            }
        } else {
            problems.add("loot.entries: expected a list, got " + describe(value));
        }
        if (entries.isEmpty()) {
            problems.add("loot.entries: no usable entries, airdrops will not start");
        }
        return entries;
    }

    /** Checks every field before giving up, so that all mistakes in an entry are reported at once. */
    private void parseEntry(Object value, String path, List<LootEntry> entries, List<String> problems) {
        if (!(value instanceof Map<?, ?> raw)) {
            problems.add(path + ": expected an entry with item, amount, weight and rarity, got " + describe(value)
                    + "; skipped");
            return;
        }
        List<String> errors = new ArrayList<>();
        NamespacedKey item = parseKey(raw.get("item"));
        OptionalInt maxStackSize = item == null ? OptionalInt.empty() : items.maxStackSize(item);
        if (maxStackSize.isEmpty()) {
            errors.add(path + ".item: unknown item " + describe(raw.get("item")));
        }
        IntRange amount = parseAmount(raw.get("amount"));
        if (amount == null) {
            errors.add(path + ".amount: expected a positive number or a range like 4-12, got "
                    + describe(raw.get("amount")));
        } else if (maxStackSize.isPresent() && amount.max() > maxStackSize.getAsInt()) {
            errors.add(path + ".amount: " + amount.max() + " is more than a full stack of " + maxStackSize.getAsInt());
        }
        Object weight = raw.get("weight");
        if (!isIntBetween(weight, 1, Integer.MAX_VALUE)) {
            errors.add(path + ".weight: expected a positive integer, got " + describe(weight));
        }
        Rarity rarity = parseRarity(raw.get("rarity"));
        if (rarity == null) {
            errors.add(path + ".rarity: expected one of " + Arrays.toString(Rarity.values()) + ", got "
                    + describe(raw.get("rarity")));
        }
        Map<NamespacedKey, Integer> enchantments =
                parseEnchantments(raw.get("enchantments"), path + ".enchantments", errors);

        if (errors.isEmpty()) {
            entries.add(new LootEntry(item, amount, (int) weight, rarity, enchantments));
        } else {
            errors.forEach(error -> problems.add(error + "; entry skipped"));
        }
    }

    private Map<NamespacedKey, Integer> parseEnchantments(Object value, String path, List<String> errors) {
        Map<NamespacedKey, Integer> enchantments = new HashMap<>();
        if (value == null) {
            return enchantments;
        }
        if (!(value instanceof Map<?, ?> raw)) {
            errors.add(path + ": expected pairs like sharpness: 5, got " + describe(value));
            return enchantments;
        }
        raw.forEach((name, level) -> {
            NamespacedKey key = parseKey(name);
            if (key == null || !items.hasEnchantment(key)) {
                errors.add(path + "." + name + ": unknown enchantment");
            } else if (!isIntBetween(level, 1, MAX_ENCHANTMENT_LEVEL)) {
                errors.add(path + "." + name + ": expected a level from 1 to " + MAX_ENCHANTMENT_LEVEL + ", got "
                        + describe(level));
            } else {
                enchantments.put(key, (int) level);
            }
        });
        return enchantments;
    }

    private Map<MessageKey, String> parseTemplates(ConfigurationSection texts, List<String> problems) {
        Map<MessageKey, String> templates = new EnumMap<>(MessageKey.class);
        List<String> missing = new ArrayList<>();
        for (MessageKey key : MessageKey.values()) {
            Object value = texts.get(key.path());
            if (value instanceof String template && Messages.isValid(template)) {
                templates.put(key, template);
            } else {
                templates.put(key, defaultMessages.getString(key.path()));
                if (value == null) {
                    missing.add(key.path());
                    continue;
                }
                problems.add(key.path() + ": expected MiniMessage text in quotes, got " + describe(value)
                        + "; using the default");
            }
        }
        // After an update a file from an older version lacks many texts at once
        if (!missing.isEmpty()) {
            problems.add("missing texts, using defaults: " + String.join(", ", missing));
        }
        return templates;
    }

    private VisualSettings parseVisual(ConfigurationSection root, List<String> problems) {
        // A config from an older version has no such section at all: one warning is enough
        if (root.getConfigurationSection("visual") == null) {
            problems.add("visual: no such section; using defaults");
            return DEFAULT_VISUAL;
        }
        Object wave = root.get("visual.ground-wave");
        if (!(wave instanceof Boolean)) {
            problems.add("visual.ground-wave: expected true or false, got " + describe(wave) + "; using "
                    + DEFAULT_VISUAL.groundWave());
        }
        Object blockName = root.get("visual.shard-block");
        NamespacedKey block = parseKey(blockName);
        if (block == null || !items.hasBlock(block)) {
            problems.add("visual.shard-block: unknown or not solid block " + describe(blockName) + "; using "
                    + DEFAULT_VISUAL.shardBlock().getKey());
            block = DEFAULT_VISUAL.shardBlock();
        }
        return new VisualSettings(
                parseBlocks(root, "visual.view-distance", VIEW_DISTANCE_LIMITS, DEFAULT_VISUAL.viewDistance(), problems),
                parseBlocks(root, "visual.height", HEIGHT_LIMITS, DEFAULT_VISUAL.height(), problems),
                wave instanceof Boolean enabled ? enabled : DEFAULT_VISUAL.groundWave(),
                block);
    }

    private int parseBlocks(ConfigurationSection root, String path, IntRange limits, int fallback,
                            List<String> problems) {
        Object value = root.get(path);
        if (isIntBetween(value, limits.min(), limits.max())) {
            return (int) value;
        }
        problems.add(path + ": expected blocks from " + limits.min() + " to " + limits.max() + ", got "
                + describe(value) + "; using " + fallback);
        return fallback;
    }

    private StorageSettings parseStorage(ConfigurationSection root, List<String> problems) {
        if (root.getConfigurationSection("storage") == null) {
            problems.add("storage: no such section; using defaults");
            return DEFAULT_STORAGE;
        }
        // The other settings are not used with SQLite, so there is no point in complaining about them
        return parseStorageType(root, problems) == StorageType.POSTGRESQL
                ? parsePostgresql(root, problems) : DEFAULT_STORAGE;
    }

    private StorageType parseStorageType(ConfigurationSection root, List<String> problems) {
        Object value = root.get("storage.type");
        for (StorageType type : StorageType.values()) {
            if (type.name().equalsIgnoreCase(String.valueOf(value))) {
                return type;
            }
        }
        problems.add("storage.type: expected sqlite or postgresql, got " + describe(value) + "; using sqlite");
        return DEFAULT_STORAGE.type();
    }

    private StorageSettings parsePostgresql(ConfigurationSection root, List<String> problems) {
        return new StorageSettings(StorageType.POSTGRESQL,
                parseText(root, "storage.postgresql.host", DEFAULT_STORAGE.host(), problems),
                parseNumber(root, "storage.postgresql.port", MAX_PORT, DEFAULT_STORAGE.port(), problems),
                parseText(root, "storage.postgresql.database", DEFAULT_STORAGE.database(), problems),
                parseText(root, "storage.postgresql.username", DEFAULT_STORAGE.username(), problems),
                parsePassword(root, problems),
                parseNumber(root, "storage.postgresql.pool-size", MAX_POOL_SIZE, DEFAULT_STORAGE.poolSize(), problems));
    }

    private String parseText(ConfigurationSection root, String path, String fallback, List<String> problems) {
        Object value = root.get(path);
        if (value instanceof String text && !text.isBlank()) {
            return text;
        }
        problems.add(path + ": expected text, got " + describe(value) + "; using " + fallback);
        return fallback;
    }

    private int parseNumber(ConfigurationSection root, String path, int max, int fallback, List<String> problems) {
        Object value = root.get(path);
        if (isIntBetween(value, 1, max)) {
            return (int) value;
        }
        problems.add(path + ": expected a number from 1 to " + max + ", got " + describe(value) + "; using " + fallback);
        return fallback;
    }

    /** Never puts the value into a problem: problems go to the log. */
    private String parsePassword(ConfigurationSection root, List<String> problems) {
        String fromEnvironment = environment.apply(PASSWORD_VARIABLE);
        if (fromEnvironment != null && !fromEnvironment.isEmpty()) {
            return fromEnvironment;
        }
        if (root.get("storage.postgresql.password") instanceof String password) {
            return password;
        }
        problems.add("storage.postgresql.password: expected text in quotes; using an empty password");
        return DEFAULT_STORAGE.password();
    }

    private boolean parseDebug(ConfigurationSection root, List<String> problems) {
        Object value = root.get("debug");
        if (value != null && !(value instanceof Boolean)) {
            problems.add("debug: expected true or false, got " + describe(value) + "; using false");
        }
        return Boolean.TRUE.equals(value);
    }

    private static NamespacedKey parseKey(Object value) {
        return value instanceof String name ? NamespacedKey.fromString(name.toLowerCase(Locale.ROOT)) : null;
    }

    private static IntRange parseAmount(Object value) {
        Matcher matcher = AMOUNT.matcher(String.valueOf(value));
        if (!matcher.matches()) {
            return null;
        }
        int min = Integer.parseInt(matcher.group(1));
        int max = matcher.group(2) == null ? min : Integer.parseInt(matcher.group(2));
        return min >= 1 && min <= max ? new IntRange(min, max) : null;
    }

    private static Rarity parseRarity(Object value) {
        for (Rarity rarity : Rarity.values()) {
            if (rarity.name().equalsIgnoreCase(String.valueOf(value))) {
                return rarity;
            }
        }
        return null;
    }

    private static boolean isIntBetween(Object value, int min, int max) {
        return value instanceof Integer number && number >= min && number <= max;
    }

    private static String describe(Object value) {
        return value == null ? "nothing" : "'" + value + "'";
    }
}
