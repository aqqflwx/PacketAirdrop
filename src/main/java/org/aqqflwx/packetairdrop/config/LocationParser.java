package org.aqqflwx.packetairdrop.config;

import lombok.experimental.UtilityClass;
import org.aqqflwx.packetairdrop.location.LocationMode;
import org.aqqflwx.packetairdrop.location.LocationSettings;
import org.aqqflwx.packetairdrop.location.RandomSettings;

@UtilityClass
class LocationParser {

    private static final RandomSettings DEFAULT_RANDOM = new RandomSettings("world", 0, 0, 300, 2500, 100, false);
    private static final LocationSettings DEFAULT = new LocationSettings(LocationMode.RANDOM, DEFAULT_RANDOM);
    private static final int WORLD_LIMIT = 29_999_000;
    /** Every attempt may load a chunk. */
    private static final int MAX_ATTEMPTS = 500;

    LocationSettings parse(ConfigReader reader) {
        if (!reader.hasSection("location", "using defaults")) {
            return DEFAULT;
        }
        LocationMode mode = reader.choice("location.mode", DEFAULT.mode());
        // In the other mode these settings are not used, so there is no point in complaining about them
        return new LocationSettings(mode, mode == LocationMode.RANDOM ? parseRandom(reader) : DEFAULT_RANDOM);
    }

    private RandomSettings parseRandom(ConfigReader reader) {
        String path = "location.random.";
        int min = reader.integer(path + "min-radius", 0, WORLD_LIMIT, DEFAULT_RANDOM.minRadius());
        int max = reader.integer(path + "max-radius", 1, WORLD_LIMIT, DEFAULT_RANDOM.maxRadius());
        if (min > max) {
            reader.report(path + "min-radius: " + min + " is more than max-radius " + max + "; using "
                    + DEFAULT_RANDOM.minRadius() + " and " + DEFAULT_RANDOM.maxRadius());
            min = DEFAULT_RANDOM.minRadius();
            max = DEFAULT_RANDOM.maxRadius();
        }
        return new RandomSettings(
                reader.text(path + "world", DEFAULT_RANDOM.world()),
                reader.integer(path + "center-x", -WORLD_LIMIT, WORLD_LIMIT, DEFAULT_RANDOM.centerX()),
                reader.integer(path + "center-z", -WORLD_LIMIT, WORLD_LIMIT, DEFAULT_RANDOM.centerZ()),
                min, max,
                reader.integer(path + "max-attempts", 1, MAX_ATTEMPTS, DEFAULT_RANDOM.maxAttempts()),
                reader.flag(path + "generate-chunks", DEFAULT_RANDOM.generateChunks()));
    }
}
