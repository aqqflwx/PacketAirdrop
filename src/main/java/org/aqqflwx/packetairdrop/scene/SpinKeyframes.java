package org.aqqflwx.packetairdrop.scene;

import lombok.experimental.UtilityClass;

/**
 * Timing of rotation packets. Each one tells the client where the piece will be in {@link #LEAD} ticks, and the next
 * one comes after {@link #INTERVAL} ticks. The difference is the network delay that does not make the piece stop.
 */
@UtilityClass
public class SpinKeyframes {

    public final int INTERVAL = 40;
    /** The client accepts at most 59. */
    public final int LEAD = 50;
}
