package org.aqqflwx.packetairdrop.message;

import org.jetbrains.annotations.NotNull;

/** Every configurable text, with its path in messages.yml. */
public enum MessageKey {
    PREFIX("prefix"),
    CONSOLE_PREFIX("console-prefix"),

    ANNOUNCED("broadcast.announced"),
    SEALED("broadcast.sealed"),
    OPEN("broadcast.open"),
    FINISHED("broadcast.finished"),
    ABORTED("broadcast.aborted"),

    DEBUG_RIFT("debug.rift"),
    DEBUG_FALLING("debug.falling"),
    DEBUG_IMPACT("debug.impact"),
    DEBUG_BLOOM("debug.bloom"),
    DEBUG_COLLAPSE("debug.collapse"),

    STATUS_NONE("command.status-none"),
    STATUS_BEFORE_OPEN("command.status-before-open"),
    STATUS_OPEN("command.status-open"),
    STATUS_ENDING("command.status-ending"),
    STARTED("command.started"),
    ALREADY_RUNNING("command.already-running"),
    NO_LOOT("command.no-loot"),
    SEARCHING("command.searching"),
    ALREADY_SEARCHING("command.already-searching"),
    SEARCH_CANCELLED("command.search-cancelled"),
    NO_PLACE("command.no-place"),
    NO_WORLD("command.no-world"),
    NO_POINTS("command.no-points"),
    ONLY_PLAYER("command.only-player"),
    STOPPED("command.stopped"),
    NOTHING_TO_STOP("command.nothing-to-stop"),
    STATS("command.stats"),
    STATS_NONE("command.stats-none"),
    STATS_WHO("command.stats-who"),
    TOP_HEADER("command.top-header"),
    TOP_FIRST("command.top-first"),
    TOP_SECOND("command.top-second"),
    TOP_THIRD("command.top-third"),
    TOP_LINE("command.top-line"),
    TOP_NONE("command.top-none"),
    STORAGE_FAILED("command.storage-failed"),
    PHASE_STARTED("command.phase-started"),
    RELOADED("command.reloaded"),
    RELOAD_PROBLEMS("command.reload-problems"),
    RELOAD_RUNNING("command.reload-running"),
    RELOAD_FAILED("command.reload-failed"),

    POINT_ADDED("point.added"),
    POINT_REMOVED("point.removed"),
    POINT_EXISTS("point.exists"),
    POINT_UNKNOWN("point.unknown"),
    POINT_BAD_NAME("point.bad-name"),
    POINT_FAILED("point.failed"),
    POINT_LIST_HEADER("point.list-header"),
    POINT_LIST_LINE("point.list-line"),

    MENU_TITLE("menu.title"),
    MENU_PRISMARINE_NAME("menu.prismarine-name"),
    MENU_AMETHYST_NAME("menu.amethyst-name"),
    MENU_ECHO_NAME("menu.echo-name"),
    MENU_DESCRIPTION("menu.description"),
    MENU_ACTION("menu.action"),

    CLAIM_DONE("claim.done"),
    CLAIM_TAKEN("claim.taken"),
    CLAIM_NO_SPACE("claim.no-space"),
    CLAIM_TOO_FAR("claim.too-far"),
    CLAIM_CLOSED("claim.closed"),

    TIME_MINUTES("time.minutes"),
    TIME_SECONDS("time.seconds"),

    PHASE_ANNOUNCED("phase-names.announced"),
    PHASE_RIFT("phase-names.rift"),
    PHASE_FALLING("phase-names.falling"),
    PHASE_IMPACT("phase-names.impact"),
    PHASE_SEALED("phase-names.sealed"),
    PHASE_BLOOM("phase-names.bloom"),
    PHASE_OPEN("phase-names.open"),
    PHASE_COLLAPSE("phase-names.collapse"),
    PHASE_FINISHED("phase-names.finished"),
    PHASE_ABORTED("phase-names.aborted");

    private final String path;

    MessageKey(String path) {
        this.path = path;
    }

    public @NotNull String path() {
        return path;
    }
}
