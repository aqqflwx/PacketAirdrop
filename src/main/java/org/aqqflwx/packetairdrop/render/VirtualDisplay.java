package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import lombok.Getter;
import org.aqqflwx.packetairdrop.scene.Piece;
import org.aqqflwx.packetairdrop.scene.SpinKeyframes;
import org.aqqflwx.packetairdrop.scene.Transform;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A block display that exists only in packets. The id is the same for all viewers. */
final class VirtualDisplay {

    /** Block and sky light 15: the scene looks the same at night and in shade. */
    private static final int FULL_BRIGHT = 15 << 4 | 15 << 20;
    /** The client multiplies this by 64 blocks and by its entity distance setting: 96 blocks even at 50%. */
    private static final float VIEW_RANGE = 3;
    private static final float YAW_STEP = 360f / 256;

    @Getter
    private final int entityId = SpigotReflectionUtil.generateEntityId();
    private final Optional<UUID> uuid = Optional.of(UUID.randomUUID());
    private final Vector3d anchor;
    private final int blockState;

    /** The transform that viewers have been told to move to. */
    private Transform target;

    VirtualDisplay(Vector3d anchor, int blockState, Transform target) {
        this.anchor = anchor;
        this.blockState = blockState;
        this.target = target;
    }

    /** Everything a new viewer needs to see the piece as it is right now and keep turning. */
    @NotNull List<PacketWrapper<?>> spawn(@NotNull Piece piece) {
        float yaw = wireYaw(piece.yaw());
        Transform transform = piece.transform();
        return List.of(
                new WrapperPlayServerSpawnEntity(entityId, uuid, EntityTypes.BLOCK_DISPLAY, anchor,
                        0, yaw, yaw, 0, Optional.empty()),
                new WrapperPlayServerEntityMetadata(entityId, List.of(
                        new EntityData<>(DisplayMetadata.TELEPORT_DURATION, EntityDataTypes.INT, SpinKeyframes.LEAD),
                        translation(transform), scale(transform), rotation(transform),
                        new EntityData<>(DisplayMetadata.BRIGHTNESS, EntityDataTypes.INT, FULL_BRIGHT),
                        new EntityData<>(DisplayMetadata.VIEW_RANGE, EntityDataTypes.FLOAT, VIEW_RANGE),
                        new EntityData<>(DisplayMetadata.BLOCK_STATE, EntityDataTypes.BLOCK_STATE, blockState))),
                turn(piece));
    }

    @NotNull PacketWrapper<?> turn(@NotNull Piece piece) {
        return new WrapperPlayServerEntityRotation(entityId, wireYaw(piece.yawIn(SpinKeyframes.LEAD)), 0, false);
    }

    /** Whether the piece has started to move somewhere viewers do not know about yet. */
    boolean needsTransform(@NotNull Piece piece) {
        return !piece.target().equals(target);
    }

    @NotNull PacketWrapper<?> transform(@NotNull Piece piece) {
        target = piece.target();
        return new WrapperPlayServerEntityMetadata(entityId, List.of(
                new EntityData<>(DisplayMetadata.INTERPOLATION_DELAY, EntityDataTypes.INT, 0),
                new EntityData<>(DisplayMetadata.TRANSFORM_DURATION, EntityDataTypes.INT, piece.ticksToTarget()),
                translation(target), scale(target), rotation(target)));
    }

    /** PacketEvents rounds yaw down to 1/256 of a turn; aiming at the middle of a step hides float errors. */
    private static float wireYaw(float yaw) {
        return yaw + YAW_STEP / 2;
    }

    private static EntityData<?> translation(Transform transform) {
        return new EntityData<>(DisplayMetadata.TRANSLATION, EntityDataTypes.VECTOR3F, vector(transform.translation()));
    }

    private static EntityData<?> scale(Transform transform) {
        return new EntityData<>(DisplayMetadata.SCALE, EntityDataTypes.VECTOR3F, vector(transform.scale()));
    }

    private static EntityData<?> rotation(Transform transform) {
        Quaternionfc value = transform.rotation();
        return new EntityData<>(DisplayMetadata.LEFT_ROTATION, EntityDataTypes.QUATERNION,
                new Quaternion4f(value.x(), value.y(), value.z(), value.w()));
    }

    private static Vector3f vector(Vector3fc value) {
        return new Vector3f(value.x(), value.y(), value.z());
    }
}
