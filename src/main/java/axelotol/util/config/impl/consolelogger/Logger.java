package axelotol.util.config.impl.consolelogger;

import axelotol.util.config.storage.StorageLog;

public final class Logger {

    private Logger() {
    }

    public static void success(String message) {
        StorageLog.debug(message);
    }

    public static void error(String message) {
        StorageLog.error(message);
    }

    public static void warn(String message) {
        StorageLog.warn(message);
    }

    public static void info(String message) {
        StorageLog.info(message);
    }
}
