package com.kindinject.client.event;

/** A keyboard event from the game's real key handler. Key codes are version native (LWJGL2 / GLFW). */
public final class KeyEvent extends InputEvent {
    public static final int RELEASE = 0, PRESS = 1, REPEAT = 2;
    private final int key;
    private final int action;

    public KeyEvent(int key, int action) {
        super(Type.KEYBOARD);
        this.key = key;
        this.action = action;
    }

    public int key() { return key; }
    public int action() { return action; }
    public boolean isPress() { return action == PRESS; }
}
