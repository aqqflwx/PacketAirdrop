package org.aqqflwx.packetairdrop.claim;

import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropListener;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.loot.LootItems;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.aqqflwx.packetairdrop.message.MessageKey;
import org.aqqflwx.packetairdrop.message.Messages;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;
import java.util.function.Supplier;

/** Opens the menu of the current airdrop and turns clicks into claims. Nothing can be moved by hand. */
@RequiredArgsConstructor
public final class LootMenus implements AirdropListener, Listener {

    private final ClaimService claims;
    private final Supplier<Messages> messages;

    private Airdrop airdrop;
    /** Null unless the airdrop is open. */
    private LootMenu menu;

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        LootMenu previous = menu;
        menu = null;
        this.airdrop = null;
        // The phase has already changed, so a click that comes while menus are closing gets nothing
        if (previous != null) {
            previous.closeForAll();
        }
        // Another plugin could have stopped the airdrop while menus were closing
        if (airdrop.getPhase() == AirdropPhase.OPEN) {
            menu = new LootMenu(airdrop, messages.get());
            this.airdrop = airdrop;
        }
    }

    public void open(@NotNull Player player) {
        if (menu == null || player.getOpenInventory().getTopInventory().getHolder(false) == menu) {
            return;
        }
        if (new PlayerReceiver(player).canReach(airdrop.getPosition())) {
            player.openInventory(menu.getInventory());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(@NotNull InventoryClickEvent event) {
        LootMenu clicked = menuIn(event.getView());
        if (clicked == null) {
            return;
        }
        boolean blockedByAnotherPlugin = event.isCancelled();
        event.setCancelled(true);
        boolean inMenu = event.getRawSlot() >= 0 && event.getRawSlot() < LootLayout.SIZE;
        if (!blockedByAnotherPlugin && inMenu && isPlainClick(event.getClick())
                && event.getWhoClicked() instanceof Player player) {
            claim(player, clicked, event.getRawSlot());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(@NotNull InventoryDragEvent event) {
        if (menuIn(event.getView()) != null) {
            event.setCancelled(true);
        }
    }

    private static LootMenu menuIn(InventoryView view) {
        return view.getTopInventory().getHolder(false) instanceof LootMenu found ? found : null;
    }

    private static boolean isPlainClick(ClickType click) {
        return switch (click) {
            case LEFT, RIGHT, SHIFT_LEFT, SHIFT_RIGHT -> true;
            default -> false;
        };
    }

    private void claim(Player player, LootMenu clicked, int slot) {
        OptionalInt lootIndex = clicked.lootIndexAt(slot);
        if (lootIndex.isEmpty() || clicked.getInventory().getItem(slot) == null) {
            return;
        }
        Airdrop opened = airdrop;
        ClaimResult result = claims.claim(new PlayerReceiver(player), clicked.airdropId(), lootIndex.getAsInt());
        switch (result) {
            case CLAIMED -> {
                clicked.clear(slot);
                confirm(player, opened.getLoot().get(lootIndex.getAsInt()));
            }
            case TAKEN -> {
                clicked.clear(slot);
                messages.get().send(player, MessageKey.CLAIM_TAKEN);
            }
            case CLOSED -> messages.get().send(player, MessageKey.CLAIM_CLOSED);
            case TOO_FAR -> messages.get().send(player, MessageKey.CLAIM_TOO_FAR);
            case NO_SPACE -> messages.get().send(player, MessageKey.CLAIM_NO_SPACE);
            case TOO_FAST -> {
                // The icons are already shown as cooling down
            }
        }
    }

    private void confirm(Player player, RolledLoot loot) {
        LootMenu.iconMaterials().forEach(material -> player.setCooldown(material, ClaimCooldown.TICKS));
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.3f);
        ItemStack item = LootItems.create(loot);
        messages.get().send(player, MessageKey.CLAIM_DONE,
                Placeholder.component("item", item.effectiveName().hoverEvent(item)),
                Messages.number("amount", loot.amount()));
    }
}
