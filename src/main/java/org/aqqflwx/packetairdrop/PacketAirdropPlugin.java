package org.aqqflwx.packetairdrop;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.aqqflwx.packetairdrop.claim.ClaimCooldown;
import org.aqqflwx.packetairdrop.claim.ClaimService;
import org.aqqflwx.packetairdrop.claim.LootMenus;
import org.aqqflwx.packetairdrop.command.AirdropCommand;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.config.ConfigParser;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.loot.BukkitItemCatalog;
import org.aqqflwx.packetairdrop.message.ChatAnnouncer;
import org.aqqflwx.packetairdrop.render.SceneRenderer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.util.List;

public final class PacketAirdropPlugin extends JavaPlugin {

    private AirdropService airdrops;
    private SceneRenderer renderer;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        File messagesFile = new File(getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            saveResource("messages.yml", false);
        }
        ConfigHolder config;
        try {
            config = new ConfigHolder(new ConfigParser(new BukkitItemCatalog(), readDefaultMessages()),
                    new File(getDataFolder(), "config.yml"), messagesFile, getLogger());
            config.load();
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Cannot read the settings, disabling the plugin: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        airdrops = new AirdropService(
                List.of(new ChatAnnouncer(getServer(), () -> config.get().messages())), getLogger());
        ClaimService claims = new ClaimService(airdrops, new ClaimCooldown(getServer()::getCurrentTick),
                (airdrop, lootIndex, receiver) -> {
                }, getLogger());
        LootMenus menus = new LootMenus(claims, () -> config.get().messages());
        getServer().getPluginManager().registerEvents(menus, this);
        renderer = new SceneRenderer(getServer(), getLogger(), () -> config.get().visual(),
                () -> config.get().messages().isDebug(), menus::open);
        renderer.register();
        airdrops.addListener(renderer);
        airdrops.addListener(menus);
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1);

        AirdropCommand command = new AirdropCommand(airdrops, config);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register(command.build(), "Ивент «Аирдроп»"));
    }

    private void tick() {
        airdrops.tick();
        renderer.tick();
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
        // Null if the plugin was disabled because of a broken config
        if (airdrops != null) {
            airdrops.stop();
            renderer.unregister();
        }
    }
}
