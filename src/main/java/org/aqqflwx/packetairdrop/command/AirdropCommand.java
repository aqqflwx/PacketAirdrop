package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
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
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** /airdrop, /airdrop start here, /airdrop stop, /airdrop reload and the hidden /airdrop phase. */
@RequiredArgsConstructor
public final class AirdropCommand {

    private static final String USE = "packetairdrop.use";
    private static final String ADMIN = "packetairdrop.admin";
    private static final int FAILURE = 0;

    private final AirdropService airdrops;
    private final ConfigHolder config;

    public @NotNull LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("airdrop")
                .requires(source -> source.getSender().hasPermission(USE))
                .executes(this::showStatus)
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
            case ANNOUNCED, RIFT, FALLING, HOVER, IMPACT, SEALED, BLOOM -> succeed(context,
                    MessageKey.STATUS_BEFORE_OPEN, place, phase, messages.time(airdrop.ticksUntil(AirdropPhase.OPEN)));
            case OPEN -> succeed(context,
                    MessageKey.STATUS_OPEN, place, phase, messages.time(airdrop.ticksUntil(AirdropPhase.COLLAPSE)));
            case COLLAPSE, FINISHED, ABORTED -> succeed(context, MessageKey.STATUS_ENDING, place, phase);
        };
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
