package org.aqqflwx.packetairdrop.loot;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

/** The only place where rolled loot becomes a real item. */
@UtilityClass
public class LootItems {

    /** The config parser has already checked that the item and its enchantments exist. */
    public @NotNull ItemStack create(@NotNull RolledLoot loot) {
        LootEntry entry = loot.entry();
        Material material = Registry.MATERIAL.getOrThrow(entry.item());
        ItemStack item = new ItemStack(material, loot.amount());
        ItemMeta meta = item.getItemMeta();
        Registry<Enchantment> enchantments = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        entry.enchantments().forEach((key, level) -> {
            Enchantment enchantment = enchantments.getOrThrow(key);
            // On a book the enchantment has to be stored, otherwise an anvil cannot use it
            if (meta instanceof EnchantmentStorageMeta book) {
                book.addStoredEnchant(enchantment, level, true);
            } else {
                meta.addEnchant(enchantment, level, true);
            }
        });
        item.setItemMeta(meta);
        return item;
    }
}
