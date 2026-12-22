package org.aqqflwx.packetairdrop.scene;

/** Curves from 0 to 1. The argument is expected to be between 0 and 1. */
final class Easing {

    private static final float OVERSHOOT = 1.70158f;

    private Easing() {
    }

    static float lerp(float from, float to, float progress) {
        return from + (to - from) * progress;
    }

    static float in(float p) {
        return p * p;
    }

    static float out(float p) {
        return 1 - (1 - p) * (1 - p) * (1 - p);
    }

    static float inOut(float p) {
        return p * p * (3 - 2 * p);
    }

    /** Pulls back a little before moving. */
    static float inBack(float p) {
        return (OVERSHOOT + 1) * p * p * p - OVERSHOOT * p * p;
    }

    /** Goes a little too far and returns. */
    static float outBack(float p) {
        float q = p - 1;
        return 1 + (OVERSHOOT + 1) * q * q * q + OVERSHOOT * q * q;
    }

    /** Rises for 4 ticks after a beat and fades over the next 8. */
    static float beat(float ticksSinceBeat) {
        if (ticksSinceBeat < 0 || ticksSinceBeat > 12) {
            return 0;
        }
        return ticksSinceBeat < 4 ? ticksSinceBeat / 4 : 1 - (ticksSinceBeat - 4) / 8;
    }
}
