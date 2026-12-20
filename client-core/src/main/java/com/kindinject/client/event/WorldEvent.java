package com.kindinject.client.event;

/** The client world instance changed (joined, left or switched dimension). Detected on tick. */
public final class WorldEvent extends Event {
    private final Object previous;
    private final Object current;
    public WorldEvent(Object previous, Object current) { this.previous = previous; this.current = current; }
    public Object previous() { return previous; }
    public Object current() { return current; }
    public boolean isJoin() { return current != null; }
}
