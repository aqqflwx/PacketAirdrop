package org.aqqflwx.packetairdrop.config;

import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.IntRange;
import org.aqqflwx.packetairdrop.loot.ItemCatalog;
import org.aqqflwx.packetairdrop.loot.LootEntry;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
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

    private final ConfigParser parser = new ConfigParser(new FakeCatalog(), BundledConfig.yaml());

    @Test
    void bundledConfigHasNoProblems() throws Exception {
        ConfigResult result = parser.load(new File("src/main/resources/config.yml"));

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

        assertThrows(InvalidConfigurationException.class, () -> parser.load(file.toFile()));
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
        ConfigResult result = parser.parse(new YamlConfiguration());

        assertEquals(PhaseDurations.ofSeconds(60, 120, 90), result.config().phases());
        assertTrue(result.config().loot().isEmpty());
        assertTrue(result.problems().contains("loot.entries: no usable entries, airdrops will not start"));
    }

    @ParameterizedTest
    @CsvSource({"1, 54", "7, 7"})
    void acceptsRollsWithinLimits(String min, String max) throws Exception {
        ConfigResult result = parse(min, max, "20", VALID_ENTRY);

        assertEquals(List.of(), result.problems());
        assertEquals(new IntRange(Integer.parseInt(min), Integer.parseInt(max)), result.config().loot().rolls());
    }

    @ParameterizedTest
    @CsvSource({"0, 5", "1, 55", "9, 5", "many, 5"})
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
    void missingMessagesSectionIsReportedOnce() {
        ConfigResult result = parser.parse(new YamlConfiguration());

        assertEquals(1, result.problems().stream().filter(problem -> problem.startsWith("messages")).count());
        assertFalse(result.config().messages().isDebug());
    }

    @ParameterizedTest
    @ValueSource(strings = {"5", "'§cкрасный'", "[a, b]", "~"})
    void badMessageFallsBackToDefault(String value) throws Exception {
        YamlConfiguration yaml = BundledConfig.yaml();
        YamlConfiguration broken = new YamlConfiguration();
        broken.loadFromString("value: " + value);
        yaml.set("messages.command.started", broken.get("value"));

        assertSingleProblem(parser.parse(yaml), "messages.command.started: ");
    }

    @Test
    void emptyMessageIsAllowed() {
        YamlConfiguration yaml = BundledConfig.yaml();
        yaml.set("messages.command.started", "");

        assertEquals(List.of(), parser.parse(yaml).problems());
    }

    @Test
    void readsDebug() {
        YamlConfiguration yaml = BundledConfig.yaml();
        yaml.set("debug", true);
        assertTrue(parser.parse(yaml).config().messages().isDebug());

        yaml.set("debug", "maybe");
        ConfigResult result = parser.parse(yaml);
        assertFalse(result.config().messages().isDebug());
        assertSingleProblem(result, "debug: ");
    }

    @Test
    void bundledConfigHasNoUnusedMessages() {
        Set<String> used = Arrays.stream(MessageKey.values()).map(MessageKey::path).collect(Collectors.toSet());
        ConfigurationSection messages = BundledConfig.yaml().getConfigurationSection("messages");

        assertEquals(used, messages.getKeys(true).stream()
                .filter(path -> !messages.isConfigurationSection(path)).collect(Collectors.toSet()));
    }

    private ConfigResult parse(String minRolls, String maxRolls, String sealed, String... entries)
            throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                phases: { announce: 10, sealed: %s, open: 30 }
                loot:
                  rolls: { min: %s, max: %s }
                  entries:
                    - %s
                """.formatted(sealed, minRolls, maxRolls, String.join("\n    - ", entries)));
        yaml.set("messages", BundledConfig.yaml().getConfigurationSection("messages"));
        return parser.parse(yaml);
    }

    private static void assertSingleProblem(ConfigResult result, String prefix) {
        assertEquals(1, result.problems().size(), () -> result.problems().toString());
        assertTrue(result.problems().getFirst().startsWith(prefix), () -> result.problems().toString());
    }

    private static final class FakeCatalog implements ItemCatalog {

        private static final Map<String, Integer> STACK_SIZES = Map.of(
                "diamond", 64, "golden_apple", 64, "enchanted_golden_apple", 64, "netherite_sword", 1);
        private static final Set<String> ENCHANTMENTS = Set.of("sharpness", "fire_aspect");

        @Override
        public OptionalInt maxStackSize(NamespacedKey item) {
            Integer size = STACK_SIZES.get(item.getKey());
            return size == null ? OptionalInt.empty() : OptionalInt.of(size);
        }

        @Override
        public boolean hasEnchantment(NamespacedKey enchantment) {
            return ENCHANTMENTS.contains(enchantment.getKey());
        }
    }
}
