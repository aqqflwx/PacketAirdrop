package org.aqqflwx.packetairdrop;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.aqqflwx.packetairdrop.storage.StorageType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StartupBannerTest {

    @Test
    void drawsParachuteWithDetails() {
        List<String> lines = StartupBanner.lines("1.0.0", "Paper 1.21.4", StorageType.SQLITE, 25).stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .toList();

        assertEquals(List.of(
                "",
                "   .---.",
                "  (_____)",
                "   \\ | /     PacketAirdrop v1.0.0",
                "    [#]      Paper 1.21.4 | Storage: SQLite | Loot: 25",
                ""), lines);
    }
}
