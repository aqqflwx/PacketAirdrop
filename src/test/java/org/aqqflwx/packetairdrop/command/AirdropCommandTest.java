package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.aqqflwx.packetairdrop.config.BundledConfig;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.config.ConfigParser;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.StartResult;
import org.aqqflwx.packetairdrop.location.AirdropLauncher;
import org.aqqflwx.packetairdrop.location.LandingPoints;
import org.aqqflwx.packetairdrop.loot.ItemCatalog;
import org.aqqflwx.packetairdrop.storage.PlayerStats;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AirdropCommandTest {

    private static final String USE = "packetairdrop.use";
    private static final String ADMIN = "packetairdrop.admin";
    private static final String ENTRY = "{ item: DIAMOND, amount: 1, weight: 1, rarity: RARE }";
    private static final String BAD_ENTRY = "{ item: DIAMOND, amount: 1, weight: 0, rarity: RARE }";

    private final List<String> replies = new ArrayList<>();
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
    private final CommandSourceStack player = source(playerWith(USE));
    private final CommandSourceStack admin = source(playerWith(USE, ADMIN));
    private final CommandSourceStack console = source(consoleSender());

    private final CompletableFuture<Chunk> chunk = new CompletableFuture<>();
    private final World world = fake(World.class, (method, args) -> switch (method) {
        case "getName" -> "arena";
        case "getChunkAtAsync" -> chunk;
        default -> throw new UnsupportedOperationException(method);
    });
    private final Server server = fake(Server.class, (method, args) -> {
        if (method.equals("getWorld")) {
            return args[0].equals("arena") ? world : null;
        }
        throw new UnsupportedOperationException(method);
    });
    private final TestDatabase database = new TestDatabase();

    @TempDir
    private Path folder;
    private AirdropService airdrops;

    @BeforeEach
    void setUp() throws Exception {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        writeConfig(10, ENTRY);
        Path messagesFile = Files.copy(BundledConfig.MESSAGES.toPath(), folder.resolve("messages.yml"));
        ConfigHolder config = new ConfigHolder(new ConfigParser(new AnyItemCatalog(), BundledConfig.messages()),
                folder.resolve("config.yml").toFile(), messagesFile.toFile(), logger);
        config.load();
        airdrops = new AirdropService(List.of(), logger);
        LandingPoints points = new LandingPoints(folder.resolve("points.yml").toFile(), logger);
        Function<AirdropPosition, StartResult> starter = position -> airdrops.start(position,
                config.get().phases(), config.get().loot(), 42);
        Replies replies = new Replies(config);
        dispatcher.getRoot().addChild(AirdropCommand.builder()
                .airdrops(airdrops).starter(starter).config(config).points(points)
                .launcher(new AirdropLauncher(server, airdrops, starter, () -> config.get().location(), points))
                .stats(new StatsCommand(database, Runnable::run, replies, logger))
                .pointCommand(new PointCommand(points, replies))
                .replies(replies).logger(logger)
                .build().build());
    }

    @Test
    void adminSubcommandsAreVisibleOnlyToAdmins() {
        assertEquals(List.of("point", "reload", "start", "stats", "stop", "top"), visibleSubcommands(admin));
        assertEquals(List.of("point", "reload", "start", "stats", "stop", "top"), visibleSubcommands(console));
        assertEquals(List.of("stats", "top"), visibleSubcommands(player));
    }

    @ParameterizedTest
    @ValueSource(strings = {"airdrop start here", "airdrop stop", "airdrop reload"})
    void adminSubcommandsDoNotRunWithoutPermission(String command) throws Exception {
        run(admin, "airdrop start here");
        Airdrop airdrop = airdrops.getCurrent();
        replies.clear();

        assertThrows(CommandSyntaxException.class, () -> run(player, command));

        assertSame(airdrop, airdrops.getCurrent());
        assertEquals(List.of(), replies);
    }

    @Test
    void statusNeedsPermission() {
        assertThrows(CommandSyntaxException.class, () -> run(source(playerWith()), "airdrop"));
    }

    @Test
    void statusSaysWhenThereIsNoAirdrop() throws Exception {
        run(player, "airdrop");

        assertEquals(List.of("🌏 Аирдроп ▶ Сейчас ивента нет"), replies);
    }

    @Test
    void statusShowsPlacePhaseAndTime() throws Exception {
        run(admin, "airdrop start here");

        replies.clear();
        run(player, "airdrop");
        assertEquals(List.of("🌏 Аирдроп ▶ Мир arena, координаты: [-11 64 20]. Фаза: предвестник. До открытия 1 мин. 20 сек."), replies);

        tickUntil(AirdropPhase.OPEN);
        airdrops.tick();
        replies.clear();
        run(player, "airdrop");
        assertEquals(List.of("🌏 Аирдроп ▶ Мир arena, координаты: [-11 64 20]. Фаза: лут открыт. До закрытия 30 сек."), replies);

        tickUntil(AirdropPhase.COLLAPSE);
        replies.clear();
        run(player, "airdrop");
        assertEquals(List.of("🌏 Аирдроп ▶ Мир arena, координаты: [-11 64 20]. Фаза: схлопывание"), replies);
    }

    @Test
    void startHereUsesBlockWhereThePlayerStands() throws Exception {
        assertEquals(1, run(admin, "airdrop start here"));

        assertEquals(new AirdropPosition("arena", -11, 64, 20), airdrops.getCurrent().getPosition());
    }

    @Test
    void secondStartIsRefused() throws Exception {
        run(admin, "airdrop start here");
        replies.clear();

        assertEquals(0, run(admin, "airdrop start here"));

        assertEquals(List.of("🌏 Аирдроп ▶ Ивент уже идёт"), replies);
    }

    @Test
    void consoleCannotStartHere() throws Exception {
        assertEquals(0, run(console, "airdrop start here"));

        assertNull(airdrops.getCurrent());
        assertEquals(List.of("[Аирдроп] Эту команду может выполнить только игрок: важно место, где он стоит"),
                replies);
    }

    @Test
    void consoleCanRunEverythingElse() throws Exception {
        run(admin, "airdrop start here");

        assertEquals(1, run(console, "airdrop"));
        assertEquals(1, run(console, "airdrop reload"));
        assertEquals(1, run(console, "airdrop stop"));

        assertNull(airdrops.getCurrent());
        assertEquals(0, run(console, "airdrop stop"));
    }

    @Test
    void reloadReportsCountsAndAffectsOnlyTheNextAirdrop() throws Exception {
        run(admin, "airdrop start here");
        Airdrop running = airdrops.getCurrent();
        writeConfig(25, ENTRY, ENTRY, BAD_ENTRY);
        replies.clear();

        assertEquals(1, run(admin, "airdrop reload"));

        assertEquals(List.of(
                "🌏 Аирдроп ▶ Настройки перечитаны. Записей лута: 2, предупреждений: 1",
                "🌏 Аирдроп ▶ Что не так в файлах, написано в консоли",
                "🌏 Аирдроп ▶ Идущий ивент закончится на старых настройках"), replies);
        assertSame(running, airdrops.getCurrent());
        assertEquals(200, running.getDurations().ticks(AirdropPhase.ANNOUNCED));

        run(admin, "airdrop stop");
        run(admin, "airdrop start here");
        assertEquals(500, airdrops.getCurrent().getDurations().ticks(AirdropPhase.ANNOUNCED));
    }

    @Test
    void brokenYamlKeepsTheOldConfigAndIsShownToTheSender() throws Exception {
        Files.writeString(folder.resolve("config.yml"), "phases: { announce: 25\nloot:");

        assertEquals(0, run(admin, "airdrop reload"));

        assertEquals(1, replies.size());
        assertTrue(replies.getFirst().startsWith("🌏 Аирдроп ▶ Файл не прочитан, работают прежние настройки. config.yml: "));
        assertTrue(replies.getFirst().contains("line 2"), replies::getFirst);
        run(admin, "airdrop start here");
        assertEquals(200, airdrops.getCurrent().getDurations().ticks(AirdropPhase.ANNOUNCED));
    }

    @Test
    void emptyMessageSendsNothingButTheCommandStillWorks() throws Exception {
        Path file = folder.resolve("messages.yml");
        Files.writeString(file, Files.readString(file).replace("'Вы запустили ивент'", "''"));
        run(admin, "airdrop reload");
        replies.clear();

        assertEquals(1, run(admin, "airdrop start here"));

        assertNotNull(airdrops.getCurrent());
        assertEquals(List.of(), replies);
    }

    @Test
    void showsOwnStatsAndStatsOfAnotherPlayer() throws Exception {
        database.players.add(new PlayerStats(UUID.randomUUID(), "Steve", 12, 3));

        run(player, "airdrop stats");
        run(player, "airdrop stats Alex");
        run(console, "airdrop stats Steve");

        assertEquals(List.of(
                "🌏 Аирдроп ▶ Статистика Steve: предметов 12, из них легендарных 3",
                "🌏 Аирдроп ▶ Игрок Alex ещё ничего не забирал",
                "[Аирдроп] Статистика Steve: предметов 12, из них легендарных 3"), replies);
    }

    @Test
    void consoleMustNameThePlayer() throws Exception {
        assertEquals(0, run(console, "airdrop stats"));

        assertEquals(List.of("[Аирдроп] Укажите игрока: /airdrop stats [игрок]"), replies);
    }

    @Test
    void showsTop() throws Exception {
        run(player, "airdrop top");
        database.players.add(new PlayerStats(UUID.randomUUID(), "Steve", 12, 3));
        database.players.add(new PlayerStats(UUID.randomUUID(), "Alex", 7, 0));
        run(player, "airdrop top");
        run(console, "airdrop top");

        assertEquals(List.of(
                "🌏 Аирдроп ▶ Пока никто ничего не забирал",
                "🌏 Аирдроп ▶ Лучшие охотники за капсулами",
                "   ① Steve — предметов: 12 • легендарных: 3",
                "   ② Alex — предметов: 7 • легендарных: 0",
                "[Аирдроп] Лучшие охотники за капсулами",
                "   1. Steve — предметов: 12 • легендарных: 3",
                "   2. Alex — предметов: 7 • легендарных: 0"), replies);
    }

    @Test
    void topShowsAllTenCircledDigits() throws Exception {
        for (int i = 0; i < 10; i++) {
            database.players.add(new PlayerStats(UUID.randomUUID(), "P", 1, 0));
        }

        run(player, "airdrop top");

        assertEquals("①②③④⑤⑥⑦⑧⑨⑩",
                replies.stream().skip(1).map(line -> line.strip().substring(0, 1)).collect(Collectors.joining()));
    }

    @Test
    void databaseFailureIsReportedToThePlayer() throws Exception {
        database.failure = new IllegalStateException("test");

        run(player, "airdrop stats");
        run(player, "airdrop top");

        assertEquals(List.of("🌏 Аирдроп ▶ База данных не отвечает, попробуйте позже",
                "🌏 Аирдроп ▶ База данных не отвечает, попробуйте позже"), replies);
    }

    @Test
    void startUsesAPointOnceItsChunkIsLoaded() throws Exception {
        run(console, "airdrop start");
        run(admin, "airdrop point add Spawn");
        run(console, "airdrop start");
        assertNull(airdrops.getCurrent());
        run(console, "airdrop start");

        chunk.complete(null);

        assertEquals(new AirdropPosition("arena", -11, 64, 20), airdrops.getCurrent().getPosition());
        assertEquals(List.of(
                "[Аирдроп] Точек пока нет. Встаньте в нужное место и введите /airdrop point add [имя]",
                "🌏 Аирдроп ▶ Точка Spawn добавлена. Мир arena, координаты: [-11 64 20]",
                "[Аирдроп] Ищу подходящее место…",
                "[Аирдроп] Место уже ищется, подождите немного",
                "[Аирдроп] Вы запустили ивент"), replies);
    }

    @Test
    void stopCancelsTheSearch() throws Exception {
        run(admin, "airdrop point add spawn");
        run(console, "airdrop start");
        replies.clear();

        assertEquals(1, run(console, "airdrop stop"));
        chunk.complete(null);

        assertNull(airdrops.getCurrent());
        assertEquals(List.of("[Аирдроп] Поиск места отменён"), replies);
    }

    @Test
    void managesPoints() throws Exception {
        assertEquals(0, run(console, "airdrop point add spawn"));
        assertEquals(1, run(admin, "airdrop point add spawn"));
        assertEquals(0, run(admin, "airdrop point add SPAWN"));
        assertEquals(0, run(admin, "airdrop point add a.b"));
        replies.clear();

        run(admin, "airdrop point list");
        assertEquals(1, run(console, "airdrop point remove spawn"));
        assertEquals(0, run(console, "airdrop point remove spawn"));

        assertEquals(List.of(
                "🌏 Аирдроп ▶ Точки падения, всего 1:",
                "   • spawn — arena, [-11 64 20]",
                "[Аирдроп] Точка spawn удалена",
                "[Аирдроп] Точки spawn нет"), replies);
        assertThrows(CommandSyntaxException.class, () -> run(player, "airdrop point list"));
    }

    @Test
    void phaseCommandIsHiddenWithoutDebug() {
        assertThrows(CommandSyntaxException.class, () -> run(admin, "airdrop phase impact"));
    }

    @Test
    void phaseCommandStartsAnyPhaseInDebug() throws Exception {
        Path file = folder.resolve("config.yml");
        Files.writeString(file, Files.readString(file) + "debug: true\n");
        run(admin, "airdrop reload");

        assertEquals(0, run(console, "airdrop phase impact"));
        assertNull(airdrops.getCurrent());

        assertEquals(1, run(admin, "airdrop phase impact"));
        Airdrop airdrop = airdrops.getCurrent();
        assertEquals(AirdropPhase.IMPACT, airdrop.getPhase());

        assertEquals(1, run(console, "airdrop phase rift"));
        assertSame(airdrop, airdrops.getCurrent());
        assertEquals(AirdropPhase.RIFT, airdrop.getPhase());
        assertThrows(CommandSyntaxException.class, () -> run(player, "airdrop phase rift"));
        assertThrows(CommandSyntaxException.class, () -> run(admin, "airdrop phase finished"));
    }

    @Test
    void startIsRefusedWithoutUsableLoot() throws Exception {
        writeConfig(10, BAD_ENTRY);
        run(admin, "airdrop reload");

        assertEquals(0, run(admin, "airdrop start here"));

        assertNull(airdrops.getCurrent());
    }

    private int run(CommandSourceStack source, String command) throws CommandSyntaxException {
        return dispatcher.execute(command, source);
    }

    /** Filters the tree the way the server does before sending it to a client, which builds suggestions from it. */
    private List<String> visibleSubcommands(CommandSourceStack source) {
        return dispatcher.getRoot().getChild("airdrop").getChildren().stream()
                .filter(node -> node.canUse(source)).map(CommandNode::getName).sorted().toList();
    }

    private void tickUntil(AirdropPhase phase) {
        while (airdrops.getCurrent().getPhase() != phase) {
            airdrops.tick();
            assertNotNull(airdrops.getCurrent(), () -> phase + " was never reached");
        }
    }

    private void writeConfig(int announce, String... entries) throws IOException {
        Files.writeString(folder.resolve("config.yml"), """
                phases: { announce: %d, sealed: 60, open: 30 }
                visual: { view-distance: 96, height: 45, ground-wave: true, shard-block: STONE }
                loot:
                  rolls: { min: 1, max: 1 }
                  entries:
                    - %s
                storage: { type: sqlite }
                location: { mode: points }
                schedule: { enabled: false }
                """.formatted(announce, String.join("\n    - ", entries)));
    }

    private CommandSourceStack source(CommandSender sender) {
        return fake(CommandSourceStack.class, (method, args) -> switch (method) {
            case "getSender" -> sender;
            case "getExecutor" -> sender instanceof Player ? sender : null;
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private Player playerWith(String... permissions) {
        return fake(Player.class, (method, args) -> switch (method) {
            case "hasPermission" -> Set.of(permissions).contains((String) args[0]);
            case "getWorld" -> world;
            case "getName" -> "Steve";
            case "getLocation" -> new Location(world, -10.5, 64.0, 20.5);
            case "sendMessage" -> reply(args);
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private ConsoleCommandSender consoleSender() {
        return fake(ConsoleCommandSender.class, (method, args) -> switch (method) {
            case "hasPermission" -> true;
            case "sendMessage" -> reply(args);
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private Object reply(Object[] args) {
        replies.add(PlainTextComponentSerializer.plainText().serialize((Component) args[0]));
        return null;
    }

    private static <T> T fake(Class<T> type, Answers answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> answers.answer(method.getName(), args)));
    }

    private interface Answers {
        Object answer(String method, Object[] args);
    }

    private static final class TestDatabase implements StatsCommand.Source {

        private final List<PlayerStats> players = new ArrayList<>();
        private RuntimeException failure;

        @Override
        public CompletableFuture<Optional<PlayerStats>> stats(String playerName) {
            return failure != null ? CompletableFuture.failedFuture(failure) : CompletableFuture.completedFuture(
                    players.stream().filter(player -> player.playerName().equals(playerName)).findFirst());
        }

        @Override
        public CompletableFuture<List<PlayerStats>> top(int limit) {
            return failure != null ? CompletableFuture.failedFuture(failure)
                    : CompletableFuture.completedFuture(List.copyOf(players));
        }
    }

    private static final class AnyItemCatalog implements ItemCatalog {

        @Override
        public OptionalInt maxStackSize(NamespacedKey item) {
            return OptionalInt.of(64);
        }

        @Override
        public boolean hasBlock(NamespacedKey block) {
            return true;
        }

        @Override
        public boolean hasEnchantment(NamespacedKey enchantment) {
            return true;
        }
    }
}
