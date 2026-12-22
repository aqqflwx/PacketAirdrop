package org.aqqflwx.packetairdrop;

import org.aqqflwx.packetairdrop.config.ConfigParser;
import org.aqqflwx.packetairdrop.config.ConfigResult;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.ChatAnnouncer;
import org.aqqflwx.packetairdrop.loot.BukkitItemCatalog;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.List;

public final class PacketAirdropPlugin extends JavaPlugin {

    private AirdropService airdrops;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ConfigResult result;
        try {
            result = new ConfigParser(new BukkitItemCatalog()).load(new File(getDataFolder(), "config.yml"));
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Cannot read config.yml, disabling the plugin: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        result.problems().forEach(problem -> getLogger().warning("config.yml: " + problem));
        getLogger().info("Loaded " + result.config().loot().entries().size() + " loot entries");

        airdrops = new AirdropService(List.of(new ChatAnnouncer(getServer())), getLogger());
        getServer().getScheduler().runTaskTimer(this, airdrops::tick, 1, 1);
    }

    @Override
    public void onDisable() {
        // Null if the plugin was disabled because of a broken config
        if (airdrops != null) {
            airdrops.stop();
        }
    }
}
