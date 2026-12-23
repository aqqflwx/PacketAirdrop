package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.aqqflwx.packetairdrop.storage.PlayerStats;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** /airdrop stats and /airdrop top. */
@RequiredArgsConstructor
public final class StatsCommand {

    /** There are circled digits only for so many places in {@link Messages#place}. */
    private static final int TOP_SIZE = 10;

    /** Lets tests run without a database. */
    public interface Source {

        @NotNull CompletableFuture<Optional<PlayerStats>> stats(@NotNull String playerName);

        @NotNull CompletableFuture<List<PlayerStats>> top(int limit);
    }

    private final Source source;
    /** Database answers come on its own thread. */
    private final Executor mainThread;
    private final Replies replies;
    private final Logger logger;

    @NotNull LiteralArgumentBuilder<CommandSourceStack> stats() {
        return Commands.literal("stats")
                .executes(this::showOwnStats)
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(StatsCommand::suggestPlayers)
                        .executes(context -> showStats(context, StringArgumentType.getString(context, "player"))));
    }

    @NotNull LiteralArgumentBuilder<CommandSourceStack> top() {
        return Commands.literal("top").executes(this::showTop);
    }

    private int showOwnStats(CommandContext<CommandSourceStack> context) {
        return context.getSource().getSender() instanceof Player player
                ? showStats(context, player.getName())
                : replies.fail(context, MessageKey.STATS_WHO);
    }

    private int showStats(CommandContext<CommandSourceStack> context, String playerName) {
        answer(context, source.stats(playerName), found -> found.ifPresentOrElse(
                player -> replies.send(context, MessageKey.STATS, describe(player)),
                () -> replies.send(context, MessageKey.STATS_NONE, Placeholder.unparsed("player", playerName))));
        return Command.SINGLE_SUCCESS;
    }

    private int showTop(CommandContext<CommandSourceStack> context) {
        answer(context, source.top(TOP_SIZE), top -> {
            if (top.isEmpty()) {
                replies.send(context, MessageKey.TOP_NONE);
                return;
            }
            replies.send(context, MessageKey.TOP_HEADER);
            for (int place = 1; place <= top.size(); place++) {
                MessageKey line = switch (place) {
                    case 1 -> MessageKey.TOP_FIRST;
                    case 2 -> MessageKey.TOP_SECOND;
                    case 3 -> MessageKey.TOP_THIRD;
                    default -> MessageKey.TOP_LINE;
                };
                replies.sendLine(context, line, Messages.place(context.getSource().getSender(), place),
                        describe(top.get(place - 1)));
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
                replies.send(context, MessageKey.STORAGE_FAILED);
            }
        }, mainThread);
    }

    private static TagResolver describe(PlayerStats player) {
        return TagResolver.resolver(
                Placeholder.unparsed("player", player.playerName()),
                Messages.number("items", player.itemsClaimed()),
                Messages.number("legendary", player.legendaryCount()));
    }

    private static CompletableFuture<Suggestions> suggestPlayers(CommandContext<CommandSourceStack> context,
                                                                 SuggestionsBuilder builder) {
        String typed = builder.getRemainingLowerCase();
        context.getSource().getSender().getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed))
                .forEach(builder::suggest);
        return builder.buildFuture();
    }
}
