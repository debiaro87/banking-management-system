package com.bank.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Centralized application logger using java.util.logging.
 * Logs operational events without exposing sensitive secrets such as passwords.
 */
public final class AppLogger {

    private static final Logger ROOT_LOGGER = Logger.getLogger("com.bank");
    private static volatile boolean initialized = false;

    private AppLogger() {
    }

    /**
     * Initializes console and file handlers once.
     */
    public static synchronized void init() {
        if (initialized) {
            return;
        }
        ROOT_LOGGER.setUseParentHandlers(false);
        ROOT_LOGGER.setLevel(Level.INFO);

        Formatter formatter = new Formatter() {
            @Override
            public String format(LogRecord record) {
                return String.format("%1$tF %1$tT [%2$-7s] %3$s - %4$s%n",
                        record.getMillis(),
                        record.getLevel().getName(),
                        record.getLoggerName(),
                        formatMessage(record));
            }
        };

        ConsoleHandler consoleHandler = new ConsoleHandler();
        consoleHandler.setLevel(Level.INFO);
        consoleHandler.setFormatter(formatter);
        ROOT_LOGGER.addHandler(consoleHandler);

        try {
            Path logDir = Path.of("logs");
            Files.createDirectories(logDir);
            FileHandler fileHandler = new FileHandler("logs/bms.log", 1_048_576, 3, true);
            fileHandler.setLevel(Level.INFO);
            fileHandler.setFormatter(formatter);
            ROOT_LOGGER.addHandler(fileHandler);
        } catch (IOException e) {
            ROOT_LOGGER.log(Level.WARNING, "Could not initialize file logger; continuing with console logging.");
        }

        initialized = true;
    }

    public static Logger getLogger(Class<?> clazz) {
        init();
        return Logger.getLogger(clazz.getName());
    }
}
