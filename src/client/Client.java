package client;

import common.*;

import java.io.*;
import java.net.Socket;
import java.net.SocketException;
import java.util.function.Consumer;

public class Client {

    public interface Callback {
        void onMessageReceived(Message message);
        void onConnectionStatusChanged(boolean connected);
        void onUsersListUpdated(java.util.List<String> users);
    }

    private final Callback callback;
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private Thread listenerThread;
    private volatile String username;
    private volatile boolean connected;
    private volatile boolean running;

    public Client(Callback callback) {
        this.callback = callback;
    }

    public String getUsername() { return username; }
    public boolean isConnected() { return connected; }

    public void connect(String host, int port, String username) throws IOException {
        if (connected) {
            disconnect();
        }

        this.username = username;
        this.socket = new Socket(host, port);
        this.socket.setSoTimeout(0);
        this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);

        connected = true;
        running = true;
        callback.onConnectionStatusChanged(true);

        Message joinMsg = new Message(MessageType.JOIN, username, "Connecting");
        sendMessage(joinMsg);

        startListener();
    }

    private void startListener() {
        listenerThread = new Thread(() -> {
            while (running && connected) {
                try {
                    Message msg = Protocol.decode(reader);
                    if (msg == null) break;
                    handleMessage(msg);
                } catch (Protocol.ProtocolException e) {
                    System.err.println("[CLIENT] Protocol error: " + e.getMessage());
                } catch (SocketException e) {
                    if (running) {
                        System.err.println("[CLIENT] Connection lost: " + e.getMessage());
                        handleDisconnect();
                    }
                    break;
                } catch (IOException e) {
                    if (running) {
                        System.err.println("[CLIENT] I/O error: " + e.getMessage());
                        handleDisconnect();
                    }
                    break;
                } catch (Exception e) {
                    if (running) {
                        System.err.println("[CLIENT] Unexpected error: " + e.getMessage());
                        e.printStackTrace();
                    }
                    break;
                }
            }
        }, "client-listener");
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void handleMessage(Message msg) {
        switch (msg.getType()) {
            case CHAT:
            case SYSTEM:
            case PRIVATE:
            case ERROR:
                callback.onMessageReceived(msg);
                break;

            case USERS_LIST:
                if (msg.getContent() != null && !msg.getContent().isEmpty()) {
                    java.util.List<String> users = java.util.Arrays.asList(msg.getContent().split(","));
                    callback.onUsersListUpdated(users);
                }
                break;

            case TYPING:
                callback.onMessageReceived(msg);
                break;

            default:
                System.out.println("[CLIENT] Unhandled message type: " + msg.getType());
        }
    }

    public void sendMessage(Message msg) {
        if (!connected || writer == null) return;
        try {
            String encoded = Protocol.encode(msg);
            writer.println(encoded);
            writer.flush();
        } catch (Exception e) {
            System.err.println("[CLIENT] Failed to send message: " + e.getMessage());
        }
    }

    public void sendChatMessage(String content) {
        if (content == null || content.trim().isEmpty()) return;

        Message msg;
        if (content.startsWith("@") && content.contains(" ")) {
            int spaceIdx = content.indexOf(' ');
            String target = content.substring(1, spaceIdx);
            String message = content.substring(spaceIdx + 1).trim();
            if (message.isEmpty()) return;
            msg = new Message(MessageType.CHAT, username, message, target);
        } else {
            msg = new Message(MessageType.CHAT, username, content);
        }

        sendMessage(msg);
        callback.onMessageReceived(msg);
    }

    public void sendTypingIndicator() {
        if (!connected) return;
        sendMessage(new Message(MessageType.TYPING, username, "typing"));
    }

    public void disconnect() {
        running = false;
        connected = false;
        if (writer != null && socket != null && !socket.isClosed()) {
            sendMessage(new Message(MessageType.LEAVE, username, "Goodbye"));
        }
        Utils.closeQuietly(reader);
        Utils.closeQuietly(writer);
        Utils.closeQuietly(socket);
        callback.onConnectionStatusChanged(false);
    }

    private void handleDisconnect() {
        connected = false;
        running = false;
        Utils.closeQuietly(reader);
        Utils.closeQuietly(writer);
        Utils.closeQuietly(socket);
        callback.onConnectionStatusChanged(false);
    }
}
