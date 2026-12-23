package org.aqqflwx.packetairdrop.config;

import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.IntRange;
import org.aqqflwx.packetairdrop.loot.ItemCatalog;
import org.aqqflwx.packetairdrop.loot.LootEntry;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.render.VisualSettings;
import org.aqqflwx.packetairdrop.storage.StorageSettings;
import org.aqqflwx.packetairdrop.storage.StorageType;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigParserTest {

    private static final String VALID_ENTRY = "{ item: DIAMOND, amount: 4-12, weight: 40, rarity: RARE }";

    /** The real environment must not affect the tests. */
    private final Map<String, String> environment = new HashMap<>();
    private final ConfigParser parser =
            new ConfigParser(new FakeCatalog(), BundledConfig.messages(), environment::get);

    @Test
    void bundledConfigHasNoProblems() throws Exception {
        ConfigResult result = parser.load(BundledConfig.CONFIG, BundledConfig.MESSAGES);

        assertEquals(List.of(), result.problems());
        assertEquals(PhaseDurations.ofSeconds(60, 120, 90), result.config().phases());
        assertEquals(new IntRange(5, 9), result.config().loot().rolls());
        assertEquals(4, result.config().loot().entries().size());
        assertEquals(
                new LootEntry(NamespacedKey.minecraft("netherite_sword"), new IntRange(1, 1), 5, Rarity.LEGENDARY,
                        Map.of(NamespacedKey.minecraft("sharpness"), 5, NamespacedKey.minecraft("fire_aspect"), 2)),
                result.config().loot().entries().get(3));
    }

    @Test
    void brokenYamlIsReportedToCaller(@TempDir Path folder) throws Exception {
        Path file = Files.writeString(folder.resolve("config.yml"), "phases: { announce: 60\nloot:");

        Exception config = assertThrows(InvalidConfigurationException.class,
                () -> parser.load(file.toFile(), BundledConfig.MESSAGES));
        assertTrue(config.getMessage().startsWith("config.yml: "), config::getMessage);
        assertThrows(InvalidConfigurationException.class, () -> parser.load(BundledConfig.CONFIG, file.toFile()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "3601", "1.5", "soon", "''", "99999999999"})
    void badPhaseFallsBackToDefault(String value) throws Exception {
        ConfigResult result = parse("5", "9", value, VALID_ENTRY);

        assertEquals(120 * 20, result.config().phases().ticks(AirdropPhase.SEALED));
        assertEquals(10 * 20, result.config().phases().ticks(AirdropPhase.ANNOUNCED));
        assertSingleProblem(result, "phases.sealed: ");
    }

    @Test
    void emptyConfigUsesDefaultsAndHasNoLoot() {
        ConfigResult result = parser.parse(new YamlConfiguration(), BundledConfig.messages());

        assertEquals(PhaseDurations.ofSeconds(60, 120, 90), result.config().phases());
        assertTrue(result.config().loot().isEmpty());
        assertTrue(result.problems().contains("config.yml: loot.entries: no usable entries, airdrops will not start"));
    }

    @ParameterizedTest
    @CsvSource({"1, 45", "7, 7"})
    void acceptsRollsWithinLimits(String min, String max) throws Exception {
        ConfigResult result = parse(min, max, "20", VALID_ENTRY);

        assertEquals(List.of(), result.problems());
        assertEquals(new IntRange(Integer.parseInt(min), Integer.parseInt(max)), result.config().loot().rolls());
    }

    @ParameterizedTest
    @CsvSource({"0, 5", "1, 46", "9, 5", "many, 5"})
    void badRollsFallBackToDefault(String min, String max) throws Exception {
        ConfigResult result = parse(min, max, "20", VALID_ENTRY);

        assertEquals(new IntRange(5, 9), result.config().loot().rolls());
        assertSingleProblem(result, "loot.rolls: ");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "item         | { item: NO_SUCH_ITEM, amount: 1, weight: 1, rarity: RARE }",
            "item         | { item: 'not a key', amount: 1, weight: 1, rarity: RARE }",
            "item         | { amount: 1, weight: 1, rarity: RARE }",
            "amount       | { item: DIAMOND, amount: 0, weight: 1, rarity: RARE }",
            "amount       | { item: DIAMOND, amount: -3, weight: 1, rarity: RARE }",
            "amount       | { item: DIAMOND, amount: 12-4, weight: 1, rarity: RARE }",
            "amount       | { item: DIAMOND, amount: 1-65, weight: 1, rarity: RARE }",
            "amount       | { item: NETHERITE_SWORD, amount: 2, weight: 1, rarity: RARE }",
            "weight       | { item: DIAMOND, amount: 1, weight: 0, rarity: RARE }",
            "weight       | { item: DIAMOND, amount: 1, weight: heavy, rarity: RARE }",
            "rarity       | { item: DIAMOND, amount: 1, weight: 1, rarity: MYTHIC }",
            "enchantments | { item: DIAMOND, amount: 1, weight: 1, rarity: RARE, enchantments: sharpness }",
            "enchantments.luck      | { item: DIAMOND, amount: 1, weight: 1, rarity: RARE, enchantments: { luck: 1 } }",
            "enchantments.sharpness | { item: DIAMOND, amount: 1, weight: 1, rarity: RARE, enchantments: { sharpness: 0 } }",
            "enchantments.sharpness | { item: DIAMOND, amount: 1, weight: 1, rarity: RARE, enchantments: { sharpness: 256 } }"
    })
    void skipsBadEntryAndNamesTheField(String field, String entry) throws Exception {
        ConfigResult result = parse("5", "9", "20", VALID_ENTRY, entry);

        assertEquals(1, result.config().loot().entries().size());
        assertSingleProblem(result, "loot.entries[1]." + field + ": ");
    }

    @Test
    void acceptsFullStackAndHighestEnchantmentLevel() throws Exception {
        ConfigResult result = parse("5", "9", "20",
                "{ item: minecraft:diamond, amount: 64, weight: 1, rarity: rare, enchantments: { sharpness: 255 } }");

        assertEquals(List.of(), result.problems());
        assertEquals(new IntRange(64, 64), result.config().loot().entries().getFirst().amount());
    }

    @Test
    void reportsEveryMistakeInOneEntry() throws Exception {
        ConfigResult result = parse("5", "9", "20", VALID_ENTRY, "{ item: DIAMOND, amount: 0, weight: 0, rarity: RARE }");

        assertEquals(2, result.problems().size());
    }

    @Test
    void keepsEntryIndexWhenListHasNonEntries() throws Exception {
        ConfigResult result = parse("5", "9", "20", "just text", VALID_ENTRY);

        assertEquals(1, result.config().loot().entries().size());
        assertSingleProblem(result, "loot.entries[0]: ");
    }

    @Test
    void readsVisualSettings() throws Exception {
        assertEquals(new VisualSettings(64, 30, false, NamespacedKey.minecraft("stone")),
                parse("5", "9", "20", VALID_ENTRY).config().visual());
    }

    @ParameterizedTest
    @CsvSource({"view-distance, 15", "view-distance, 161", "height, 14", "height, high", "ground-wave, 1",
            "shard-block, NO_SUCH_BLOCK"})
    void badVisualValueFallsBackToDefault(String key, String value) throws Exception {
        YamlConfiguration broken = new YamlConfiguration();
        broken.loadFromString("value: " + value);
        YamlConfiguration config = BundledConfig.config();
        config.set("visual." + key, broken.get("value"));

        ConfigResult result = parser.parse(config, BundledConfig.messages());

        assertEquals(new VisualSettings(96, 45, true, NamespacedKey.minecraft("crying_obsidian")),
                result.config().visual());
        assertSingleProblem(result, "visual." + key + ": ");
    }

    @Test
    void missingVisualSectionIsReportedOnce() {
        YamlConfiguration config = BundledConfig.config();
        config.set("visual", null);

        assertSingleProblem(parser.parse(config, BundledConfig.messages()), "visual: ");
    }

    @Test
    void sqliteIsTheDefaultStorage() {
        YamlConfiguration config = BundledConfig.config();
        assertEquals(StorageType.SQLITE, storage(config).type());

        config.set("storage.type", "mysql");
        ConfigResult badType = parser.parse(config, BundledConfig.messages());
        assertEquals(StorageType.SQLITE, badType.config().storage().type());
        assertSingleProblem(badType, "storage.type: ");

        config.set("storage", null);
        ConfigResult noSection = parser.parse(config, BundledConfig.messages());
        assertEquals(StorageType.SQLITE, noSection.config().storage().type());
        assertSingleProblem(noSection, "storage: ");
    }

    @Test
    void readsPostgresqlSettings() throws Exception {
        YamlConfiguration storage = new YamlConfiguration();
        storage.loadFromString("""
                type: PostgreSQL
                postgresql: { host: db, port: 6000, database: a, username: b, password: c, pool-size: 1 }
                """);
        YamlConfiguration config = BundledConfig.config();
        config.set("storage", storage);

        assertEquals(new StorageSettings(StorageType.POSTGRESQL, "db", 6000, "a", "b", "c", 1), storage(config));
    }

    @ParameterizedTest
    @CsvSource({"host, ''", "host, 5", "port, 0", "port, 65536", "database, ' '", "username, ~", "pool-size, 0",
            "pool-size, 33", "pool-size, many"})
    void badPostgresqlValueFallsBackToDefault(String key, String value) throws Exception {
        YamlConfiguration broken = new YamlConfiguration();
        broken.loadFromString("value: " + value);
        YamlConfiguration config = postgresql();
        config.set("storage.postgresql." + key, broken.get("value"));

        ConfigResult result = parser.parse(config, BundledConfig.messages());

        assertEquals(new StorageSettings(StorageType.POSTGRESQL, "localhost", 5432, "airdrop", "airdrop", "", 4),
                result.config().storage());
        assertSingleProblem(result, "storage.postgresql." + key + ": ");
    }

    @Test
    void passwordFromEnvironmentWins() {
        YamlConfiguration config = postgresql();
        config.set("storage.postgresql.password", "from file");
        assertEquals("from file", storage(config).password());

        environment.put("AIRDROP_DB_PASSWORD", "");
        assertEquals("from file", storage(config).password());

        environment.put("AIRDROP_DB_PASSWORD", "from environment");
        assertEquals("from environment", storage(config).password());
    }

    @Test
    void passwordNeverGetsIntoLogs() {
        YamlConfiguration config = postgresql();
        // YAML reads an unquoted password of digits as a number
        config.set("storage.postgresql.password", 987654);

        ConfigResult result = parser.parse(config, BundledConfig.messages());
        assertSingleProblem(result, "storage.postgresql.password: ");
        assertFalse(result.toString().contains("987654"), result::toString);

        config.set("storage.postgresql.password", "987654");
        assertFalse(parser.parse(config, BundledConfig.messages()).toString().contains("987654"));
    }

    @Test
    void oldMessagesSectionIsReported() {
        YamlConfiguration config = BundledConfig.config();
        config.set("messages.prefix", "old");

        assertSingleProblem(parser.parse(config, BundledConfig.messages()), "messages: ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"5", "'§cкрасный'", "[a, b]"})
    void badMessageFallsBackToDefault(String value) throws Exception {
        YamlConfiguration broken = new YamlConfiguration();
        broken.loadFromString("value: " + value);
        YamlConfiguration messages = BundledConfig.messages();
        messages.set("command.started", broken.get("value"));

        assertSingleProblem(parser.parse(BundledConfig.config(), messages), "command.started: ");
    }

    @Test
    void missingTextsAreReportedTogether() {
        YamlConfiguration messages = BundledConfig.messages();
        messages.set("menu", null);
        messages.set("command.started", null);

        ConfigResult result = parser.parse(BundledConfig.config(), messages);

        assertSingleProblem(result, "missing texts, using defaults: command.started, menu.title, ");
        assertTrue(result.config().messages().itemLines(MessageKey.MENU_ACTION).size() == 1);
    }

    @Test
    void emptyMessageIsAllowed() {
        YamlConfiguration messages = BundledConfig.messages();
        messages.set("command.started", "");

        assertEquals(List.of(), parser.parse(BundledConfig.config(), messages).problems());
    }

    @Test
    void readsDebug() {
        YamlConfiguration config = BundledConfig.config();
        config.set("debug", true);
        assertTrue(parser.parse(config, BundledConfig.messages()).config().messages().isDebug());

        config.set("debug", "maybe");
        ConfigResult result = parser.parse(config, BundledConfig.messages());
        assertFalse(result.config().messages().isDebug());
        assertSingleProblem(result, "debug: ");
    }

    @Test
    void bundledMessagesHaveNoUnusedTexts() {
        Set<String> used = Arrays.stream(MessageKey.values()).map(MessageKey::path).collect(Collectors.toSet());
        YamlConfiguration messages = BundledConfig.messages();

        assertEquals(used, messages.getKeys(true).stream()
                .filter(path -> !messages.isConfigurationSection(path)).collect(Collectors.toSet()));
    }

    private static YamlConfiguration postgresql() {
        YamlConfiguration config = BundledConfig.config();
        config.set("storage.type", "postgresql");
        return config;
    }

    private StorageSettings storage(YamlConfiguration config) {
        ConfigResult result = parser.parse(config, BundledConfig.messages());
        assertEquals(List.of(), result.problems());
        return result.config().storage();
    }

    private ConfigResult parse(String minRolls, String maxRolls, String sealed, String... entries)
            throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                phases: { announce: 10, sealed: %s, open: 30 }
                location: { mode: points }
                schedule: { enabled: false }
                visual: { view-distance: 64, height: 30, ground-wave: false, shard-block: STONE }
                loot:
                  rolls: { min: %s, max: %s }
                  entries:
                    - %s
                storage: { type: sqlite }
                """.formatted(sealed, minRolls, maxRolls, String.join("\n    - ", entries)));
        return parser.parse(yaml, BundledConfig.messages());
    }

    private static void assertSingleProblem(ConfigResult result, String prefix) {
        assertEquals(1, result.problems().size(), () -> result.problems().toString());
        assertTrue(result.problems().getFirst().contains(".yml: " + prefix), () -> result.problems().toString());
    }

    private static final class FakeCatalog implements ItemCatalog {

        private static final Map<String, Integer> STACK_SIZES = Map.of(
                "diamond", 64, "golden_apple", 64, "enchanted_golden_apple", 64, "netherite_sword", 1);
        private static final Set<String> BLOCKS = Set.of("crying_obsidian", "stone");
        private static final Set<String> ENCHANTMENTS = Set.of("sharpness", "fire_aspect");

        @Override
        public OptionalInt maxStackSize(NamespacedKey item) {
            Integer size = STACK_SIZES.get(item.getKey());
            return size == null ? OptionalInt.empty() : OptionalInt.of(size);
        }

        @Override
        public boolean hasBlock(NamespacedKey block) {
            return BLOCKS.contains(block.getKey());
        }

        @Override
        public boolean hasEnchantment(NamespacedKey enchantment) {
            return ENCHANTMENTS.contains(enchantment.getKey());
        }
    }
}
