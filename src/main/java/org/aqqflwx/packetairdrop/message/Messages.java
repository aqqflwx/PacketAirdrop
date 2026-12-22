package org.aqqflwx.packetairdrop.message;

import lombok.Getter;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Immutable set of MiniMessage templates. An empty template turns its message off. */
public final class Messages {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final Map<MessageKey, String> templates;
    /** Whether every phase is reported in chat, not only the important ones. */
    @Getter
    private final boolean debug;

    /** @throws IllegalArgumentException if a template is missing */
    public Messages(@NotNull Map<MessageKey, String> templates, boolean debug) {
        for (MessageKey key : MessageKey.values()) {
            if (templates.get(key) == null) {
                throw new IllegalArgumentException("No template for " + key);
            }
        }
        this.templates = new EnumMap<>(templates);
        this.debug = debug;
    }

    /** MiniMessage is lenient about unknown tags, but refuses legacy colour codes. */
    public static boolean isValid(@NotNull String template) {
        try {
            MINI_MESSAGE.deserialize(template);
            return true;
        } catch (ParsingException e) {
            return false;
        }
    }

    /** Players get the decorated prefix, everyone else the one that is readable in a console. */
    public void send(@NotNull Audience audience, @NotNull MessageKey key, @NotNull TagResolver... placeholders) {
        send(audience, templates.get(audience instanceof Player ? MessageKey.PREFIX : MessageKey.CONSOLE_PREFIX),
                key, placeholders);
    }

    /** For the lines of a list whose header already has the prefix. */
    public void sendLine(@NotNull Audience audience, @NotNull MessageKey key, @NotNull TagResolver... placeholders) {
        send(audience, "", key, placeholders);
    }

    private void send(Audience audience, String prefix, MessageKey key, TagResolver... placeholders) {
        String template = templates.get(key);
        if (!template.isEmpty()) {
            // Parsed as one string: the last colour of the prefix is the base colour of the message
            audience.sendMessage(MINI_MESSAGE.deserialize(prefix + template, placeholders));
        }
    }

    /** {@code <place>} from 1 to 10: a circled digit for players, a plain one for consoles that cannot show it. */
    public static @NotNull TagResolver place(@NotNull Audience audience, int place) {
        return Placeholder.unparsed("place", audience instanceof Player
                ? Character.toString('①' + place - 1) : place + ".");
    }

    /** Text without the prefix. */
    public @NotNull Component text(@NotNull MessageKey key) {
        return MINI_MESSAGE.deserialize(templates.get(key));
    }

    /** Text for an item: the client makes it italic unless told otherwise. */
    public @NotNull Component itemText(@NotNull MessageKey key) {
        return upright(templates.get(key));
    }

    /** Lore cannot hold line breaks, so each line of the template is a text of its own. None if it is empty. */
    public @NotNull @Unmodifiable List<Component> itemLines(@NotNull MessageKey key) {
        return templates.get(key).lines().map(Messages::upright).toList();
    }

    private static Component upright(String template) {
        return MINI_MESSAGE.deserialize(template).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** {@code <world>} and {@code <position>}, which copies the coordinates when clicked. */
    public @NotNull TagResolver place(@NotNull AirdropPosition position) {
        String coordinates = position.x() + " " + position.y() + " " + position.z();
        return TagResolver.resolver(
                Placeholder.unparsed("world", position.world()),
                Placeholder.component("position",
                        Component.text(coordinates).clickEvent(ClickEvent.copyToClipboard(coordinates))));
    }

    /** {@code <time>}, rounded up so that the last second is shown as 1 and not as 0. */
    public @NotNull TagResolver time(int ticks) {
        int total = Math.ceilDiv(ticks, PhaseDurations.TICKS_PER_SECOND);
        int minutes = total / 60;
        int seconds = total % 60;
        Component minutesPart = part(MessageKey.TIME_MINUTES, "minutes", minutes);
        Component secondsPart = part(MessageKey.TIME_SECONDS, "seconds", seconds);
        Component time;
        if (minutes == 0) {
            time = secondsPart;
        } else if (seconds == 0) {
            time = minutesPart;
        } else {
            time = Component.textOfChildren(minutesPart, Component.space(), secondsPart);
        }
        return Placeholder.component("time", time);
    }

    /** {@code <phase>}. */
    public @NotNull TagResolver phase(@NotNull AirdropPhase phase) {
        MessageKey key = switch (phase) {
            case ANNOUNCED -> MessageKey.PHASE_ANNOUNCED;
            case RIFT -> MessageKey.PHASE_RIFT;
            case FALLING -> MessageKey.PHASE_FALLING;
            case IMPACT -> MessageKey.PHASE_IMPACT;
            case SEALED -> MessageKey.PHASE_SEALED;
            case BLOOM -> MessageKey.PHASE_BLOOM;
            case OPEN -> MessageKey.PHASE_OPEN;
            case COLLAPSE -> MessageKey.PHASE_COLLAPSE;
            case FINISHED -> MessageKey.PHASE_FINISHED;
            case ABORTED -> MessageKey.PHASE_ABORTED;
        };
        return Placeholder.component("phase", MINI_MESSAGE.deserialize(templates.get(key)));
    }

    public static @NotNull TagResolver number(@NotNull String name, int value) {
        return Placeholder.unparsed(name, Integer.toString(value));
    }

    private Component part(MessageKey key, String name, int value) {
        return MINI_MESSAGE.deserialize(templates.get(key), number(name, value));
    }
}
