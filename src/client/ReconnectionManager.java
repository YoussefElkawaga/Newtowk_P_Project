package client;

import common.*;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ReconnectionManager {

    private final Client client;
    private final String host;
    private final int port;
    private final String username;
    private final Consumer<String> statusCallback;

    private final ScheduledExecutorService scheduler;
    private volatile boolean active;
    private int attempt;

    public ReconnectionManager(Client client, String host, int port, String username,
                                Consumer<String> statusCallback) {
        this.client = client;
        this.host = host;
        this.port = port;
        this.username = username;
        this.statusCallback = statusCallback;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "reconnection-manager");
            t.setDaemon(true);
            return t;
        });
        this.attempt = 0;
    }

    public void start() {
        active = true;
        attempt = 0;
        scheduleReconnect();
    }

    public void stop() {
        active = false;
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(1, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public boolean isActive() {
        return active;
    }

    public void resetAttempts() {
        attempt = 0;
    }

    private void scheduleReconnect() {
        if (!active) return;
        int delay = getDelay();
        statusCallback.accept("Reconnecting in " + (delay / 1000) + "s (attempt " + (attempt + 1) + ")...");
        scheduler.schedule(this::attemptReconnect, delay, TimeUnit.MILLISECONDS);
    }

    private void attemptReconnect() {
        if (!active) return;
        statusCallback.accept("Attempting to reconnect...");
        try {
            client.connect(host, port, username);
            if (client.isConnected()) {
                ServerLogger.info("Reconnection successful after " + (attempt + 1) + " attempts");
                statusCallback.accept("Reconnected successfully!");
                resetAttempts();
                active = false;
                scheduler.shutdown();
            }
        } catch (Exception e) {
            attempt++;
            statusCallback.accept("Reconnection failed: " + e.getMessage());
            scheduleReconnect();
        }
    }

    private int getDelay() {
        int delay = Constants.RECONNECT_BASE_DELAY_MS * (1 << Math.min(attempt, 5));
        return Math.min(delay, Constants.RECONNECT_MAX_DELAY_MS);
    }

    private static class ServerLogger {
        static void info(String msg) {
            System.out.println("[RECONNECT] " + msg);
        }
    }
}
