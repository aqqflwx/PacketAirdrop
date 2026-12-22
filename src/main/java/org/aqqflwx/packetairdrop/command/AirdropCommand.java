package org.aqqflwx.packetairdrop.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.aqqflwx.packetairdrop.config.ConfigHolder;
import org.aqqflwx.packetairdrop.config.ConfigResult;
import org.aqqflwx.packetairdrop.config.PluginConfig;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

/** /airdrop, /airdrop start here, /airdrop stop, /airdrop reload. */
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
                .build();
    }

    /** Brigadier does not run a branch whose requirement is not met, and the server does not send it to the client. */
    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.getSender().hasPermission(ADMIN));
    }

    private int showStatus(CommandContext<CommandSourceStack> context) {
        Airdrop airdrop = airdrops.getCurrent();
        if (airdrop == null) {
            return succeed(context, "Сейчас ивента нет");
        }
        AirdropPosition position = airdrop.getPosition();
        return succeed(context, "Мир " + position.world() + ", координаты " + position.x() + " " + position.y() + " "
                + position.z() + ". Фаза: " + nameOf(airdrop.getPhase()) + timeLeft(airdrop));
    }

    private int startHere(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            return fail(context, "Эту команду может выполнить только игрок: ивент запускается там, где он стоит");
        }
        Location location = player.getLocation();
        AirdropPosition position = new AirdropPosition(player.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
        PluginConfig snapshot = config.get();
        return switch (airdrops.start(position, snapshot.phases(), snapshot.loot(),
                ThreadLocalRandom.current().nextLong())) {
            case STARTED -> succeed(context, "Вы запустили ивент");
            case ALREADY_RUNNING -> fail(context, "Ивент уже идёт");
            case NO_LOOT -> fail(context, "Ивент не запущен: в config.yml нет ни одной годной записи лута");
        };
    }

    private int stop(CommandContext<CommandSourceStack> context) {
        return airdrops.stop()
                ? succeed(context, "Вы остановили ивент")
                : fail(context, "Останавливать нечего: ивента нет");
    }

    private int reload(CommandContext<CommandSourceStack> context) {
        ConfigResult result;
        try {
            result = config.load();
        } catch (IOException | InvalidConfigurationException e) {
            return fail(context, "config.yml не прочитан, работает прежний конфиг. " + e.getMessage());
        }
        String message = "Конфиг перечитан. Записей лута: " + result.config().loot().entries().size()
                + ", предупреждений: " + result.problems().size();
        if (!result.problems().isEmpty()) {
            message += " (подробности в консоли)";
        }
        if (airdrops.getCurrent() != null) {
            message += ". Идущий ивент закончится на старых настройках";
        }
        return succeed(context, message);
    }

    private static String timeLeft(Airdrop airdrop) {
        return switch (airdrop.getPhase()) {
            case ANNOUNCED, RIFT, FALLING, HOVER, IMPACT, SEALED, BLOOM ->
                    ". До открытия: " + formatTime(airdrop.ticksUntil(AirdropPhase.OPEN));
            case OPEN -> ". До закрытия: " + formatTime(airdrop.ticksUntil(AirdropPhase.COLLAPSE));
            case COLLAPSE, FINISHED, ABORTED -> "";
        };
    }

    /** Rounds up, so that the last second is shown as 1 and not as 0. */
    private static String formatTime(int ticks) {
        int seconds = Math.ceilDiv(ticks, PhaseDurations.TICKS_PER_SECOND);
        return seconds < 60 ? seconds + " с" : seconds / 60 + " мин " + seconds % 60 + " с";
    }

    private static String nameOf(AirdropPhase phase) {
        return switch (phase) {
            case ANNOUNCED -> "предвестник";
            case RIFT -> "разлом";
            case FALLING -> "падение";
            case HOVER -> "зависание";
            case IMPACT -> "удар";
            case SEALED -> "печать";
            case BLOOM -> "раскрытие";
            case OPEN -> "лут открыт";
            case COLLAPSE -> "схлопывание";
            case FINISHED -> "завершён";
            case ABORTED -> "остановлен";
        };
    }

    private static int succeed(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().getSender().sendMessage(Component.text(message, NamedTextColor.GREEN));
        return Command.SINGLE_SUCCESS;
    }

    private static int fail(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().getSender().sendMessage(Component.text(message, NamedTextColor.RED));
        return FAILURE;
    }
}
