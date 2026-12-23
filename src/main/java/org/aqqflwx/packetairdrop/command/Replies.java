package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.jetbrains.annotations.NotNull;

/** Answers to the one who runs a command, always in the latest texts. */
@RequiredArgsConstructor
public final class Replies {

    static final int FAILURE = 0;

    private final ConfigHolder config;

    @NotNull Messages messages() {
        return config.get().messages();
    }

    void send(@NotNull CommandContext<CommandSourceStack> context, @NotNull MessageKey key,
              @NotNull TagResolver... placeholders) {
        messages().send(context.getSource().getSender(), key, placeholders);
    }

    /** A line of a list whose header already has the prefix. */
    void sendLine(@NotNull CommandContext<CommandSourceStack> context, @NotNull MessageKey key,
                  @NotNull TagResolver... placeholders) {
        messages().sendLine(context.getSource().getSender(), key, placeholders);
    }

    int succeed(@NotNull CommandContext<CommandSourceStack> context, @NotNull MessageKey key,
                @NotNull TagResolver... placeholders) {
        send(context, key, placeholders);
        return Command.SINGLE_SUCCESS;
    }

    int fail(@NotNull CommandContext<CommandSourceStack> context, @NotNull MessageKey key,
             @NotNull TagResolver... placeholders) {
        send(context, key, placeholders);
        return FAILURE;
    }
}
