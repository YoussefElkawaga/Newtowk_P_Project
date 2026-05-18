package common;

import java.awt.Color;

public final class Constants {

    public static final int DEFAULT_PORT = 747;
    public static final String DEFAULT_HOST = "localhost";
    public static final int BUFFER_SIZE = 8192;
    public static final int RECONNECT_BASE_DELAY_MS = 2000;
    public static final int RECONNECT_MAX_DELAY_MS = 30000;
    public static final String PROTOCOL_END = "---END---";
    public static final String SERVER_NAME = "SERVER";
    public static final String TIME_FORMAT = "HH:mm:ss";
    public static final String DATE_TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";
    public static final String ALL_USERS = "__ALL__";
    public static final int TYPING_DEBOUNCE_MS = 2000;
    public static final int TYPING_CLEAR_MS = 3000;

    public static final Color DARK_BG = new Color(30, 30, 46);
    public static final Color DARK_SECONDARY = new Color(24, 25, 38);
    public static final Color DARK_ACCENT = new Color(205, 90, 120);
    public static final Color DARK_TEXT = new Color(220, 220, 230);
    public static final Color DARK_INPUT_BG = new Color(40, 40, 56);
    public static final Color DARK_USER_BG = new Color(50, 50, 70);
    public static final Color DARK_GREEN = new Color(80, 200, 120);
    public static final Color DARK_RED = new Color(220, 80, 80);
    public static final Color DARK_YELLOW = new Color(220, 200, 80);

    private Constants() {}
}
