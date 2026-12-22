package org.aqqflwx.packetairdrop.render;

import lombok.experimental.UtilityClass;

/**
 * Entity data indexes of displays and interactions. Checked against the classes of a 1.21.4 server;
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

    final int INTERACTION_WIDTH = 8;
    final int INTERACTION_HEIGHT = 9;
    final int INTERACTION_RESPONSE = 10;
}
