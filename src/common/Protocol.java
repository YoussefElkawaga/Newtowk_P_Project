package common;

import java.io.BufferedReader;
import java.io.IOException;

public final class Protocol {

    private Protocol() {}

    public static String encode(Message msg) {
        StringBuilder sb = new StringBuilder();
        sb.append(nullSafe(msg.getType().name())).append('\n');
        sb.append(nullSafe(msg.getSender())).append('\n');
        sb.append(nullSafe(msg.getTimestamp())).append('\n');
        sb.append(nullSafe(msg.getContent())).append('\n');
        sb.append(nullSafe(msg.getRecipient())).append('\n');
        sb.append(Constants.PROTOCOL_END);
        return sb.toString();
    }

    public static Message decode(BufferedReader reader) throws IOException, ProtocolException {
        String typeStr = reader.readLine();
        if (typeStr == null) throw new IOException("Connection closed by peer");

        String sender = reader.readLine();
        String timestamp = reader.readLine();
        String content = reader.readLine();
        String recipient = reader.readLine();
        String end = reader.readLine();

        if (!Constants.PROTOCOL_END.equals(end)) {
            throw new ProtocolException("Protocol violation: expected END marker");
        }

        MessageType type;
        try {
            type = MessageType.valueOf(typeStr);
        } catch (IllegalArgumentException e) {
            throw new ProtocolException("Unknown message type: " + typeStr);
        }

        return new Message(
            type,
            emptyToNull(sender),
            emptyToNull(timestamp),
            emptyToNull(content),
            emptyToNull(recipient)
        );
    }

    private static String nullSafe(String s) {
        return s != null ? s : "";
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }

    public static class ProtocolException extends Exception {
        public ProtocolException(String message) { super(message); }
        public ProtocolException(String message, Throwable cause) { super(message, cause); }
    }
}
