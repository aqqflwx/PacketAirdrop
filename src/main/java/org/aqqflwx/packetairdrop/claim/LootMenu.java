package org.aqqflwx.packetairdrop.claim;

import net.kyori.adventure.text.Component;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One menu shared by everyone. It holds only icons that say nothing about the loot, not even in hidden data,
 * so a modified client cannot tell what is inside, and an icon that somehow gets out is worthless.
 */
final class LootMenu implements InventoryHolder {

    private record Icon(Material material, MessageKey name) {
    }

    private static final List<Icon> ICONS = List.of(
            new Icon(Material.PRISMARINE_SHARD, MessageKey.MENU_PRISMARINE_NAME),
            new Icon(Material.AMETHYST_SHARD, MessageKey.MENU_AMETHYST_NAME),
            new Icon(Material.ECHO_SHARD, MessageKey.MENU_ECHO_NAME));

    private final UUID airdropId;
    private final LootLayout layout;
    private final Inventory inventory;

    LootMenu(@NotNull Airdrop airdrop, @NotNull Messages messages) {
        airdropId = airdrop.getId();
        // Not the seed of the airdrop: the loot was rolled from it, and the two must have nothing in common
        layout = new LootLayout(airdrop.getLoot().size(), ICONS.size(), ThreadLocalRandom.current().nextLong());
        inventory = Bukkit.createInventory(this, LootLayout.SIZE, messages.text(MessageKey.MENU_TITLE));
        layout.cells().forEach((slot, cell) -> {
            if (!airdrop.isTaken(cell.lootIndex())) {
                inventory.setItem(slot, icon(ICONS.get(cell.icon()), messages));
            }
        });
    }

    static @NotNull List<Material> iconMaterials() {
        return ICONS.stream().map(Icon::material).toList();
    }

    @NotNull UUID airdropId() {
        return airdropId;
    }

    @NotNull OptionalInt lootIndexAt(int slot) {
        return layout.lootIndexAt(slot);
    }

    void clear(int slot) {
        inventory.setItem(slot, null);
    }

    void closeForAll() {
        List.copyOf(inventory.getViewers()).forEach(HumanEntity::closeInventory);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    private static ItemStack icon(Icon icon, Messages messages) {
        ItemStack item = new ItemStack(icon.material());
        item.editMeta(meta -> {
            meta.displayName(messages.itemText(icon.name()));
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            lore.addAll(messages.itemLines(MessageKey.MENU_DESCRIPTION));
            lore.add(Component.empty());
            lore.addAll(messages.itemLines(MessageKey.MENU_ACTION));
            meta.lore(lore);
            meta.setEnchantmentGlintOverride(true);
        });
        return item;
    }
}
