package org.aqqflwx.packetairdrop.location;

import org.jetbrains.annotations.NotNull;

public record LocationSettings(@NotNull LocationMode mode, @NotNull RandomSettings random) {
}
