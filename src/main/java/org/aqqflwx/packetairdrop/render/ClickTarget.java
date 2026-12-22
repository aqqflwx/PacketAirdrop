package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Invisible box around the open capsule: displays themselves cannot be clicked. */
@RequiredArgsConstructor
final class ClickTarget {

    private static final float WIDTH = 1.6f;
    /** Below the eyes of a standing player: whoever stands in the capsule can still use items and hit others. */
    private static final float HEIGHT = 1.5f;

    @Getter
    private final int entityId = SpigotReflectionUtil.generateEntityId();
    private final Optional<UUID> uuid = Optional.of(UUID.randomUUID());
    private final Vector3d anchor;

    @NotNull List<PacketWrapper<?>> spawn() {
        return List.of(
                new WrapperPlayServerSpawnEntity(entityId, uuid, EntityTypes.INTERACTION, anchor, 0, 0, 0, 0,
                        Optional.empty()),
                new WrapperPlayServerEntityMetadata(entityId, List.of(
                        new EntityData<>(DisplayMetadata.INTERACTION_WIDTH, EntityDataTypes.FLOAT, WIDTH),
                        new EntityData<>(DisplayMetadata.INTERACTION_HEIGHT, EntityDataTypes.FLOAT, HEIGHT),
                        new EntityData<>(DisplayMetadata.INTERACTION_RESPONSE, EntityDataTypes.BOOLEAN, true))));
    }
}
