package org.aqqflwx.packetairdrop.loot;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

/** What the server knows about items. Bukkit registries do not work in unit tests, hence the interface. */
public interface ItemCatalog {

    /** Returns the largest stack of this item, or empty if there is no such item. */
    @NotNull OptionalInt maxStackSize(@NotNull NamespacedKey item);

    /** Whether there is such a block and it can be drawn as a full model. */
    boolean hasBlock(@NotNull NamespacedKey block);

    boolean hasEnchantment(@NotNull NamespacedKey enchantment);
}
