package common;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class Utils {

    private Utils() {}

    public static String getTimestamp() {
        return LocalTime.now().format(DateTimeFormatter.ofPattern(Constants.TIME_FORMAT));
    }

    public static String getDateTime() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern(Constants.DATE_TIME_FORMAT));
    }

    public static boolean isValidUsername(String username) {
        return username != null
            && !username.trim().isEmpty()
            && username.trim().length() >= 2
            && username.trim().length() <= 20
            && username.matches("[a-zA-Z0-9_]+");
    }

    public static boolean isValidPort(int port) {
        return port >= 1 && port <= 65535;
    }

    public static int parsePort(String portStr, int defaultPort) {
        if (portStr == null || portStr.trim().isEmpty()) return defaultPort;
        try {
            int port = Integer.parseInt(portStr.trim());
            return isValidPort(port) ? port : defaultPort;
        } catch (NumberFormatException e) {
            return defaultPort;
        }
    }

    public static void closeQuietly(Socket socket) {
        if (socket != null && !socket.isClosed()) {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    public static void closeQuietly(ServerSocket serverSocket) {
        if (serverSocket != null && !serverSocket.isClosed()) {
            try { serverSocket.close(); } catch (IOException ignored) {}
        }
    }

    public static void closeQuietly(BufferedReader reader) {
        if (reader != null) {
            try { reader.close(); } catch (IOException ignored) {}
        }
    }

    public static void closeQuietly(PrintWriter writer) {
        if (writer != null) {
            writer.close();
        }
    }
}
