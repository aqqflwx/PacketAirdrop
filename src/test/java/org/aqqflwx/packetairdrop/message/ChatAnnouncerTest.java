package org.aqqflwx.packetairdrop.message;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.aqqflwx.packetairdrop.config.BundledConfig;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.IntRange;
import org.aqqflwx.packetairdrop.loot.LootEntry;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.bukkit.NamespacedKey;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatAnnouncerTest {

    private static final LootTable LOOT = new LootTable(new IntRange(4, 4), List.of(
            new LootEntry(NamespacedKey.minecraft("diamond"), new IntRange(1, 1), 1, Rarity.RARE, Map.of())));

    private final List<Component> chat = new ArrayList<>();
    private final List<Component> console = new ArrayList<>();
    private final YamlConfiguration texts = BundledConfig.messages();

    private Messages messages = messages(false);
    private final AirdropService airdrops = new AirdropService(List.of(new ChatAnnouncer(
            () -> List.of(audience(Player.class, chat), audience(ConsoleCommandSender.class, console)),
            () -> messages)), Logger.getAnonymousLogger());

    @Test
    void playersSeeOnlyImportantPhases() {
        playToTheEnd();

        assertEquals(List.of(
                "🌏 Аирдроп ▶ Разлом откроется через 1 мин. Мир world, координаты: [10 64 -20]",
                "🌏 Аирдроп ▶ Капсула упала и начнёт раскрываться через 1 мин. 30 сек. Координаты: [10 64 -20]",
                "🌏 Аирдроп ▶ Капсула открыта! Предметов: 4, до закрытия 45 сек.",
                "🌏 Аирдроп ▶ Ивент завершён"), plain(chat));
    }

    @Test
    void consoleGetsTheSameTextWithReadablePrefix() {
        playToTheEnd();

        assertEquals(plain(chat).stream().map(line -> line.replace("🌏 Аирдроп ▶ ", "[Аирдроп] ")).toList(),
                plain(console));
    }

    @Test
    void debugReportsEveryPhase() {
        messages = messages(true);

        playToTheEnd();

        assertEquals(9, chat.size());
    }

    @Test
    void stopIsAnnounced() {
        start();
        airdrops.stop();

        assertEquals("🌏 Аирдроп ▶ Ивент остановлен", plain(chat).getLast());
    }

    @Test
    void emptyTemplateTurnsTheMessageOff() {
        texts.set("broadcast.announced", "");
        messages = messages(false);

        start();

        assertEquals(List.of(), chat);
    }

    @Test
    void newMessagesApplyOnlyToTheNextAirdrop() {
        start();
        texts.set("broadcast.aborted", "новый текст");
        messages = messages(false);

        airdrops.stop();
        assertEquals("🌏 Аирдроп ▶ Ивент остановлен", plain(chat).getLast());

        start();
        airdrops.stop();
        assertEquals("🌏 Аирдроп ▶ новый текст", plain(chat).getLast());
    }

    @Test
    void itemTextIsUprightUnlessTheTemplateSaysOtherwise() {
        assertEquals(TextDecoration.State.FALSE,
                messages.itemText(MessageKey.MENU_ECHO_NAME).decoration(TextDecoration.ITALIC));

        List<Component> description = messages.itemLines(MessageKey.MENU_DESCRIPTION);

        assertEquals(2, description.size());
        assertEquals(List.of(" — Внутри что-то едва слышно гудит.", "Разлом не говорит, что он принёс."), plain(description));
        texts.set("menu.description", "");
        assertEquals(List.of(), messages(false).itemLines(MessageKey.MENU_DESCRIPTION));
    }

    @Test
    void menuTitleUnderlinesWordsButNotTheSpaceBetweenThem() {
        Style black = Style.style(NamedTextColor.BLACK);
        Component expected = Component.textOfChildren(
                Component.text("⛓ | ", black),
                Component.text("Капсула", black.decorate(TextDecoration.UNDERLINED)),
                Component.text(" ", black),
                Component.text("разлома", black.decorate(TextDecoration.UNDERLINED)));

        assertEquals(flat(expected), flat(messages.text(MessageKey.MENU_TITLE)));
    }

    @Test
    void messageHasTheAgreedStyle() {
        start();

        Component expected = Component.textOfChildren(
                Component.text("🌏 ", TextColor.color(0xB388FF)),
                Component.text("Аирдроп", TextColor.color(0xB388FF), TextDecoration.UNDERLINED),
                Component.text(" ", TextColor.color(0xB388FF)),
                Component.text("▶ ", NamedTextColor.DARK_GRAY),
                Component.text("Разлом откроется через ", TextColor.color(0xECE9F5)),
                Component.text("1", TextColor.color(0xFFD54F)),
                Component.text(" мин. Мир world, координаты: ", TextColor.color(0xECE9F5)),
                Component.text("[", TextColor.color(0xFFD54F)),
                Component.text("10 64 -20", TextColor.color(0xFFD54F))
                        .clickEvent(ClickEvent.copyToClipboard("10 64 -20")),
                Component.text("]", TextColor.color(0xFFD54F)));
        assertEquals(flat(expected), flat(chat.getFirst()));
    }

    private void start() {
        airdrops.start(new AirdropPosition("world", 10, 64, -20), PhaseDurations.ofSeconds(60, 90, 45), LOOT, 42);
    }

    private void playToTheEnd() {
        start();
        while (airdrops.getCurrent() != null) {
            airdrops.tick();
        }
    }

    private Messages messages(boolean debug) {
        Map<MessageKey, String> templates = new EnumMap<>(MessageKey.class);
        for (MessageKey key : MessageKey.values()) {
            templates.put(key, texts.getString(key.path()));
        }
        return new Messages(templates, debug);
    }

    private static List<String> plain(List<Component> messages) {
        return messages.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
    }

    /** Resolves inherited style and joins equal neighbours, so that only what the player sees is compared. */
    private static List<String> flat(Component message) {
        List<Component> parts = new ArrayList<>();
        flatten(message, Component.empty().style(), parts);
        List<String> result = new ArrayList<>();
        Component previous = null;
        for (Component part : parts) {
            String text = PlainTextComponentSerializer.plainText().serialize(part);
            if (previous != null && previous.style().equals(part.style())) {
                result.set(result.size() - 1, result.getLast() + text);
            } else {
                result.add(MiniMessage.miniMessage().serialize(Component.text("*", part.style())) + " " + text);
            }
            previous = part;
        }
        return result;
    }

    private static void flatten(Component component, Style parent, List<Component> parts) {
        Style style = parent.merge(component.style());
        Component own = component.children(List.of()).style(style);
        if (!PlainTextComponentSerializer.plainText().serialize(own).isEmpty()) {
            parts.add(own);
        }
        component.children().forEach(child -> flatten(child, style, parts));
    }

    private static Audience audience(Class<? extends Audience> type, List<Component> received) {
        return (Audience) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (method.getName().equals("sendMessage")) {
                received.add((Component) args[0]);
                return null;
            }
            throw new UnsupportedOperationException(method.getName());
        });
    }
}
