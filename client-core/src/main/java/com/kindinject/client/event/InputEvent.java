package com.kindinject.client.event;

/** Raw input coming from the game's input system. */
public class InputEvent extends Event {
    public enum Type { KEYBOARD, MOUSE }
    private final Type type;
    public InputEvent(Type type) { this.type = type; }
    public Type type() { return type; }
}
