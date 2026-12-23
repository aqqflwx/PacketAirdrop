package org.aqqflwx.packetairdrop.location;

public enum LaunchResult {
    STARTED,
    ALREADY_RUNNING,
    /** A place is already being looked for. */
    ALREADY_SEARCHING,
    NO_LOOT,
    NO_WORLD,
    NO_PLACE,
    NO_POINTS,
    CANCELLED
}
