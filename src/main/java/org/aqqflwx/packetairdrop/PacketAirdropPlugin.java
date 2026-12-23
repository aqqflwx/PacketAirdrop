package org.aqqflwx.packetairdrop;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.aqqflwx.packetairdrop.claim.ClaimCooldown;
import org.aqqflwx.packetairdrop.claim.ClaimService;
import org.aqqflwx.packetairdrop.claim.LootMenus;
import org.aqqflwx.packetairdrop.command.AirdropCommand;
import org.aqqflwx.packetairdrop.command.PointCommand;
import org.aqqflwx.packetairdrop.command.Replies;
import org.aqqflwx.packetairdrop.command.StatsCommand;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.config.ConfigParser;
import org.aqqflwx.packetairdrop.config.PluginConfig;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.StartResult;
import org.aqqflwx.packetairdrop.history.AirdropHistory;
import org.aqqflwx.packetairdrop.location.AirdropLauncher;
import org.aqqflwx.packetairdrop.location.ChunkKeeper;
import org.aqqflwx.packetairdrop.location.LandingPoints;
import org.aqqflwx.packetairdrop.loot.BukkitItemCatalog;
import org.aqqflwx.packetairdrop.message.ChatAnnouncer;
import org.aqqflwx.packetairdrop.render.SceneRenderer;
import org.aqqflwx.packetairdrop.schedule.AutoStart;
import org.aqqflwx.packetairdrop.storage.PlayerStats;
import org.aqqflwx.packetairdrop.storage.Storage;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.sql.SQLException;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

public final class PacketAirdropPlugin extends JavaPlugin {

    private Storage storage;
    private AirdropService airdrops;
    private SceneRenderer renderer;
    private AirdropLauncher launcher;
    private AutoStart autoStart;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        File messagesFile = new File(getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            saveResource("messages.yml", false);
        }
        ConfigHolder config;
        LandingPoints points;
        try {
            config = new ConfigHolder(new ConfigParser(new BukkitItemCatalog(), readDefaultMessages()),
                    new File(getDataFolder(), "config.yml"), messagesFile, getLogger());
            points = new LandingPoints(new File(getDataFolder(), "points.yml"), getLogger());
            points.load();
            config.load();
            storage = Storage.open(config.get().storage(), getDataFolder().toPath(), getLogger());
        } catch (IOException | InvalidConfigurationException | SQLException e) {
            getLogger().severe("Cannot start, disabling the plugin: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        airdrops = new AirdropService(
                List.of(new ChatAnnouncer(getServer(), () -> config.get().messages())), getLogger());
        AirdropHistory history = new AirdropHistory(storage);
        ClaimService claims = new ClaimService(airdrops, new ClaimCooldown(getServer()::getCurrentTick),
                history, getLogger());
        LootMenus menus = new LootMenus(claims, () -> config.get().messages());
        getServer().getPluginManager().registerEvents(menus, this);
        renderer = new SceneRenderer(getServer(), getLogger(), () -> config.get().visual(),
                () -> config.get().messages().isDebug(), menus::open);
        renderer.register();
        airdrops.addListener(new ChunkKeeper(this));
        airdrops.addListener(renderer);
        airdrops.addListener(menus);
        airdrops.addListener(history);

        Function<AirdropPosition, StartResult> starter = position -> airdrops.start(position,
                config.get().phases(), config.get().loot(), ThreadLocalRandom.current().nextLong());
        launcher = new AirdropLauncher(getServer(), airdrops, starter, () -> config.get().location(), points);
        autoStart = new AutoStart(() -> config.get().schedule(), InstantSource.system(),
                () -> getServer().getOnlinePlayers().size(), launcher::launch, getLogger());
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1);

        Replies replies = new Replies(config);
        AirdropCommand command = AirdropCommand.builder()
                .airdrops(airdrops).launcher(launcher).starter(starter)
                .config(config).points(points)
                .stats(new StatsCommand(statsSource(), this::runOnMainThread, replies, getLogger()))
                .pointCommand(new PointCommand(points, replies))
                .replies(replies).logger(getLogger())
                .build();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register(command.build(), "Ивент «Аирдроп»"));

        printBanner(config.get());
    }

    private void printBanner(PluginConfig config) {
        StartupBanner.lines(getPluginMeta().getVersion(), getServer().getName() + " " + getServer().getMinecraftVersion(),
                config.storage().type(), config.loot().entries().size())
                .forEach(getServer().getConsoleSender()::sendMessage);
    }

    private StatsCommand.Source statsSource() {
        return new StatsCommand.Source() {
            @Override
            public @NotNull CompletableFuture<Optional<PlayerStats>> stats(@NotNull String playerName) {
                return storage.stats(playerName);
            }

            @Override
            public @NotNull CompletableFuture<List<PlayerStats>> top(int limit) {
                return storage.top(limit);
            }
        };
    }

    /** Answers that come after the plugin has been disabled are dropped: there is nobody to show them to. */
    private void runOnMainThread(Runnable task) {
        if (isEnabled()) {
            getServer().getScheduler().runTask(this, task);
        }
    }

    private void tick() {
        airdrops.tick();
        renderer.tick();
        autoStart.tick();
    }

    private YamlConfiguration readDefaultMessages() throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        try (Reader reader = getTextResource("messages.yml")) {
            yaml.load(reader);
        }
        return yaml;
    }

    @Override
    public void onDisable() {
        // Null if the plugin was disabled because of a broken config or database
        if (airdrops != null) {
            launcher.cancel();
            airdrops.stop();
            renderer.unregister();
        }
        // After the airdrop has ended, so that its end is saved too
        if (storage != null) {
            storage.close();
        }
    }
}
