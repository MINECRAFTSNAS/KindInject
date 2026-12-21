package com.kindinject.adapter.v189;

import com.kindinject.client.input.Keys;

/** LWJGL 2 keyboard codes used by 1.8.9 (org.lwjgl.input.Keyboard) and their portable (GLFW) codes. */
public final class Minecraft189Input {
    private Minecraft189Input() {}

    public static final int KEY_ESCAPE = 1;
    public static final int KEY_RSHIFT = 54;

    private static final int[] TO_GLFW = new int[256];

    static {
        java.util.Arrays.fill(TO_GLFW, Keys.NONE);
        map(1, Keys.ESCAPE);
        for (int i = 1; i <= 9; i++) map(1 + i, Keys.N0 + i);   // KEY_1..KEY_9 = 2..10
        map(11, Keys.N0);
        map(12, Keys.MINUS); map(13, Keys.EQUAL); map(14, Keys.BACKSPACE); map(15, Keys.TAB);
        String row1 = "QWERTYUIOP", row2 = "ASDFGHJKL", row3 = "ZXCVBNM";
        for (int i = 0; i < row1.length(); i++) map(16 + i, row1.charAt(i));
        map(26, Keys.LBRACKET); map(27, Keys.RBRACKET); map(28, Keys.ENTER); map(29, Keys.LEFT_CONTROL);
        for (int i = 0; i < row2.length(); i++) map(30 + i, row2.charAt(i));
        map(39, Keys.SEMICOLON); map(40, Keys.APOSTROPHE); map(41, Keys.GRAVE); map(42, Keys.LEFT_SHIFT); map(43, Keys.BACKSLASH);
        for (int i = 0; i < row3.length(); i++) map(44 + i, row3.charAt(i));
        map(51, Keys.COMMA); map(52, Keys.PERIOD); map(53, Keys.SLASH); map(54, Keys.RIGHT_SHIFT);
        map(56, Keys.LEFT_ALT); map(57, Keys.SPACE); map(58, Keys.CAPS_LOCK);
        for (int i = 0; i < 10; i++) map(59 + i, Keys.F1 + i);   // F1..F10
        map(87, Keys.F1 + 10); map(88, Keys.F1 + 11);
        map(71, Keys.KP_0 + 7); map(72, Keys.KP_0 + 8); map(73, Keys.KP_0 + 9);
        map(75, Keys.KP_0 + 4); map(76, Keys.KP_0 + 5); map(77, Keys.KP_0 + 6);
        map(79, Keys.KP_0 + 1); map(80, Keys.KP_0 + 2); map(81, Keys.KP_0 + 3);
        map(82, Keys.KP_0); map(83, Keys.KP_DECIMAL); map(156, Keys.KP_ENTER);
        map(157, Keys.RIGHT_CONTROL); map(184, Keys.RIGHT_ALT);
        map(199, Keys.HOME); map(200, Keys.UP); map(201, Keys.PAGE_UP); map(203, Keys.LEFT); map(205, Keys.RIGHT);
        map(207, Keys.END); map(208, Keys.DOWN); map(209, Keys.PAGE_DOWN); map(210, Keys.INSERT); map(211, Keys.DELETE);
    }

    private static void map(int lwjgl, int glfw) { TO_GLFW[lwjgl] = glfw; }

    private static void map(int lwjgl, char letter) { TO_GLFW[lwjgl] = letter; }

    /** LWJGL 2 key code to portable (GLFW) code, -1 when unknown. */
    public static int toPortable(int lwjgl) { return lwjgl >= 0 && lwjgl < TO_GLFW.length ? TO_GLFW[lwjgl] : Keys.NONE; }

    /**
     * The key hook passes {@code action} = Keyboard.getEventKeyState() (1 down / 0 up) and
     * {@code event} = boxed Keyboard.getEventKey(). LWJGL 2 reports repeats as further "down" events
     * only when repeat is enabled; the ClickGUI manager debounces them.
     */
    public static int[] decode(int action, Object event) {
        if (!(event instanceof Integer)) return null;
        int key = (Integer) event;
        if (key <= 0) return null;
        return new int[] { key, action == 0 ? 0 : 1 };
    }
}
