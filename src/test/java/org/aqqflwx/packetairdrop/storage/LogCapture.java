package org.aqqflwx.packetairdrop.storage;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** Collects messages instead of printing them. */
final class LogCapture extends Handler {

    private final List<String> messages = new CopyOnWriteArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();

    LogCapture() {
        logger.setUseParentHandlers(false);
        logger.addHandler(this);
    }

    Logger logger() {
        return logger;
    }

    List<String> messages() {
        return messages;
    }

    @Override
    public void publish(LogRecord record) {
        messages.add(record.getMessage());
    }

    @Override
    public void flush() {
    }

    @Override
    public void close() {
    }
}
