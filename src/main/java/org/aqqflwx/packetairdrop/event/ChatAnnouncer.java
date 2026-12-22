package org.aqqflwx.packetairdrop.event;

import lombok.RequiredArgsConstructor;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

/** Stands in for the scene until it is implemented: reports every phase in chat. */
@RequiredArgsConstructor
public final class ChatAnnouncer implements AirdropListener {

    private final Audience audience;

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        audience.sendMessage(Component.text("[Аирдроп] ", NamedTextColor.GOLD)
                .append(Component.text(describe(airdrop, phase), NamedTextColor.WHITE)));
    }

    private static String describe(Airdrop airdrop, AirdropPhase phase) {
        return switch (phase) {
            case ANNOUNCED -> {
                AirdropPosition position = airdrop.getPosition();
                yield "Разлом откроется через " + seconds(airdrop, phase) + " с: мир " + position.world() + ", "
                        + position.x() + " " + position.y() + " " + position.z();
            }
            case RIFT -> "Разлом открылся";
            case FALLING -> "Капсула падает";
            case HOVER -> "Капсула зависла над землёй";
            case IMPACT -> "Удар";
            case SEALED -> "Капсула запечатана, откроется через " + seconds(airdrop, phase) + " с";
            case BLOOM -> "Капсула раскрывается";
            case OPEN -> "Лут открыт на " + seconds(airdrop, phase) + " с, предметов: " + airdrop.getLoot().size();
            case COLLAPSE -> "Капсула схлопывается";
            case FINISHED -> "Ивент завершён";
            case ABORTED -> "Ивент остановлен";
        };
    }

    private static int seconds(Airdrop airdrop, AirdropPhase phase) {
        return airdrop.getDurations().ticks(phase) / PhaseDurations.TICKS_PER_SECOND;
    }
}
