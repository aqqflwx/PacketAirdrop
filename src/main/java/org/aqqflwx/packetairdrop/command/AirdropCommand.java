package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import lombok.Builder;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.config.ConfigResult;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.StartResult;
import org.aqqflwx.packetairdrop.location.AirdropLauncher;
import org.aqqflwx.packetairdrop.location.LandingPoints;
import org.aqqflwx.packetairdrop.location.LaunchResult;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/** /airdrop itself, its administrative subcommands and the hidden phase. */
@Builder
public final class AirdropCommand {

    private static final String USE = "packetairdrop.use";
    private static final String ADMIN = "packetairdrop.admin";

    private final @NotNull AirdropService airdrops;
    private final @NotNull AirdropLauncher launcher;
    private final @NotNull Function<AirdropPosition, StartResult> starter;
    private final @NotNull ConfigHolder config;
    private final @NotNull LandingPoints points;
    private final @NotNull StatsCommand stats;
    private final @NotNull PointCommand pointCommand;
    private final @NotNull Replies replies;
    private final @NotNull Logger logger;

    public @NotNull LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("airdrop")
                .requires(source -> source.getSender().hasPermission(USE))
                .executes(this::showStatus)
                .then(stats.stats())
                .then(stats.top())
                .then(admin(Commands.literal("start"))
                        .executes(this::start)
                        .then(Commands.literal("here").executes(this::startHere)))
                .then(admin(Commands.literal("stop")).executes(this::stop))
                .then(admin(Commands.literal("reload")).executes(this::reload))
                .then(admin(pointCommand.point()))
                .then(debugPhases())
                .build();
    }

    /** Brigadier does not run a branch whose requirement is not met, and the server does not send it to the client. */
    private static LiteralArgumentBuilder<CommandSourceStack> admin(LiteralArgumentBuilder<CommandSourceStack> branch) {
        return branch.requires(source -> source.getSender().hasPermission(ADMIN));
    }

    /** Hidden: exists only for administrators and only while debug is on. */
    @ApiStatus.Internal
    private LiteralArgumentBuilder<CommandSourceStack> debugPhases() {
        LiteralArgumentBuilder<CommandSourceStack> phases = Commands.literal("phase")
                .requires(source -> source.getSender().hasPermission(ADMIN) && replies.messages().isDebug());
        for (AirdropPhase phase : AirdropPhase.values()) {
            if (!phase.isFinal()) {
                phases.then(Commands.literal(phase.name().toLowerCase(Locale.ROOT))
                        .executes(context -> showPhase(context, phase)));
            }
        }
        return phases;
    }

    private int showPhase(CommandContext<CommandSourceStack> context, AirdropPhase phase) {
        if (airdrops.getCurrent() == null && startHere(context) == Replies.FAILURE) {
            return Replies.FAILURE;
        }
        airdrops.jumpTo(phase);
        return replies.succeed(context, MessageKey.PHASE_STARTED, replies.messages().phase(phase));
    }

    private int showStatus(CommandContext<CommandSourceStack> context) {
        Airdrop airdrop = airdrops.getCurrent();
        if (airdrop == null) {
            return replies.succeed(context, MessageKey.STATUS_NONE);
        }
        Messages messages = replies.messages();
        TagResolver place = messages.place(airdrop.getPosition());
        TagResolver phase = messages.phase(airdrop.getPhase());
        return switch (airdrop.getPhase()) {
            case ANNOUNCED, RIFT, FALLING, IMPACT, SEALED, BLOOM -> replies.succeed(context,
                    MessageKey.STATUS_BEFORE_OPEN, place, phase, messages.time(airdrop.ticksUntil(AirdropPhase.OPEN)));
            case OPEN -> replies.succeed(context,
                    MessageKey.STATUS_OPEN, place, phase, messages.time(airdrop.ticksUntil(AirdropPhase.COLLAPSE)));
            case COLLAPSE, FINISHED, ABORTED -> replies.succeed(context, MessageKey.STATUS_ENDING, place, phase);
        };
    }

    private int start(CommandContext<CommandSourceStack> context) {
        CompletableFuture<LaunchResult> launch = launcher.launch();
        if (!launch.isDone()) {
            replies.send(context, MessageKey.SEARCHING);
        }
        launch.whenComplete((result, error) -> {
            if (error != null) {
                logger.log(Level.SEVERE, "Cannot start an airdrop", error);
                replies.send(context, MessageKey.NO_PLACE);
                return;
            }
            switch (result) {
                case STARTED -> replies.send(context, MessageKey.STARTED);
                case ALREADY_RUNNING -> replies.send(context, MessageKey.ALREADY_RUNNING);
                case ALREADY_SEARCHING -> replies.send(context, MessageKey.ALREADY_SEARCHING);
                case NO_LOOT -> replies.send(context, MessageKey.NO_LOOT);
                case NO_WORLD -> replies.send(context, MessageKey.NO_WORLD);
                case NO_PLACE -> replies.send(context, MessageKey.NO_PLACE);
                case NO_POINTS -> replies.send(context, MessageKey.NO_POINTS);
                case CANCELLED -> {
                    // Whoever cancelled it has been told
                }
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    private int startHere(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            return replies.fail(context, MessageKey.ONLY_PLAYER);
        }
        return switch (starter.apply(positionOf(player))) {
            case STARTED -> replies.succeed(context, MessageKey.STARTED);
            case ALREADY_RUNNING -> replies.fail(context, MessageKey.ALREADY_RUNNING);
            case NO_LOOT -> replies.fail(context, MessageKey.NO_LOOT);
        };
    }

    static AirdropPosition positionOf(Player player) {
        Location location = player.getLocation();
        return new AirdropPosition(player.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    private int stop(CommandContext<CommandSourceStack> context) {
        if (airdrops.stop()) {
            return replies.succeed(context, MessageKey.STOPPED);
        }
        return launcher.cancel()
                ? replies.succeed(context, MessageKey.SEARCH_CANCELLED)
                : replies.fail(context, MessageKey.NOTHING_TO_STOP);
    }

    private int reload(CommandContext<CommandSourceStack> context) {
        ConfigResult result;
        try {
            points.load();
            result = config.load();
        } catch (IOException | InvalidConfigurationException e) {
            return replies.fail(context, MessageKey.RELOAD_FAILED,
                    Placeholder.unparsed("error", String.valueOf(e.getMessage())));
        }
        replies.send(context, MessageKey.RELOADED,
                Messages.number("entries", result.config().loot().entries().size()),
                Messages.number("problems", result.problems().size()));
        if (!result.problems().isEmpty()) {
            replies.send(context, MessageKey.RELOAD_PROBLEMS);
        }
        if (airdrops.getCurrent() != null) {
            replies.send(context, MessageKey.RELOAD_RUNNING);
        }
        return Command.SINGLE_SUCCESS;
    }
}
