package client;

import common.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClientGUI extends JFrame implements Client.Callback {

    private static final Color BG_DARK = new Color(22, 22, 34);
    private static final Color PANEL_DARK = new Color(28, 28, 42);
    private static final Color INPUT_DARK = new Color(38, 38, 54);
    private static final Color TEXT_LIGHT = new Color(210, 210, 220);
    private static final Color ACCENT = new Color(205, 90, 120);
    private static final Color GREEN = new Color(70, 190, 110);
    private static final Color RED = new Color(220, 70, 70);
    private static final Color YELLOW = new Color(220, 200, 70);
    private static final Color GRAY_TEXT = new Color(140, 140, 155);
    private static final Color USER_BG = new Color(34, 34, 50);
    private static final Color INPUT_BORDER = new Color(55, 55, 75);

    private Client client;
    private ReconnectionManager reconnector;
    private String username;

    private JTextPane chatPane;
    private StyledDocument chatDoc;
    private JList<String> usersList;
    private DefaultListModel<String> usersModel;
    private JTextField inputField;
    private JButton sendButton;
    private JLabel statusLabel;
    private JLabel typingLabel;
    private JLabel userCountLabel;
    private JButton reconnectButton;

    private String privateTarget;
    private JLabel targetLabel;
    private JButton publicButton;

    private final Map<String, Long> typingUsers = new HashMap<>();
    private Timer typingClearTimer;
    private long lastTypingSent;

    public static void main(String[] args) {
        int port = Constants.DEFAULT_PORT;
        String host = Constants.DEFAULT_HOST;
        for (int i = 0; i < args.length; i++) {
            if ("-p".equals(args[i]) && i + 1 < args.length) {
                port = Utils.parsePort(args[i + 1], Constants.DEFAULT_PORT);
            } else if ("-h".equals(args[i]) && i + 1 < args.length) {
                host = args[i + 1];
            }
        }

        final int finalPort = port;
        final String finalHost = host;

        SwingUtilities.invokeLater(() -> {
            ClientGUI gui = new ClientGUI(finalHost, finalPort);
            gui.showLoginDialog();
        });
    }

    private final String host;
    private final int port;

    public ClientGUI(String host, int port) {
        this.host = host;
        this.port = port;
        this.privateTarget = null;
        initUI();
        setupTypingClearTimer();
    }

    private void initUI() {
        setTitle("Chat Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(850, 580);
        setMinimumSize(new Dimension(700, 450));
        setLocationRelativeTo(null);

        applyDarkTheme();
        setLayout(new BorderLayout());

        add(createTopBar(), BorderLayout.NORTH);
        add(createChatPanel(), BorderLayout.CENTER);
        add(createBottomPanel(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (client != null) client.disconnect();
                if (reconnector != null) reconnector.stop();
                dispose();
                System.exit(0);
            }
        });
    }

    private void applyDarkTheme() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        UIManager.put("Panel.background", BG_DARK);
        UIManager.put("OptionPane.background", BG_DARK);
        UIManager.put("OptionPane.messageForeground", TEXT_LIGHT);
        UIManager.put("TextField.background", INPUT_DARK);
        UIManager.put("TextField.foreground", TEXT_LIGHT);
        UIManager.put("TextField.caretForeground", TEXT_LIGHT);
        UIManager.put("TextArea.background", PANEL_DARK);
        UIManager.put("TextArea.foreground", TEXT_LIGHT);
        UIManager.put("Label.foreground", TEXT_LIGHT);
        UIManager.put("Button.background", new Color(50, 50, 70));
        UIManager.put("Button.foreground", TEXT_LIGHT);
        UIManager.put("List.background", USER_BG);
        UIManager.put("List.foreground", TEXT_LIGHT);
        UIManager.put("ScrollPane.background", BG_DARK);
        UIManager.put("Viewport.background", BG_DARK);
    }

    private JPanel createTopBar() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        JLabel title = new JLabel("Real-Time Chat");
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        title.setForeground(ACCENT);
        panel.add(title, BorderLayout.WEST);

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightPanel.setOpaque(false);

        reconnectButton = new JButton("Reconnect");
        reconnectButton.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        reconnectButton.setBackground(new Color(60, 60, 80));
        reconnectButton.setForeground(TEXT_LIGHT);
        reconnectButton.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        reconnectButton.setFocusPainted(false);
        reconnectButton.setVisible(false);
        reconnectButton.addActionListener(e -> attemptReconnect());
        rightPanel.add(reconnectButton);

        statusLabel = new JLabel("Disconnected");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        statusLabel.setForeground(RED);
        rightPanel.add(statusLabel);

        panel.add(rightPanel, BorderLayout.EAST);
        return panel;
    }

    private JPanel createChatPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout(4, 0));
        mainPanel.setBackground(BG_DARK);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

        mainPanel.add(createChatArea(), BorderLayout.CENTER);
        mainPanel.add(createUserPanel(), BorderLayout.EAST);

        return mainPanel;
    }

    private JScrollPane createChatArea() {
        chatPane = new JTextPane();
        chatPane.setEditable(false);
        chatPane.setBackground(PANEL_DARK);
        chatPane.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        chatPane.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        chatPane.setMargin(new Insets(5, 5, 5, 5));
        chatDoc = chatPane.getStyledDocument();

        appendSystemMessage("Welcome to Real-Time Chat");
        appendSystemMessage("Enter your username to connect.\n");

        JScrollPane scrollPane = new JScrollPane(chatPane);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(40, 40, 58)));
        scrollPane.getViewport().setBackground(PANEL_DARK);
        return scrollPane;
    }

    private JPanel createUserPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setPreferredSize(new Dimension(180, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));

        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(BG_DARK);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JLabel onlineLabel = new JLabel("Online");
        onlineLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        onlineLabel.setForeground(ACCENT);
        headerPanel.add(onlineLabel, BorderLayout.WEST);

        userCountLabel = new JLabel("0");
        userCountLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        userCountLabel.setForeground(GREEN);
        headerPanel.add(userCountLabel, BorderLayout.EAST);

        panel.add(headerPanel, BorderLayout.NORTH);

        usersModel = new DefaultListModel<>();
        usersList = new JList<>(usersModel);
        usersList.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        usersList.setBackground(USER_BG);
        usersList.setForeground(TEXT_LIGHT);
        usersList.setSelectionBackground(new Color(60, 60, 85));
        usersList.setSelectionForeground(TEXT_LIGHT);
        usersList.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        usersList.setCellRenderer((list, value, index, isSelected, cellHasFocus) -> {
            JLabel label = new JLabel(value);
            label.setOpaque(true);
            label.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            label.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            if (isSelected) {
                label.setBackground(new Color(60, 60, 85));
                label.setForeground(TEXT_LIGHT);
            } else {
                label.setBackground(index == 0 ? new Color(35, 35, 52) : USER_BG);
                label.setForeground(TEXT_LIGHT);
            }
            if (value.equals(username)) {
                label.setForeground(ACCENT);
                label.setFont(new Font("Segoe UI", Font.BOLD, 13));
            }
            return label;
        });

        usersList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                String selected = usersList.getSelectedValue();
                if (selected == null || selected.equals(username)) {
                    if (privateTarget != null) {
                        privateTarget = null;
                        updateTargetDisplay();
                    }
                } else {
                    privateTarget = selected;
                    updateTargetDisplay();
                }
            }
        });
        usersList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int idx = usersList.locationToIndex(e.getPoint());
                    if (idx >= 0) {
                        String selected = usersModel.getElementAt(idx);
                        if (!selected.equals(username)) {
                            privateTarget = selected;
                            updateTargetDisplay();
                            inputField.requestFocus();
                        }
                    }
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(usersList);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(40, 40, 58)));
        scrollPane.getViewport().setBackground(USER_BG);
        panel.add(scrollPane, BorderLayout.CENTER);

        JPanel typingPanel = new JPanel(new BorderLayout());
        typingPanel.setBackground(BG_DARK);
        typingPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        typingLabel = new JLabel(" ");
        typingLabel.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        typingLabel.setForeground(GRAY_TEXT);
        typingPanel.add(typingLabel, BorderLayout.CENTER);

        panel.add(typingPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void updateTargetDisplay() {
        if (targetLabel == null) return;
        if (privateTarget == null) {
            targetLabel.setText("Public Room");
            targetLabel.setForeground(new Color(100, 200, 100));
            publicButton.setVisible(false);
        } else {
            targetLabel.setText("@" + privateTarget);
            targetLabel.setForeground(YELLOW);
            publicButton.setVisible(true);
        }
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));

        JPanel targetBar = new JPanel(new BorderLayout());
        targetBar.setBackground(new Color(26, 26, 38));
        targetBar.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));

        targetLabel = new JLabel("Public Room");
        targetLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        targetLabel.setForeground(new Color(100, 200, 100));
        targetBar.add(targetLabel, BorderLayout.WEST);

        publicButton = new JButton("Public");
        publicButton.setFont(new Font("Segoe UI", Font.BOLD, 11));
        publicButton.setBackground(new Color(50, 120, 70));
        publicButton.setForeground(Color.WHITE);
        publicButton.setFocusPainted(false);
        publicButton.setBorder(BorderFactory.createEmptyBorder(3, 14, 3, 14));
        publicButton.setVisible(false);
        publicButton.addActionListener(e -> {
            privateTarget = null;
            usersList.clearSelection();
            updateTargetDisplay();
            inputField.requestFocus();
        });
        targetBar.add(publicButton, BorderLayout.EAST);

        panel.add(targetBar, BorderLayout.NORTH);

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setBackground(BG_DARK);
        inputRow.setBorder(BorderFactory.createEmptyBorder(8, 12, 12, 12));

        panel.add(inputRow, BorderLayout.CENTER);

        inputField = new JTextField();
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        inputField.setBackground(INPUT_DARK);
        inputField.setForeground(TEXT_LIGHT);
        inputField.setCaretColor(TEXT_LIGHT);
        inputField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(INPUT_BORDER),
            BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));
        inputField.setEnabled(false);
        inputField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    sendMessage();
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                if (client != null && client.isConnected()) {
                    long now = System.currentTimeMillis();
                    if (now - lastTypingSent > Constants.TYPING_DEBOUNCE_MS) {
                        client.sendTypingIndicator();
                        lastTypingSent = now;
                    }
                }
            }
        });
        inputRow.add(inputField, BorderLayout.CENTER);

        sendButton = new JButton("Send");
        sendButton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        sendButton.setBackground(ACCENT);
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        sendButton.setEnabled(false);
        sendButton.addActionListener(e -> sendMessage());
        inputRow.add(sendButton, BorderLayout.EAST);

        return panel;
    }

    public void showLoginDialog() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(BG_DARK);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);

        JLabel iconLabel = new JLabel("Real-Time Chat");
        iconLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        iconLabel.setForeground(ACCENT);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(iconLabel, gbc);

        JLabel subtitleLabel = new JLabel("Enter your credentials to connect");
        subtitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitleLabel.setForeground(GRAY_TEXT);
        gbc.gridy = 1; gbc.insets = new Insets(0, 6, 12, 6);
        panel.add(subtitleLabel, gbc);

        gbc.gridwidth = 1; gbc.insets = new Insets(6, 6, 6, 6);

        JLabel userLabel = new JLabel("Username:");
        userLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        userLabel.setForeground(TEXT_LIGHT);
        gbc.gridx = 0; gbc.gridy = 2; gbc.anchor = GridBagConstraints.EAST;
        panel.add(userLabel, gbc);

        JTextField userField = new JTextField(15);
        userField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        userField.setBackground(INPUT_DARK);
        userField.setForeground(TEXT_LIGHT);
        userField.setCaretColor(TEXT_LIGHT);
        userField.setBorder(BorderFactory.createLineBorder(INPUT_BORDER));
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST;
        panel.add(userField, gbc);

        JLabel hostLabel = new JLabel("Host:");
        hostLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        hostLabel.setForeground(TEXT_LIGHT);
        gbc.gridx = 0; gbc.gridy = 3; gbc.anchor = GridBagConstraints.EAST;
        panel.add(hostLabel, gbc);

        JTextField hostField = new JTextField(host, 15);
        hostField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        hostField.setBackground(INPUT_DARK);
        hostField.setForeground(TEXT_LIGHT);
        hostField.setCaretColor(TEXT_LIGHT);
        hostField.setBorder(BorderFactory.createLineBorder(INPUT_BORDER));
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST;
        panel.add(hostField, gbc);

        JLabel portLabel = new JLabel("Port:");
        portLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        portLabel.setForeground(TEXT_LIGHT);
        gbc.gridx = 0; gbc.gridy = 4; gbc.anchor = GridBagConstraints.EAST;
        panel.add(portLabel, gbc);

        JTextField portField = new JTextField(String.valueOf(port), 15);
        portField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        portField.setBackground(INPUT_DARK);
        portField.setForeground(TEXT_LIGHT);
        portField.setCaretColor(TEXT_LIGHT);
        portField.setBorder(BorderFactory.createLineBorder(INPUT_BORDER));
        gbc.gridx = 1; gbc.anchor = GridBagConstraints.WEST;
        panel.add(portField, gbc);

        int result = JOptionPane.showConfirmDialog(null, panel, "Connect to Chat Server",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result == JOptionPane.OK_OPTION) {
            String inputUsername = userField.getText().trim();
            String inputHost = hostField.getText().trim();
            String inputPort = portField.getText().trim();

            if (!Utils.isValidUsername(inputUsername)) {
                JOptionPane.showMessageDialog(this,
                    "Username must be 2-20 alphanumeric characters.",
                    "Invalid Username", JOptionPane.ERROR_MESSAGE);
                showLoginDialog();
                return;
            }

            int p = Utils.parsePort(inputPort, Constants.DEFAULT_PORT);
            connectToServer(inputHost, p, inputUsername);
        } else {
            System.exit(0);
        }
    }

    private void connectToServer(String host, int port, String username) {
        this.username = username;
        this.client = new Client(this);

        try {
            client.connect(host, port, username);
            setTitle("Chat Client - " + username);
            statusLabel.setText("Connected");
            statusLabel.setForeground(GREEN);
            inputField.setEnabled(true);
            sendButton.setEnabled(true);
            inputField.requestFocus();
            reconnectButton.setVisible(false);
            appendSystemMessage("Connected to server as " + username);
            setVisible(true);
        } catch (Exception e) {
            statusLabel.setText("Connection failed");
            statusLabel.setForeground(RED);
            JOptionPane.showMessageDialog(this,
                "Failed to connect: " + e.getMessage(),
                "Connection Error", JOptionPane.ERROR_MESSAGE);
            showLoginDialog();
        }
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        if (client != null && client.isConnected()) {
            if (privateTarget != null) {
                client.sendChatMessage("@" + privateTarget + " " + text);
            } else {
                client.sendChatMessage(text);
            }
            inputField.setText("");
            inputField.requestFocus();
            lastTypingSent = 0;
        }
    }

    private void attemptReconnect() {
        if (reconnector != null) {
            reconnector.stop();
        }
        reconnector = new ReconnectionManager(client, host, port, username,
            status -> SwingUtilities.invokeLater(() -> {
                statusLabel.setText(status);
                appendSystemMessage(status);
            }));
        reconnector.start();
    }

    private void setupTypingClearTimer() {
        typingClearTimer = new Timer(Constants.TYPING_CLEAR_MS, e -> {
            long now = System.currentTimeMillis();
            typingUsers.entrySet().removeIf(entry ->
                now - entry.getValue() > Constants.TYPING_CLEAR_MS);
            updateTypingLabel();
        });
        typingClearTimer.start();
    }

    private void updateTypingLabel() {
        if (typingUsers.isEmpty()) {
            typingLabel.setText(" ");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String user : typingUsers.keySet()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(user);
            }
            sb.append(typingUsers.size() == 1 ? " is typing..." : " are typing...");
            typingLabel.setText(sb.toString());
        }
    }

    @Override
    public void onMessageReceived(Message msg) {
        SwingUtilities.invokeLater(() -> {
            switch (msg.getType()) {
                case CHAT:
                    appendChatMessage(msg);
                    break;
                case SYSTEM:
                    appendSystemMessage(msg.getContent());
                    break;
                case PRIVATE:
                    appendPrivateMessage(msg);
                    break;
                case ERROR:
                    appendErrorMessage(msg.getContent());
                    break;
                case TYPING:
                    if (!msg.getSender().equals(username)) {
                        typingUsers.put(msg.getSender(), System.currentTimeMillis());
                        updateTypingLabel();
                    }
                    break;
                default:
                    break;
            }
        });
    }

    @Override
    public void onConnectionStatusChanged(boolean connected) {
        SwingUtilities.invokeLater(() -> {
            if (connected) {
                statusLabel.setText("Connected");
                statusLabel.setForeground(GREEN);
                inputField.setEnabled(true);
                sendButton.setEnabled(true);
                reconnectButton.setVisible(false);
            } else {
                statusLabel.setText("Disconnected");
                statusLabel.setForeground(RED);
                inputField.setEnabled(false);
                sendButton.setEnabled(false);
                reconnectButton.setVisible(true);
                appendSystemMessage("Connection lost. Click Reconnect to try again.");

                if (reconnector == null || !reconnector.isActive()) {
                    reconnector = new ReconnectionManager(client, host, port, username,
                        status -> SwingUtilities.invokeLater(() -> {
                            statusLabel.setText(status);
                        }));
                }
            }
        });
    }

    @Override
    public void onUsersListUpdated(List<String> users) {
        SwingUtilities.invokeLater(() -> {
            usersModel.clear();
            for (String user : users) {
                usersModel.addElement(user);
            }
            userCountLabel.setText(String.valueOf(users.size()));
        });
    }

    private void appendChatMessage(Message msg) {
        try {
            Style style = chatDoc.addStyle("chat", null);
            StyleConstants.setFontFamily(style, "Segoe UI");
            StyleConstants.setFontSize(style, 14);

            String timestamp = "[" + msg.getTimestamp() + "] ";
            appendStyled(timestamp, GRAY_TEXT, 11, false);

            String sender = msg.getSender() + ": ";
            Color senderColor = getSenderColor(msg.getSender());
            appendStyled(sender, senderColor, 14, true);

            String content = msg.getContent() + "\n";
            appendStyled(content, TEXT_LIGHT, 14, false);
        } catch (Exception ignored) {}
    }

    private void appendPrivateMessage(Message msg) {
        try {
            String timestamp = "[" + msg.getTimestamp() + "] ";
            appendStyled(timestamp, GRAY_TEXT, 11, false);

            String header;
            if (msg.getSender().equals(username)) {
                header = "[To " + msg.getRecipient() + "] ";
            } else {
                header = "[Private from " + msg.getSender() + "] ";
            }
            appendStyled(header, YELLOW, 12, true);

            String content = msg.getContent() + "\n";
            appendStyled(content, YELLOW, 13, false);
        } catch (Exception ignored) {}
    }

    private void appendSystemMessage(String content) {
        try {
            String ts = "[" + java.time.LocalTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")) + "] ";
            appendStyled(ts, GRAY_TEXT, 10, false);
            appendStyled(content + "\n", new Color(120, 140, 180), 12, true);
        } catch (Exception ignored) {}
    }

    private void appendErrorMessage(String content) {
        try {
            appendStyled("! " + content + "\n", RED, 13, true);
        } catch (Exception ignored) {}
    }

    private void appendStyled(String text, Color color, int size, boolean bold) throws BadLocationException {
        Style style = chatDoc.addStyle("dynamic", null);
        StyleConstants.setForeground(style, color);
        StyleConstants.setFontSize(style, size);
        StyleConstants.setBold(style, bold);
        StyleConstants.setFontFamily(style, "Segoe UI");

        int len = chatDoc.getLength();
        if (len > 100000) {
            chatDoc.remove(0, 50000);
        }
        chatDoc.insertString(chatDoc.getLength(), text, style);
        chatPane.setCaretPosition(chatDoc.getLength());
    }

    private Color getSenderColor(String sender) {
        int hash = sender.hashCode();
        float hue = (hash & 0xFFFF) / 65535.0f;
        return Color.getHSBColor(hue, 0.5f, 0.8f);
    }

}
