package simulation;

import common.*;

import java.io.*;
import java.net.Socket;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

public class BotClient implements Runnable {

    private static final String[] PHRASES = {
        "Hello everyone!",
        "How is it going?",
        "Anyone here?",
        "This is a great chat!",
        "I love this application!",
        "Hey team!",
        "What's up?",
        "Nice to be here!",
        "Checking in...",
        "Hello from the bot side!",
        "This is fun!",
        "Great work everyone!",
        "Keep it up!",
        "Anyone working on projects?",
        "I'm a bot, nice to meet you!",
        "System test message",
        "Broadcasting from bot",
        "Hello world!",
        "Testing network performance",
        "Message from simulated client"
    };

    private static final String[] EMOJIS = {" :)", " :D", " ;)", " <3", ""};

    private static final AtomicInteger BOT_COUNTER = new AtomicInteger(0);
    private static final Random RANDOM = new Random();

    private final String host;
    private final int port;
    private final String botName;
    private final int messageCount;
    private final int minDelay;
    private final int maxDelay;

    private volatile boolean running;

    public BotClient(String host, int port, int messageCount, int minDelay, int maxDelay) {
        this.host = host;
        this.port = port;
        this.botName = "Bot_" + BOT_COUNTER.incrementAndGet();
        this.messageCount = messageCount;
        this.minDelay = minDelay;
        this.maxDelay = maxDelay;
    }

    public BotClient(String host, int port, String name, int messageCount, int minDelay, int maxDelay) {
        this.host = host;
        this.port = port;
        this.botName = name;
        this.messageCount = messageCount;
        this.minDelay = minDelay;
        this.maxDelay = maxDelay;
    }

    public String getBotName() { return botName; }

    @Override
    public void run() {
        running = true;
        Socket socket = null;
        BufferedReader reader = null;
        PrintWriter writer = null;

        try {
            socket = new Socket(host, port);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);

            BufferedReader finalReader = reader;
            Thread listener = new Thread(() -> listenMessages(finalReader), "bot-listener-" + botName);
            listener.setDaemon(true);
            listener.start();

            Thread.sleep(300);

            Message joinMsg = new Message(MessageType.JOIN, botName, "Bot connecting");
            writer.println(Protocol.encode(joinMsg));
            System.out.println("[BOT " + botName + "] Connected successfully");

            int sent = 0;
            while (running && sent < messageCount) {
                int delay = minDelay + RANDOM.nextInt(maxDelay - minDelay + 1);
                Thread.sleep(delay);

                String phrase = PHRASES[RANDOM.nextInt(PHRASES.length)];
                String emoji = EMOJIS[RANDOM.nextInt(EMOJIS.length)];
                String content = phrase + emoji;

                Message chatMsg = new Message(MessageType.CHAT, botName, content);
                writer.println(Protocol.encode(chatMsg));
                sent++;

                if (sent % 5 == 0) {
                    System.out.println("[BOT " + botName + "] Sent " + sent + "/" + messageCount + " messages");
                }
            }

            Message leaveMsg = new Message(MessageType.LEAVE, botName, "Bot disconnecting");
            writer.println(Protocol.encode(leaveMsg));
            System.out.println("[BOT " + botName + "] Finished. Sent " + sent + " messages.");

        } catch (IOException e) {
            System.err.println("[BOT " + botName + "] Connection error: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            running = false;
            Utils.closeQuietly(reader);
            Utils.closeQuietly(writer);
            Utils.closeQuietly(socket);
        }
    }

    public void stop() {
        running = false;
    }

    private void listenMessages(BufferedReader reader) {
        try {
            while (running) {
                String raw = readMessage(reader);
                if (raw == null) break;
            }
        } catch (Exception ignored) {}
    }

    private String readMessage(BufferedReader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append('\n');
            if (Constants.PROTOCOL_END.equals(line)) {
                return sb.toString();
            }
        }
        return null;
    }
}
