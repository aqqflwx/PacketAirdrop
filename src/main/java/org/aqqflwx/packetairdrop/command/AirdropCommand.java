package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.config.ConfigResult;
import org.aqqflwx.packetairdrop.config.PluginConfig;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.aqqflwx.packetairdrop.storage.PlayerStats;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** /airdrop with its subcommands stats, top, start here, stop, reload and the hidden phase. */
@RequiredArgsConstructor
public final class AirdropCommand {

    private static final String USE = "packetairdrop.use";
    private static final String ADMIN = "packetairdrop.admin";
    private static final int FAILURE = 0;
    /** There are circled digits only for so many places in {@link Messages#place}. */
    private static final int TOP_SIZE = 10;

    /** Lets tests run without a database. */
    public interface StatsSource {

        @NotNull CompletableFuture<Optional<PlayerStats>> stats(@NotNull String playerName);

        @NotNull CompletableFuture<List<PlayerStats>> top(int limit);
    }

    private final AirdropService airdrops;
    private final ConfigHolder config;
    private final StatsSource stats;
    /** Database answers come on its own thread. */
    private final Executor mainThread;
    private final Logger logger;

    public @NotNull LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("airdrop")
                .requires(source -> source.getSender().hasPermission(USE))
                .executes(this::showStatus)
                .then(Commands.literal("stats")
                        .executes(this::showOwnStats)
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(this::suggestPlayers)
                                .executes(context -> showStats(context,
                                        StringArgumentType.getString(context, "player")))))
                .then(Commands.literal("top").executes(this::showTop))
                .then(admin("start").then(Commands.literal("here").executes(this::startHere)))
                .then(admin("stop").executes(this::stop))
                .then(admin("reload").executes(this::reload))
                .then(debugPhases())
                .build();
    }

    /** Hidden: exists only for administrators and only while debug is on. */
    @ApiStatus.Internal
    private LiteralArgumentBuilder<CommandSourceStack> debugPhases() {
        LiteralArgumentBuilder<CommandSourceStack> phases = Commands.literal("phase")
                .requires(source -> source.getSender().hasPermission(ADMIN) && config.get().messages().isDebug());
        for (AirdropPhase phase : AirdropPhase.values()) {
            if (!phase.isFinal()) {
                phases.then(Commands.literal(phase.name().toLowerCase(Locale.ROOT))
                        .executes(context -> showPhase(context, phase)));
            }
        }
        return phases;
    }

    private int showPhase(CommandContext<CommandSourceStack> context, AirdropPhase phase) {
        if (airdrops.getCurrent() == null && startHere(context) == FAILURE) {
            return FAILURE;
        }
        airdrops.jumpTo(phase);
        return succeed(context, MessageKey.PHASE_STARTED, config.get().messages().phase(phase));
    }

    /** Brigadier does not run a branch whose requirement is not met, and the server does not send it to the client. */
    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.getSender().hasPermission(ADMIN));
    }

    private int showStatus(CommandContext<CommandSourceStack> context) {
        Airdrop airdrop = airdrops.getCurrent();
        if (airdrop == null) {
            return succeed(context, MessageKey.STATUS_NONE);
        }
        Messages messages = config.get().messages();
        TagResolver place = messages.place(airdrop.getPosition());
        TagResolver phase = messages.phase(airdrop.getPhase());
        return switch (airdrop.getPhase()) {
            case ANNOUNCED, RIFT, FALLING, IMPACT, SEALED, BLOOM -> succeed(context,
                    MessageKey.STATUS_BEFORE_OPEN, place, phase, messages.time(airdrop.ticksUntil(AirdropPhase.OPEN)));
            case OPEN -> succeed(context,
                    MessageKey.STATUS_OPEN, place, phase, messages.time(airdrop.ticksUntil(AirdropPhase.COLLAPSE)));
            case COLLAPSE, FINISHED, ABORTED -> succeed(context, MessageKey.STATUS_ENDING, place, phase);
        };
    }

    private int showOwnStats(CommandContext<CommandSourceStack> context) {
        return context.getSource().getSender() instanceof Player player
                ? showStats(context, player.getName())
                : fail(context, MessageKey.STATS_WHO);
    }

    private int showStats(CommandContext<CommandSourceStack> context, String playerName) {
        answer(context, stats.stats(playerName), found -> found.ifPresentOrElse(
                player -> reply(context, MessageKey.STATS, describe(player)),
                () -> reply(context, MessageKey.STATS_NONE, Placeholder.unparsed("player", playerName))));
        return Command.SINGLE_SUCCESS;
    }

    private int showTop(CommandContext<CommandSourceStack> context) {
        answer(context, stats.top(TOP_SIZE), top -> {
            if (top.isEmpty()) {
                reply(context, MessageKey.TOP_NONE);
                return;
            }
            reply(context, MessageKey.TOP_HEADER);
            CommandSender sender = context.getSource().getSender();
            for (int place = 1; place <= top.size(); place++) {
                MessageKey line = switch (place) {
                    case 1 -> MessageKey.TOP_FIRST;
                    case 2 -> MessageKey.TOP_SECOND;
                    case 3 -> MessageKey.TOP_THIRD;
                    default -> MessageKey.TOP_LINE;
                };
                config.get().messages().sendLine(sender, line, Messages.place(sender, place), describe(top.get(place - 1)));
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    /** The reason goes to the log, the player only learns that there is no answer. */
    private <T> void answer(CommandContext<CommandSourceStack> context, CompletableFuture<T> future,
                            Consumer<T> onSuccess) {
        future.whenCompleteAsync((result, error) -> {
            if (error == null) {
                onSuccess.accept(result);
            } else {
                logger.log(Level.WARNING, "Cannot read statistics", error);
                reply(context, MessageKey.STORAGE_FAILED);
            }
        }, mainThread);
    }

    private static TagResolver describe(PlayerStats player) {
        return TagResolver.resolver(
                Placeholder.unparsed("player", player.playerName()),
                Messages.number("items", player.itemsClaimed()),
                Messages.number("legendary", player.legendaryCount()));
    }

    private CompletableFuture<Suggestions> suggestPlayers(CommandContext<CommandSourceStack> context,
                                                          SuggestionsBuilder builder) {
        String typed = builder.getRemainingLowerCase();
        context.getSource().getSender().getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed))
                .forEach(builder::suggest);
        return builder.buildFuture();
    }

    private int startHere(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            return fail(context, MessageKey.ONLY_PLAYER);
        }
        Location location = player.getLocation();
        AirdropPosition position = new AirdropPosition(player.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
        PluginConfig snapshot = config.get();
        return switch (airdrops.start(position, snapshot.phases(), snapshot.loot(),
                ThreadLocalRandom.current().nextLong())) {
            case STARTED -> succeed(context, MessageKey.STARTED);
            case ALREADY_RUNNING -> fail(context, MessageKey.ALREADY_RUNNING);
            case NO_LOOT -> fail(context, MessageKey.NO_LOOT);
        };
    }

    private int stop(CommandContext<CommandSourceStack> context) {
        return airdrops.stop()
                ? succeed(context, MessageKey.STOPPED)
                : fail(context, MessageKey.NOTHING_TO_STOP);
    }

    private int reload(CommandContext<CommandSourceStack> context) {
        ConfigResult result;
        try {
            result = config.load();
        } catch (IOException | InvalidConfigurationException e) {
            return fail(context, MessageKey.RELOAD_FAILED, Placeholder.unparsed("error", String.valueOf(e.getMessage())));
        }
        reply(context, MessageKey.RELOADED,
                Messages.number("entries", result.config().loot().entries().size()),
                Messages.number("problems", result.problems().size()));
        if (!result.problems().isEmpty()) {
            reply(context, MessageKey.RELOAD_PROBLEMS);
        }
        if (airdrops.getCurrent() != null) {
            reply(context, MessageKey.RELOAD_RUNNING);
        }
        return Command.SINGLE_SUCCESS;
    }

    private int succeed(CommandContext<CommandSourceStack> context, MessageKey key, TagResolver... placeholders) {
        reply(context, key, placeholders);
        return Command.SINGLE_SUCCESS;
    }

    private int fail(CommandContext<CommandSourceStack> context, MessageKey key, TagResolver... placeholders) {
        reply(context, key, placeholders);
        return FAILURE;
    }

    private void reply(CommandContext<CommandSourceStack> context, MessageKey key, TagResolver... placeholders) {
        config.get().messages().send(context.getSource().getSender(), key, placeholders);
    }
}
