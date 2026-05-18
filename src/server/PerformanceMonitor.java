package server;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class PerformanceMonitor {

    private final Server server;
    private final ScheduledExecutorService scheduler;

    public PerformanceMonitor(Server server) {
        this.server = server;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "perf-monitor");
            t.setDaemon(true);
            return t;
        });
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::report, 5, 5, TimeUnit.SECONDS);
        ServerLogger.system("Performance monitor started (interval: 5s)");
    }

    public void stop() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(2, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void report() {
        try {
            Metrics m = server.getMetrics();
            int clients = server.getClientCount();
            ServerLogger.system(String.format(
                "Metrics — msgs: %d | clients: %d | msgs/min: %.1f | errors: %d | uptime: %s",
                m.getTotalMessages(),
                clients,
                m.getMessagesPerMinute(),
                m.getTotalErrors(),
                m.getUptimeFormatted()
            ));
        } catch (Exception e) {
            ServerLogger.error("PerformanceMonitor error: " + e.getMessage());
        }
    }
}
