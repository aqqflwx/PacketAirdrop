package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.location.LandingPoints;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;

/** /airdrop point add, remove and list. */
@RequiredArgsConstructor
public final class PointCommand {

    private final LandingPoints points;
    private final Replies replies;

    @NotNull LiteralArgumentBuilder<CommandSourceStack> point() {
        return Commands.literal("point")
                .then(Commands.literal("add").then(name().executes(this::add)))
                .then(Commands.literal("remove").then(name()
                        .suggests((context, builder) -> {
                            points.all().keySet().stream()
                                    .filter(name -> name.startsWith(builder.getRemainingLowerCase()))
                                    .forEach(builder::suggest);
                            return builder.buildFuture();
                        })
                        .executes(this::remove)))
                .then(Commands.literal("list").executes(this::list));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> name() {
        return Commands.argument("name", StringArgumentType.word());
    }

    private int add(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            return replies.fail(context, MessageKey.ONLY_PLAYER);
        }
        String name = StringArgumentType.getString(context, "name");
        if (!LandingPoints.isValidName(name)) {
            return replies.fail(context, MessageKey.POINT_BAD_NAME);
        }
        AirdropPosition position = AirdropCommand.positionOf(player);
        try {
            return points.add(name, position)
                    ? replies.succeed(context, MessageKey.POINT_ADDED, tag(name), replies.messages().place(position))
                    : replies.fail(context, MessageKey.POINT_EXISTS, tag(name));
        } catch (IOException | InvalidConfigurationException e) {
            return fail(context, e);
        }
    }

    private int remove(CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "name");
        try {
            return LandingPoints.isValidName(name) && points.remove(name)
                    ? replies.succeed(context, MessageKey.POINT_REMOVED, tag(name))
                    : replies.fail(context, MessageKey.POINT_UNKNOWN, tag(name));
        } catch (IOException | InvalidConfigurationException e) {
            return fail(context, e);
        }
    }

    private int list(CommandContext<CommandSourceStack> context) {
        if (points.all().isEmpty()) {
            return replies.succeed(context, MessageKey.NO_POINTS);
        }
        replies.send(context, MessageKey.POINT_LIST_HEADER, Messages.number("count", points.all().size()));
        points.all().forEach((name, position) ->
                replies.sendLine(context, MessageKey.POINT_LIST_LINE, tag(name), replies.messages().place(position)));
        return Command.SINGLE_SUCCESS;
    }

    private int fail(CommandContext<CommandSourceStack> context, Exception e) {
        return replies.fail(context, MessageKey.POINT_FAILED,
                Placeholder.unparsed("error", String.valueOf(e.getMessage())));
    }

    private static TagResolver tag(String name) {
        return Placeholder.unparsed("name", name);
    }
}
