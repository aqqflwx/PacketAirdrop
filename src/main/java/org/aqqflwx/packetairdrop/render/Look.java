package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;

/** What a display shows and how bright it is. Brightness is always explicit, or displays go dark inside blocks. */
record Look(@NotNull EntityType type, @NotNull @Unmodifiable List<EntityData<?>> data) {

    private static final int MAX_LIGHT = 15;
    /** Item display context "fixed", as in an item frame. */
    private static final byte FIXED = 8;

    static @NotNull Look glowing(@NotNull BlockData block) {
        return block(block, MAX_LIGHT, MAX_LIGHT);
    }

    static @NotNull Look block(@NotNull BlockData block, int blockLight, int skyLight) {
        return new Look(EntityTypes.BLOCK_DISPLAY, List.of(
                brightness(blockLight, skyLight),
                new EntityData<>(DisplayMetadata.BLOCK_STATE, EntityDataTypes.BLOCK_STATE,
                        SpigotConversionUtil.fromBukkitBlockData(block).getGlobalId())));
    }

    static @NotNull Look item(@NotNull ItemStack item) {
        return new Look(EntityTypes.ITEM_DISPLAY, List.of(
                brightness(MAX_LIGHT, MAX_LIGHT),
                new EntityData<>(DisplayMetadata.ITEM, EntityDataTypes.ITEMSTACK,
                        SpigotConversionUtil.fromBukkitItemStack(item)),
                new EntityData<>(DisplayMetadata.ITEM_CONTEXT, EntityDataTypes.BYTE, FIXED)));
    }

    private static EntityData<?> brightness(int blockLight, int skyLight) {
        return new EntityData<>(DisplayMetadata.BRIGHTNESS, EntityDataTypes.INT, blockLight << 4 | skyLight << 20);
    }
}
