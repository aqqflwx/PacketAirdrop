package org.aqqflwx.packetairdrop.render;

import lombok.experimental.UtilityClass;

/**
 * Entity data indexes of displays. Checked against net.minecraft.world.entity.Display of 1.21.4;
 * this is the only place to change if a new version moves them.
 */
@UtilityClass
class DisplayMetadata {

    final int INTERPOLATION_DELAY = 8;
    final int TRANSFORM_DURATION = 9;
    final int TELEPORT_DURATION = 10;
    final int TRANSLATION = 11;
    final int SCALE = 12;
    final int LEFT_ROTATION = 13;
    final int BRIGHTNESS = 16;
    final int VIEW_RANGE = 17;
    final int BLOCK_STATE = 23;
    final int ITEM = 23;
    final int ITEM_CONTEXT = 24;
}
