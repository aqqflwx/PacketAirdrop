package org.aqqflwx.packetairdrop;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.aqqflwx.packetairdrop.storage.StorageType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static net.kyori.adventure.text.Component.text;

/** A parachute drawn in the console once the plugin has started. ASCII only, so that any console encoding can show it. */
@UtilityClass
public class StartupBanner {

    private final TextColor CANOPY = TextColor.color(0xB388FF);
    private final TextColor CRATE = TextColor.color(0xFFD54F);
    private final TextColor VERSION = NamedTextColor.WHITE;
    private final TextColor DETAILS = NamedTextColor.GRAY;

    public @NotNull List<Component> lines(@NotNull String version, @NotNull String server,
                                          @NotNull StorageType storage, int lootEntries) {
        String storageName = switch (storage) {
            case SQLITE -> "SQLite";
            case POSTGRESQL -> "PostgreSQL";
        };
        return List.of(
                Component.empty(),
                text("   .---.", CANOPY),
                text("  (_____)", CANOPY),
                text().append(text("   \\ | /     ", DETAILS), text("PacketAirdrop ", CANOPY),
                        text("v" + version, VERSION)).build(),
                text().append(text("    [#]      ", CRATE),
                        text(server + " | Storage: " + storageName + " | Loot: " + lootEntries, DETAILS)).build(),
                Component.empty());
    }
}
