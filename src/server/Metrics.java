package server;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

public class Metrics {

    private final AtomicLong totalMessages = new AtomicLong(0);
    private final AtomicLong totalClientsServed = new AtomicLong(0);
    private final AtomicLong totalErrors = new AtomicLong(0);
    private final Instant startTime = Instant.now();
    private final AtomicLong lastMinuteMessages = new AtomicLong(0);
    private volatile long lastResetTime = System.currentTimeMillis();

    public void incrementMessages() {
        totalMessages.incrementAndGet();
        lastMinuteMessages.incrementAndGet();
    }

    public void incrementClients() {
        totalClientsServed.incrementAndGet();
    }

    public void incrementErrors() {
        totalErrors.incrementAndGet();
    }

    public long getTotalMessages() { return totalMessages.get(); }
    public long getTotalClientsServed() { return totalClientsServed.get(); }
    public long getTotalErrors() { return totalErrors.get(); }

    public long getUptimeSeconds() {
        return Duration.between(startTime, Instant.now()).getSeconds();
    }

    public double getMessagesPerMinute() {
        long now = System.currentTimeMillis();
        long elapsed = now - lastResetTime;
        if (elapsed <= 0) return 0;
        double mpm = (double) lastMinuteMessages.get() / (elapsed / 1000.0) * 60.0;
        if (elapsed >= 60000) {
            lastMinuteMessages.set(0);
            lastResetTime = now;
        }
        return mpm;
    }

    public String getUptimeFormatted() {
        long secs = getUptimeSeconds();
        long days = secs / 86400;
        long hours = (secs % 86400) / 3600;
        long minutes = (secs % 3600) / 60;
        long seconds = secs % 60;
        return String.format("%dd %dh %dm %ds", days, hours, minutes, seconds);
    }

    public void reset() {
        totalMessages.set(0);
        totalClientsServed.set(0);
        totalErrors.set(0);
        lastMinuteMessages.set(0);
    }
}
