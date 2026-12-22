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
    DEBUG_HOVER("debug.hover"),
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
    ONLY_PLAYER("command.only-player"),
    STOPPED("command.stopped"),
    NOTHING_TO_STOP("command.nothing-to-stop"),
    PHASE_STARTED("command.phase-started"),
    RELOADED("command.reloaded"),
    RELOAD_PROBLEMS("command.reload-problems"),
    RELOAD_RUNNING("command.reload-running"),
    RELOAD_FAILED("command.reload-failed"),

    TIME_MINUTES("time.minutes"),
    TIME_SECONDS("time.seconds"),

    PHASE_ANNOUNCED("phase-names.announced"),
    PHASE_RIFT("phase-names.rift"),
    PHASE_FALLING("phase-names.falling"),
    PHASE_HOVER("phase-names.hover"),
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
