package server;

import common.Constants;

import common.Utils;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.LinkedList;
import java.util.List;

public class ServerGUI extends JFrame {

    private final Server server;
    private JTextPane logPane;
    private StyledDocument logDoc;
    private JLabel statusLabel;
    private JLabel clientsLabel;
    private JLabel uptimeLabel;
    private JLabel messagesLabel;
    private JButton startStopButton;
    private JTextField portField;
    private final List<String> onlineUsers;
    private final DefaultListModel<String> usersListModel;
    private volatile boolean started;

    private static final Color BG_DARK = new Color(18, 18, 28);
    private static final Color PANEL_DARK = new Color(24, 24, 36);
    private static final Color TEXT_LIGHT = new Color(200, 200, 210);
    private static final Color ACCENT = new Color(205, 90, 120);
    private static final Color GREEN = new Color(80, 200, 120);
    private static final Color RED = new Color(220, 80, 80);

    public ServerGUI(Server server) {
        this.server = server;
        this.onlineUsers = new LinkedList<>();
        this.usersListModel = new DefaultListModel<>();

        setTitle("Chat Server Control Panel");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null);
        setIconImage(createIcon());

        applyDarkTheme();
        initComponents();

        ServerLogger.addCallback(logLine -> {
            SwingUtilities.invokeLater(() -> appendLog(logLine));
        });

        Timer statsTimer = new Timer(2000, e -> updateStats());
        statsTimer.start();
    }

    private void applyDarkTheme() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        UIManager.put("Panel.background", BG_DARK);
        UIManager.put("OptionPane.background", BG_DARK);
        UIManager.put("TextField.background", new Color(30, 30, 44));
        UIManager.put("TextField.foreground", TEXT_LIGHT);
        UIManager.put("TextField.caretForeground", TEXT_LIGHT);
        UIManager.put("TextArea.background", new Color(24, 24, 36));
        UIManager.put("TextArea.foreground", TEXT_LIGHT);
        UIManager.put("Label.foreground", TEXT_LIGHT);
        UIManager.put("Button.background", new Color(50, 50, 70));
        UIManager.put("Button.foreground", TEXT_LIGHT);
    }

    private void initComponents() {
        setLayout(new BorderLayout());

        add(createTopPanel(), BorderLayout.NORTH);
        add(createCenterPanel(), BorderLayout.CENTER);
        add(createBottomPanel(), BorderLayout.SOUTH);
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));

        JLabel title = new JLabel("CHAT SERVER CONTROL PANEL");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(ACCENT);
        panel.add(title, BorderLayout.WEST);

        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 0));
        statusPanel.setOpaque(false);

        statusLabel = new JLabel("STOPPED");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        statusLabel.setForeground(RED);
        statusPanel.add(statusLabel);

        JLabel portLabel = new JLabel("Port:");
        portLabel.setForeground(TEXT_LIGHT);
        statusPanel.add(portLabel);

        portField = new JTextField(String.valueOf(Constants.DEFAULT_PORT), 6);
        portField.setFont(new Font("Consolas", Font.PLAIN, 13));
        portField.setBackground(new Color(30, 30, 44));
        portField.setForeground(TEXT_LIGHT);
        portField.setCaretColor(TEXT_LIGHT);
        portField.setBorder(BorderFactory.createLineBorder(new Color(60, 60, 80)));
        statusPanel.add(portField);

        panel.add(statusPanel, BorderLayout.EAST);
        return panel;
    }

    private JPanel createCenterPanel() {
        JPanel mainPanel = new JPanel(new GridLayout(1, 2, 5, 0));
        mainPanel.setBackground(BG_DARK);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 5, 10));

        mainPanel.add(createLogPanel());
        mainPanel.add(createRightPanel());

        return mainPanel;
    }

    private JPanel createLogPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(PANEL_DARK);
        panel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(60, 60, 80)),
            "Server Log",
            javax.swing.border.TitledBorder.LEFT,
            javax.swing.border.TitledBorder.TOP,
            new Font("Segoe UI", Font.BOLD, 12),
            ACCENT
        ));

        logPane = new JTextPane();
        logPane.setEditable(false);
        logPane.setBackground(new Color(18, 18, 28));
        logPane.setFont(new Font("Consolas", Font.PLAIN, 12));
        logDoc = logPane.getStyledDocument();

        StyleContext sc = new StyleContext();
        Style defaultStyle = sc.addStyle("default", null);
        StyleConstants.setForeground(defaultStyle, TEXT_LIGHT);

        JScrollPane scrollPane = new JScrollPane(logPane);
        scrollPane.getViewport().setBackground(new Color(18, 18, 28));
        scrollPane.setBorder(null);
        panel.add(scrollPane, BorderLayout.CENTER);

        appendLog("[SERVER] Application started. Click 'Start Server' to begin.");
        return panel;
    }

    private JPanel createRightPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(PANEL_DARK);
        panel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(60, 60, 80)),
            "Statistics & Users",
            javax.swing.border.TitledBorder.LEFT,
            javax.swing.border.TitledBorder.TOP,
            new Font("Segoe UI", Font.BOLD, 12),
            ACCENT
        ));

        JPanel statsPanel = new JPanel(new GridLayout(4, 1, 0, 8));
        statsPanel.setBackground(PANEL_DARK);
        statsPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        clientsLabel = createStatLabel("Connected Clients: 0");
        uptimeLabel = createStatLabel("Uptime: 0d 0h 0m 0s");
        messagesLabel = createStatLabel("Total Messages: 0");

        statsPanel.add(clientsLabel);
        statsPanel.add(uptimeLabel);
        statsPanel.add(messagesLabel);

        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Server Idle");
        progressBar.setBackground(new Color(30, 30, 44));
        progressBar.setForeground(ACCENT);
        progressBar.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        statsPanel.add(progressBar);

        panel.add(statsPanel, BorderLayout.NORTH);
        return panel;
    }

    private JLabel createStatLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        label.setForeground(TEXT_LIGHT);
        return label;
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(BG_DARK);
        panel.setBorder(BorderFactory.createEmptyBorder(5, 10, 10, 10));

        startStopButton = new JButton("START SERVER");
        startStopButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        startStopButton.setBackground(new Color(50, 180, 100));
        startStopButton.setForeground(Color.WHITE);
        startStopButton.setFocusPainted(false);
        startStopButton.setBorder(BorderFactory.createEmptyBorder(10, 30, 10, 30));
        startStopButton.addActionListener(e -> toggleServer());
        panel.add(startStopButton, BorderLayout.CENTER);

        return panel;
    }

    private void toggleServer() {
        if (!started) {
            int port;
            try {
                port = Integer.parseInt(portField.getText().trim());
                if (!Utils.isValidPort(port)) {
                    JOptionPane.showMessageDialog(this,
                        "Port must be between 1024 and 65535.",
                        "Invalid Port", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this,
                    "Please enter a valid port number.",
                    "Invalid Port", JOptionPane.ERROR_MESSAGE);
                return;
            }

            portField.setEnabled(false);
            startStopButton.setText("STOP SERVER");
            startStopButton.setBackground(new Color(200, 70, 70));
            started = true;

            new Thread(() -> {
                Server newServer = new Server(port);
                newServer.setGui(this);
                newServer.start();
            }, "server-main").start();

            appendLog("[SERVER] Starting on port " + port + "...");
        } else {
            startStopButton.setEnabled(false);
            startStopButton.setText("STOPPING...");
            server.stop();
        }
    }

    public void updateStatus(String status) {
        SwingUtilities.invokeLater(() -> {
            switch (status.toUpperCase()) {
                case "RUNNING":
                    statusLabel.setText("RUNNING");
                    statusLabel.setForeground(GREEN);
                    break;
                case "STOPPED":
                    statusLabel.setText("STOPPED");
                    statusLabel.setForeground(RED);
                    startStopButton.setText("START SERVER");
                    startStopButton.setBackground(new Color(50, 180, 100));
                    startStopButton.setEnabled(true);
                    portField.setEnabled(true);
                    started = false;
                    break;
                case "ERROR":
                    statusLabel.setText("ERROR");
                    statusLabel.setForeground(RED);
                    break;
                default:
                    statusLabel.setText(status);
                    break;
            }
        });
    }

    public void updateStats() {
        if (!started) return;
        Metrics m = server.getMetrics();
        clientsLabel.setText("Connected Clients: " + server.getClientCount());
        uptimeLabel.setText("Uptime: " + m.getUptimeFormatted());
        messagesLabel.setText("Total Messages: " + m.getTotalMessages());
    }

    private void appendLog(String message) {
        try {
            int len = logDoc.getLength();
            if (len > 50000) {
                logDoc.remove(0, 25000);
                len = logDoc.getLength();
            }

            Style style = logDoc.addStyle("logStyle", null);
            String timestamp = "";
            String level = "";
            String content = message;

            if (message.startsWith("[") && message.contains("] [")) {
                int firstClose = message.indexOf("]");
                int secondClose = message.indexOf("]", firstClose + 1);
                if (firstClose > 0 && secondClose > firstClose) {
                    timestamp = message.substring(0, firstClose + 1);
                    level = message.substring(firstClose + 1, secondClose + 1);
                    content = message.substring(secondClose + 1).trim();
                }
            }

            Color color = TEXT_LIGHT;
            switch (level) {
                case " [ OK ]":
                    color = GREEN;
                    break;
                case " [WARN]":
                    color = new Color(220, 200, 80);
                    break;
                case " [ERR ]":
                    color = RED;
                    break;
                case " [SYS ]":
                    color = new Color(150, 120, 200);
                    break;
                case " [INFO]":
                    color = new Color(100, 180, 220);
                    break;
            }

            String displayText = message + "\n";
            Color finalColor = color;
            StyleConstants.setForeground(style, finalColor);
            logDoc.insertString(len, displayText, style);
            logPane.setCaretPosition(logDoc.getLength());
        } catch (BadLocationException ignored) {}
    }

    private Image createIcon() {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(ACCENT);
        g.fillRoundRect(4, 4, 24, 24, 8, 8);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, 18));
        g.drawString("C", 10, 24);
        g.dispose();
        return img;
    }

    public static void main(String[] args) {
        java.awt.EventQueue.invokeLater(() -> {
            Server server = new Server(common.Constants.DEFAULT_PORT);
            ServerGUI gui = new ServerGUI(server);
            server.setGui(gui);
            gui.setVisible(true);
        });
    }
}
