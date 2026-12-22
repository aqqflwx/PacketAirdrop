package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.scene.Piece;
import org.aqqflwx.packetairdrop.scene.SpinKeyframes;
import org.aqqflwx.packetairdrop.scene.Transform;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A display that exists only in packets. The id is the same for all viewers. */
@RequiredArgsConstructor
final class VirtualDisplay {

    private static final float YAW_STEP = 360f / 256;

    @Getter
    private final int entityId = SpigotReflectionUtil.generateEntityId();
    private final Optional<UUID> uuid = Optional.of(UUID.randomUUID());
    private final Vector3d anchor;
    /** The client multiplies it by 64 blocks and by its own entity distance setting. */
    private final float viewRange;

    /** Everything a new viewer needs to see the piece as it is right now and keep turning. */
    @NotNull List<PacketWrapper<?>> spawn(@NotNull Piece piece, @NotNull Look look) {
        float yaw = wireYaw(piece.yaw());
        List<EntityData<?>> data = new ArrayList<>(look.data());
        data.add(new EntityData<>(DisplayMetadata.TELEPORT_DURATION, EntityDataTypes.INT, SpinKeyframes.LEAD));
        data.add(new EntityData<>(DisplayMetadata.VIEW_RANGE, EntityDataTypes.FLOAT, viewRange));
        addTransform(data, piece.transform());
        List<PacketWrapper<?>> packets = new ArrayList<>(3);
        packets.add(new WrapperPlayServerSpawnEntity(entityId, uuid, look.type(), anchor, 0, yaw, yaw, 0,
                Optional.empty()));
        packets.add(new WrapperPlayServerEntityMetadata(entityId, data));
        if (piece.spin() != 0) {
            packets.add(turn(piece));
        }
        return packets;
    }

    @NotNull PacketWrapper<?> turn(@NotNull Piece piece) {
        return new WrapperPlayServerEntityRotation(entityId, wireYaw(piece.yawIn(SpinKeyframes.LEAD)), 0, false);
    }

    @NotNull PacketWrapper<?> move(@NotNull Piece piece) {
        List<EntityData<?>> data = new ArrayList<>();
        data.add(new EntityData<>(DisplayMetadata.INTERPOLATION_DELAY, EntityDataTypes.INT, 0));
        data.add(new EntityData<>(DisplayMetadata.TRANSFORM_DURATION, EntityDataTypes.INT, piece.ticksToTarget()));
        addTransform(data, piece.target());
        return new WrapperPlayServerEntityMetadata(entityId, data);
    }

    @NotNull PacketWrapper<?> restyle(@NotNull Look look) {
        return new WrapperPlayServerEntityMetadata(entityId, look.data());
    }

    /** PacketEvents rounds yaw down to 1/256 of a turn; aiming at the middle of a step hides float errors. */
    private static float wireYaw(float yaw) {
        return yaw + YAW_STEP / 2;
    }

    private static void addTransform(List<EntityData<?>> data, Transform transform) {
        Quaternionfc rotation = transform.rotation();
        data.add(new EntityData<>(DisplayMetadata.TRANSLATION, EntityDataTypes.VECTOR3F, vector(transform.translation())));
        data.add(new EntityData<>(DisplayMetadata.SCALE, EntityDataTypes.VECTOR3F, vector(transform.scale())));
        data.add(new EntityData<>(DisplayMetadata.LEFT_ROTATION, EntityDataTypes.QUATERNION,
                new Quaternion4f(rotation.x(), rotation.y(), rotation.z(), rotation.w())));
    }

    private static Vector3f vector(Vector3fc value) {
        return new Vector3f(value.x(), value.y(), value.z());
    }
}
