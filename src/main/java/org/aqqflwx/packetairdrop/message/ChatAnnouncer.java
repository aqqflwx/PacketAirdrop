package org.aqqflwx.packetairdrop.message;

import lombok.RequiredArgsConstructor;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropListener;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

/** Tells the whole server about the important phases, and about all of them in debug mode. */
@RequiredArgsConstructor
public final class ChatAnnouncer implements AirdropListener {

    private final ForwardingAudience server;
    private final Supplier<Messages> currentMessages;

    /** Taken once per airdrop: a config reload affects only the next one. */
    private Messages messages;

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        if (messages == null) {
            messages = currentMessages.get();
        }
        Messages snapshot = messages;
        if (phase.isFinal()) {
            messages = null;
        }
        switch (phase) {
            case ANNOUNCED -> broadcast(snapshot, MessageKey.ANNOUNCED, airdrop);
            case SEALED -> broadcast(snapshot, MessageKey.SEALED, airdrop);
            case OPEN -> broadcast(snapshot, MessageKey.OPEN, airdrop);
            case FINISHED -> broadcast(snapshot, MessageKey.FINISHED, airdrop);
            case ABORTED -> broadcast(snapshot, MessageKey.ABORTED, airdrop);
            case RIFT -> debug(snapshot, MessageKey.DEBUG_RIFT, airdrop);
            case FALLING -> debug(snapshot, MessageKey.DEBUG_FALLING, airdrop);
            case HOVER -> debug(snapshot, MessageKey.DEBUG_HOVER, airdrop);
            case IMPACT -> debug(snapshot, MessageKey.DEBUG_IMPACT, airdrop);
            case BLOOM -> debug(snapshot, MessageKey.DEBUG_BLOOM, airdrop);
            case COLLAPSE -> debug(snapshot, MessageKey.DEBUG_COLLAPSE, airdrop);
        }
    }

    private void debug(Messages snapshot, MessageKey key, Airdrop airdrop) {
        if (snapshot.isDebug()) {
            broadcast(snapshot, key, airdrop);
        }
    }

    private void broadcast(Messages snapshot, MessageKey key, Airdrop airdrop) {
        AirdropPhase phase = airdrop.getPhase();
        TagResolver placeholders = TagResolver.resolver(
                snapshot.place(airdrop.getPosition()),
                Messages.number("count", airdrop.getLoot().size()),
                phase.isFinal() ? TagResolver.empty() : snapshot.time(airdrop.getDurations().ticks(phase)));
        for (Audience audience : server.audiences()) {
            snapshot.send(audience, key, placeholders);
        }
    }
}
