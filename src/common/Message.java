package common;

public class Message {

    private final MessageType type;
    private final String sender;
    private final String timestamp;
    private final String content;
    private final String recipient;

    public Message(MessageType type, String sender, String timestamp, String content, String recipient) {
        this.type = type;
        this.sender = sender;
        this.timestamp = timestamp;
        this.content = content;
        this.recipient = recipient;
    }

    public Message(MessageType type, String sender, String content) {
        this(type, sender, Utils.getTimestamp(), content, Constants.ALL_USERS);
    }

    public Message(MessageType type, String sender, String content, String recipient) {
        this(type, sender, Utils.getTimestamp(), content, recipient);
    }

    public MessageType getType() { return type; }
    public String getSender() { return sender; }
    public String getTimestamp() { return timestamp; }
    public String getContent() { return content; }
    public String getRecipient() { return recipient; }

    public boolean isBroadcast() {
        return recipient == null || recipient.isEmpty() || Constants.ALL_USERS.equals(recipient);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s: %s", timestamp, sender, content);
    }
}
