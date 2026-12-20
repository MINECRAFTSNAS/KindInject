package com.kindinject.adapter.v12111;

import com.kindinject.adapter.Reflect;

import java.lang.reflect.Method;

/** GLFW keyboard input of 1.21.11 (KeyboardHandler.keyPress(window, action, KeyEvent)). */
public final class Minecraft12111Input {
    public static final int GLFW_KEY_ESCAPE = 256;
    public static final int GLFW_KEY_RIGHT_SHIFT = 344;
    public static final int GLFW_RELEASE = 0, GLFW_PRESS = 1, GLFW_REPEAT = 2;

    private final Class<?> keyEventClass;
    private final Method key;

    public Minecraft12111Input(Class<?> keyEventClass, Method key) {
        this.keyEventClass = keyEventClass;
        this.key = key;
    }

    public int keyOf(Object keyEvent) { return (Integer) Reflect.call(key, keyEvent); }

    /** @return {glfwKey, action} with GLFW action codes (0 release, 1 press, 2 repeat) */
    public int[] decode(int action, Object event) {
        if (event == null || !keyEventClass.isInstance(event)) return null;
        if (action < GLFW_RELEASE || action > GLFW_REPEAT) return null;
        return new int[] { keyOf(event), action };
    }
}
