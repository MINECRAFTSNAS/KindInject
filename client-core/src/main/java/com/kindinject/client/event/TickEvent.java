package com.kindinject.client.event;

/** Posted at the start of every client tick (Minecraft.runTick / Minecraft.tick). */
public final class TickEvent extends Event {
    private final long tick;
    public TickEvent(long tick) { this.tick = tick; }
    public long tick() { return tick; }
}
