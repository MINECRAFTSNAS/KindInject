package com.kindinject.client.event;

/** The local player instance changed (spawn, respawn, leave). Detected on tick. */
public final class PlayerEvent extends Event {
    private final Object previous;
    private final Object current;
    public PlayerEvent(Object previous, Object current) { this.previous = previous; this.current = current; }
    public Object previous() { return previous; }
    public Object current() { return current; }
}
