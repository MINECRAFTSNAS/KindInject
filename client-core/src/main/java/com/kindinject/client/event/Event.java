package com.kindinject.client.event;

/** Base class for all client events. Events are only posted from real game hooks. */
public abstract class Event {
    private boolean cancelled;

    public boolean isCancelled() { return cancelled; }

    public void cancel() { cancelled = true; }
}
