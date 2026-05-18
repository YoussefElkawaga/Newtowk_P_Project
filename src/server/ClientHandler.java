package server;

import common.*;

import java.io.*;
import java.net.Socket;
import java.net.SocketException;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final Server server;
    private final BufferedReader reader;
    private final PrintWriter writer;
    private final Metrics metrics;

    private volatile String username;
    private volatile boolean running = true;

    public ClientHandler(Socket socket, Server server) throws IOException {
        this.socket = socket;
        this.server = server;
        this.metrics = server.getMetrics();
        this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
    }

    public String getUsername() { return username; }

    public void sendMessage(Message msg) {
        if (!running || socket.isClosed()) return;
        try {
            String encoded = Protocol.encode(msg);
            writer.println(encoded);
        } catch (Exception e) {
            ServerLogger.error("Failed to send message to " + username + ": " + e.getMessage());
        }
    }

    public void disconnect() {
        running = false;
        Utils.closeQuietly(reader);
        Utils.closeQuietly(writer);
        Utils.closeQuietly(socket);
    }

    @Override
    public void run() {
        try {
            Message joinMsg;
            try {
                joinMsg = Protocol.decode(reader);
            } catch (Protocol.ProtocolException e) {
                sendMessage(new Message(MessageType.ERROR, Constants.SERVER_NAME,
                    "Protocol error: " + e.getMessage()));
                return;
            }
            if (joinMsg.getType() != MessageType.JOIN) {
                sendMessage(new Message(MessageType.ERROR, Constants.SERVER_NAME,
                    "Protocol error: first message must be JOIN"));
                return;
            }

            username = joinMsg.getSender();
            if (!Utils.isValidUsername(username)) {
                ServerLogger.warn("Rejected invalid username from " + socket.getInetAddress() + ": '" + username + "'");
                sendMessage(new Message(MessageType.ERROR, Constants.SERVER_NAME,
                    "Invalid username. Use 2-20 alphanumeric characters."));
                return;
            }

            if (!server.registerClient(username, this)) {
                sendMessage(new Message(MessageType.ERROR, Constants.SERVER_NAME,
                    "Username already taken: " + username));
                return;
            }

            metrics.incrementClients();
            ServerLogger.success("[" + username + "] connected  (online: " + server.getClientCount() + ")");
            server.broadcast(new Message(MessageType.SYSTEM, Constants.SERVER_NAME,
                username + " joined the chat"), username);
            server.updateUsersList();
            sendMessage(new Message(MessageType.SYSTEM, Constants.SERVER_NAME,
                "Welcome to the chat, " + username + "!"));

            while (running) {
                Message msg;
                try {
                    msg = Protocol.decode(reader);
                } catch (Protocol.ProtocolException e) {
                    ServerLogger.warn("Protocol error from " + username + ": " + e.getMessage());
                    sendMessage(new Message(MessageType.ERROR, Constants.SERVER_NAME,
                        "Protocol error: " + e.getMessage()));
                    continue;
                } catch (SocketException e) {
                    ServerLogger.info("[" + username + "] connection lost");
                    break;
                } catch (IOException e) {
                    if (running) {
                        ServerLogger.error("I/O error for " + username + ": " + e.getMessage());
                    }
                    break;
                }

                if (msg == null) break;

                metrics.incrementMessages();
                handleMessage(msg);
            }

        } catch (IOException e) {
            if (running) {
                ServerLogger.error("Connection error for " + (username != null ? username : "unknown") + ": " + e.getMessage());
            }
        } finally {
            cleanup();
        }
    }

    private void handleMessage(Message msg) {
        switch (msg.getType()) {
            case CHAT:
                if (msg.getContent() == null || msg.getContent().trim().isEmpty()) return;
                ServerLogger.info("[CHAT] " + username + ": " + msg.getContent());
                if (msg.isBroadcast()) {
                    server.broadcast(new Message(MessageType.CHAT, username,
                        msg.getTimestamp(), msg.getContent(), Constants.ALL_USERS), username);
                } else {
                    String target = msg.getRecipient();
                    if (server.isUserOnline(target)) {
                        Message privateMsg = new Message(MessageType.PRIVATE, username,
                            msg.getTimestamp(), msg.getContent(), target);
                        server.sendPrivate(privateMsg, username, target);
                    } else {
                        sendMessage(new Message(MessageType.ERROR, Constants.SERVER_NAME,
                            "User '" + target + "' is not online"));
                    }
                }
                break;

            case TYPING:
                server.broadcast(new Message(MessageType.TYPING, username,
                    msg.getTimestamp(), msg.getContent(), Constants.ALL_USERS), username);
                break;

            case LEAVE:
                ServerLogger.info("[" + username + "] requested disconnect");
                running = false;
                break;

            default:
                ServerLogger.warn("Unhandled message type: " + msg.getType() + " from " + username);
        }
    }

    private void cleanup() {
        running = false;
        if (username != null) {
            server.removeClient(username);
            server.broadcast(new Message(MessageType.SYSTEM, Constants.SERVER_NAME,
                username + " left the chat"), username);
            server.updateUsersList();
            ServerLogger.warn("[" + username + "] disconnected  (online: " + server.getClientCount() + ")");
        }
        disconnect();
    }
}
