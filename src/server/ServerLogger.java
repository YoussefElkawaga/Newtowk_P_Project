package server;

import common.Utils;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class ServerLogger {

    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_CYAN = "\u001B[36m";
    private static final String ANSI_GREEN = "\u001B[32m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_RED = "\u001B[31m";
    private static final String ANSI_PURPLE = "\u001B[35m";

    private static final List<Consumer<String>> callbacks = new CopyOnWriteArrayList<>();

    private ServerLogger() {}

    public static void addCallback(Consumer<String> callback) {
        callbacks.add(callback);
    }

    public static void info(String message) {
        log(ANSI_CYAN, "INFO", message);
    }

    public static void success(String message) {
        log(ANSI_GREEN, " OK ", message);
    }

    public static void warn(String message) {
        log(ANSI_YELLOW, "WARN", message);
    }

    public static void error(String message) {
        log(ANSI_RED, "ERR ", message);
    }

    public static void system(String message) {
        log(ANSI_PURPLE, "SYS ", message);
    }

    private static void log(String color, String level, String message) {
        String timestamp = Utils.getDateTime();
        String plainLine = String.format("[%s] [%s] %s", timestamp, level.trim(), message);
        String coloredLine = String.format("%s[%s] [%s] %s%s", color, timestamp, level, message, ANSI_RESET);
        System.out.println(coloredLine);
        for (Consumer<String> cb : callbacks) {
            try { cb.accept(plainLine); } catch (Exception ignored) {}
        }
    }
}
