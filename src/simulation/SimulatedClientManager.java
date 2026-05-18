package simulation;

import common.Constants;
import common.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class SimulatedClientManager {

    private final String host;
    private final int port;
    private final int botCount;
    private final int messagesPerBot;
    private final int minDelay;
    private final int maxDelay;

    private final List<BotClient> bots;
    private final ExecutorService executor;

    public SimulatedClientManager(String host, int port, int botCount,
                                   int messagesPerBot, int minDelay, int maxDelay) {
        this.host = host;
        this.port = port;
        this.botCount = botCount;
        this.messagesPerBot = messagesPerBot;
        this.minDelay = minDelay;
        this.maxDelay = maxDelay;
        this.bots = new ArrayList<>();
        this.executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "bot-executor");
            t.setDaemon(true);
            return t;
        });
    }

    public void start() {
        System.out.println("==============================================");
        System.out.println("  SIMULATED CLIENT MANAGER");
        System.out.println("  Starting " + botCount + " bots");
        System.out.println("  Each bot sends " + messagesPerBot + " messages");
        System.out.println("  Delay range: " + minDelay + "-" + maxDelay + "ms");
        System.out.println("  Target: " + host + ":" + port);
        System.out.println("==============================================");

        for (int i = 0; i < botCount; i++) {
            BotClient bot = new BotClient(host, port, messagesPerBot, minDelay, maxDelay);
            bots.add(bot);
            executor.submit(bot);

            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        System.out.println("\nAll " + botCount + " bots launched. Press Enter to stop all bots.\n");
    }

    public void stop() {
        System.out.println("\nStopping all bots...");
        for (BotClient bot : bots) {
            bot.stop();
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        System.out.println("All bots stopped.");
    }

    public static void main(String[] args) {
        String host = Constants.DEFAULT_HOST;
        int port = Constants.DEFAULT_PORT;
        int botCount = 5;
        int messagesPerBot = 20;
        int minDelay = 2000;
        int maxDelay = 6000;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-h":
                    if (i + 1 < args.length) host = args[++i];
                    break;
                case "-p":
                    if (i + 1 < args.length) port = Utils.parsePort(args[++i], Constants.DEFAULT_PORT);
                    break;
                case "-n":
                    if (i + 1 < args.length) {
                        try { botCount = Integer.parseInt(args[++i]); } catch (NumberFormatException ignored) {}
                    }
                    break;
                case "-m":
                    if (i + 1 < args.length) {
                        try { messagesPerBot = Integer.parseInt(args[++i]); } catch (NumberFormatException ignored) {}
                    }
                    break;
                case "--fast":
                    minDelay = 500;
                    maxDelay = 2000;
                    break;
            }
        }

        SimulatedClientManager manager = new SimulatedClientManager(
            host, port, botCount, messagesPerBot, minDelay, maxDelay);

        manager.start();

        try {
            System.in.read();
        } catch (Exception ignored) {}

        manager.stop();
    }
}
