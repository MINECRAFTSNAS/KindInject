package com.kindinject.client.input;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Portable key codes shared by both Minecraft versions. The numbering is GLFW's (what 1.21.11
 * uses natively); the 1.8.9 adapter translates LWJGL 2 codes into it. Config files store the
 * key name, so a binding made in one version works in the other.
 */
public final class Keys {
    private Keys() {}

    public static final int NONE = -1;
    public static final int SPACE = 32, APOSTROPHE = 39, COMMA = 44, MINUS = 45, PERIOD = 46, SLASH = 47;
    public static final int N0 = 48, N9 = 57, SEMICOLON = 59, EQUAL = 61, A = 65, Z = 90;
    public static final int LBRACKET = 91, BACKSLASH = 92, RBRACKET = 93, GRAVE = 96;
    public static final int ESCAPE = 256, ENTER = 257, TAB = 258, BACKSPACE = 259, INSERT = 260, DELETE = 261;
    public static final int RIGHT = 262, LEFT = 263, DOWN = 264, UP = 265, PAGE_UP = 266, PAGE_DOWN = 267, HOME = 268, END = 269;
    public static final int CAPS_LOCK = 280, F1 = 290, F12 = 301, KP_0 = 320, KP_9 = 329, KP_DECIMAL = 330, KP_ENTER = 335;
    public static final int LEFT_SHIFT = 340, LEFT_CONTROL = 341, LEFT_ALT = 342, RIGHT_SHIFT = 344, RIGHT_CONTROL = 345, RIGHT_ALT = 346;

    private static final Map<Integer, String> NAMES = new HashMap<Integer, String>();
    private static final Map<String, Integer> CODES = new HashMap<String, Integer>();

    static {
        for (int c = A; c <= Z; c++) put(c, String.valueOf((char) c));
        for (int c = N0; c <= N9; c++) put(c, String.valueOf((char) c));
        for (int i = 0; i < 12; i++) put(F1 + i, "F" + (i + 1));
        for (int i = 0; i <= 9; i++) put(KP_0 + i, "NUMPAD" + i);
        put(SPACE, "SPACE"); put(APOSTROPHE, "APOSTROPHE"); put(COMMA, "COMMA"); put(MINUS, "MINUS");
        put(PERIOD, "PERIOD"); put(SLASH, "SLASH"); put(SEMICOLON, "SEMICOLON"); put(EQUAL, "EQUAL");
        put(LBRACKET, "LBRACKET"); put(BACKSLASH, "BACKSLASH"); put(RBRACKET, "RBRACKET"); put(GRAVE, "GRAVE");
        put(ESCAPE, "ESCAPE"); put(ENTER, "ENTER"); put(TAB, "TAB"); put(BACKSPACE, "BACKSPACE");
        put(INSERT, "INSERT"); put(DELETE, "DELETE"); put(RIGHT, "RIGHT"); put(LEFT, "LEFT"); put(DOWN, "DOWN");
        put(UP, "UP"); put(PAGE_UP, "PAGEUP"); put(PAGE_DOWN, "PAGEDOWN"); put(HOME, "HOME"); put(END, "END");
        put(CAPS_LOCK, "CAPSLOCK"); put(KP_DECIMAL, "NUMPADDECIMAL"); put(KP_ENTER, "NUMPADENTER");
        put(LEFT_SHIFT, "LSHIFT"); put(LEFT_CONTROL, "LCTRL"); put(LEFT_ALT, "LALT");
        put(RIGHT_SHIFT, "RSHIFT"); put(RIGHT_CONTROL, "RCTRL"); put(RIGHT_ALT, "RALT");
    }

    private static void put(int code, String name) { NAMES.put(code, name); CODES.put(name, code); }

    /** Display / config name, "NONE" for -1, "KEY_<code>" for keys without a name. */
    public static String name(int code) {
        if (code < 0) return "NONE";
        String n = NAMES.get(code);
        return n != null ? n : "KEY_" + code;
    }

    /** Parses what {@link #name} produced (case-insensitive); returns {@link #NONE} when unknown. */
    public static int parse(String name) {
        if (name == null) return NONE;
        String n = name.trim().toUpperCase(Locale.ROOT);
        if (n.isEmpty() || n.equals("NONE")) return NONE;
        Integer c = CODES.get(n);
        if (c != null) return c;
        if (n.startsWith("KEY_")) {
            try { return Integer.parseInt(n.substring(4)); } catch (NumberFormatException ignored) { return NONE; }
        }
        try { return Integer.parseInt(n); } catch (NumberFormatException ignored) { return NONE; }
    }

    /** Keys that must never become a binding (they drive the GUI itself). */
    public static boolean bindable(int code) { return code >= 0 && code != ESCAPE; }
}
