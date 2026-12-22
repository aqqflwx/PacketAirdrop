package org.aqqflwx.packetairdrop.claim;

public enum ClaimResult {
    CLAIMED,
    /** The airdrop is over or has not opened yet. */
    CLOSED,
    TAKEN,
    TOO_FAR,
    TOO_FAST,
    NO_SPACE
}
