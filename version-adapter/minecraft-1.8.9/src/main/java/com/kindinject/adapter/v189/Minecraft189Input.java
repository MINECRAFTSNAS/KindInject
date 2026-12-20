package com.kindinject.adapter.v189;

/** LWJGL 2 keyboard codes used by 1.8.9 (org.lwjgl.input.Keyboard). */
public final class Minecraft189Input {
    private Minecraft189Input() {}

    public static final int KEY_ESCAPE = 1;
    public static final int KEY_RSHIFT = 54;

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
