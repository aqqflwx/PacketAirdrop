package org.aqqflwx.packetairdrop.loot;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

public final class BukkitItemCatalog implements ItemCatalog {

    @Override
    public @NotNull OptionalInt maxStackSize(@NotNull NamespacedKey item) {
        Material material = Registry.MATERIAL.get(item);
        if (material == null || material.isAir() || !material.isItem()) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(material.getMaxStackSize());
    }

    @Override
    public boolean hasBlock(@NotNull NamespacedKey block) {
        Material material = Registry.MATERIAL.get(block);
        return material != null && material.isBlock() && material.isSolid();
    }

    @Override
    public boolean hasEnchantment(@NotNull NamespacedKey enchantment) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(enchantment) != null;
    }
}
