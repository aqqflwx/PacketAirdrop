package org.aqqflwx.packetairdrop.claim;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.loot.LootItems;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

@RequiredArgsConstructor
final class PlayerReceiver implements Receiver {

    private static final double REACH = 6;

    private final Player player;

    @Override
    public @NotNull UUID id() {
        return player.getUniqueId();
    }

    @Override
    public @NotNull String name() {
        return player.getName();
    }

    @Override
    public boolean canReach(@NotNull AirdropPosition position) {
        Location location = player.getLocation();
        double x = location.getX() - (position.x() + 0.5);
        double y = location.getY() - position.y();
        double z = location.getZ() - (position.z() + 0.5);
        return player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR
                && player.getWorld().getName().equals(position.world())
                && x * x + y * y + z * z <= REACH * REACH;
    }

    @Override
    public boolean hasSpaceFor(@NotNull RolledLoot loot) {
        ItemStack item = LootItems.create(loot);
        PlayerInventory inventory = player.getInventory();
        int stackSize = Math.min(item.getMaxStackSize(), inventory.getMaxStackSize());
        int space = 0;
        for (ItemStack present : inventory.getStorageContents()) {
            if (present == null || present.isEmpty()) {
                space += stackSize;
            } else if (present.isSimilar(item)) {
                space += Math.max(0, stackSize - present.getAmount());
            }
        }
        return space >= item.getAmount();
    }

    @Override
    public void give(@NotNull RolledLoot loot) {
        // Nothing should be left after hasSpaceFor. If it is, the item has already left the capsule, so dropping is safe
        player.getInventory().addItem(LootItems.create(loot)).values()
                .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
    }
}
