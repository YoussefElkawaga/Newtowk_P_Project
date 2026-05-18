package server;

import common.*;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;

public class Server {

    private final int port;
    private final ConcurrentHashMap<String, ClientHandler> activeClients;
    private final ExecutorService threadPool;
    private final Metrics metrics;
    private final PerformanceMonitor perfMonitor;

    private volatile ServerSocket serverSocket;
    private volatile boolean running;
    private ServerGUI gui;

    public Server(int port) {
        this.port = port;
        this.activeClients = new ConcurrentHashMap<>();
        this.threadPool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "client-handler");
            t.setDaemon(true);
            return t;
        });
        this.metrics = new Metrics();
        this.perfMonitor = new PerformanceMonitor(this);
    }

    public void setGui(ServerGUI gui) { this.gui = gui; }

    public int getPort() { return port; }
    public Metrics getMetrics() { return metrics; }
    public int getClientCount() { return activeClients.size(); }
    public Set<String> getOnlineUsers() { return activeClients.keySet(); }

    public boolean registerClient(String username, ClientHandler handler) {
        return activeClients.putIfAbsent(username, handler) == null;
    }

    public boolean isUserOnline(String username) {
        return activeClients.containsKey(username);
    }

    public void removeClient(String username) {
        activeClients.remove(username);
    }

    public void broadcast(Message msg, String excludeSender) {
        for (Map.Entry<String, ClientHandler> entry : activeClients.entrySet()) {
            if (!entry.getKey().equals(excludeSender)) {
                try {
                    entry.getValue().sendMessage(msg);
                } catch (Exception e) {
                    ServerLogger.error("Broadcast failed to " + entry.getKey() + ": " + e.getMessage());
                }
            }
        }
    }

    public void sendPrivate(Message msg, String from, String to) {
        ClientHandler recipient = activeClients.get(to);
        if (recipient != null) {
            recipient.sendMessage(msg);
        }
        ClientHandler sender = activeClients.get(from);
        if (sender != null) {
            sender.sendMessage(new Message(MessageType.PRIVATE, from,
                msg.getTimestamp(), "[to " + to + "] " + msg.getContent(), to));
        }
    }

    public void updateUsersList() {
        List<String> users = new ArrayList<>(activeClients.keySet());
        Collections.sort(users);
        StringBuilder sb = new StringBuilder();
        for (String u : users) {
            if (sb.length() > 0) sb.append(",");
            sb.append(u);
        }
        Message listMsg = new Message(MessageType.USERS_LIST, Constants.SERVER_NAME,
            Utils.getTimestamp(), sb.toString(), Constants.ALL_USERS);
        broadcast(listMsg, null);
    }

    public void start() {
        if (running) {
            ServerLogger.warn("Server is already running");
            return;
        }
        running = true;

        try {
            serverSocket = new ServerSocket(port);
            ServerLogger.success("=== CHAT SERVER STARTED on port " + port + " ===");
            ServerLogger.info("Listening for client connections...");
            updateGuiStatus("RUNNING");

            perfMonitor.start();

            while (running && !serverSocket.isClosed()) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    ServerLogger.info("New connection from " + clientSocket.getInetAddress().getHostAddress());
                    ClientHandler handler = new ClientHandler(clientSocket, this);
                    threadPool.submit(handler);
                } catch (IOException e) {
                    if (running) {
                        ServerLogger.error("Accept failed: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            ServerLogger.error("Server socket error: " + e.getMessage());
            updateGuiStatus("ERROR");
        } finally {
            shutdown();
        }
    }

    public void stop() {
        ServerLogger.system("Server shutting down...");
        running = false;
        shutdown();
    }

    private void shutdown() {
        running = false;
        perfMonitor.stop();

        for (ClientHandler handler : activeClients.values()) {
            handler.sendMessage(new Message(MessageType.SYSTEM, Constants.SERVER_NAME,
                "Server is shutting down."));
            handler.disconnect();
        }
        activeClients.clear();

        Utils.closeQuietly(serverSocket);
        threadPool.shutdown();
        try {
            if (!threadPool.awaitTermination(3, TimeUnit.SECONDS)) {
                threadPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            threadPool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        ServerLogger.success("=== CHAT SERVER STOPPED ===");
        updateGuiStatus("STOPPED");
    }

    private void updateGuiStatus(String status) {
        if (gui != null) {
            gui.updateStatus(status);
        }
    }

    public static void main(String[] args) {
        int port = Constants.DEFAULT_PORT;
        boolean cliMode = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-p":
                    if (i + 1 < args.length) port = Utils.parsePort(args[++i], Constants.DEFAULT_PORT);
                    break;
                case "-cli":
                case "--headless":
                case "-console":
                    cliMode = true;
                    break;
                default:
                    if (!args[i].startsWith("-")) port = Utils.parsePort(args[i], Constants.DEFAULT_PORT);
                    break;
            }
        }

        Server server = new Server(port);
        if (cliMode) {
            ServerLogger.info("Starting in console mode...");
            server.start();
        } else {
            java.awt.EventQueue.invokeLater(() -> {
                ServerGUI gui = new ServerGUI(server);
                server.setGui(gui);
                gui.setVisible(true);
            });
        }
    }
}
