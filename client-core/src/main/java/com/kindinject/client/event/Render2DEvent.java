package com.kindinject.client.event;

/** Posted after the in-game HUD is rendered. {@code graphics} is GuiGraphics on 1.21.11, null on 1.8.9. */
public final class Render2DEvent extends Event {
    private final Object graphics;
    private final Object renderer;

    public Render2DEvent(Object graphics, Object renderer) {
        this.graphics = graphics;
        this.renderer = renderer;
    }

    public Object graphics() { return graphics; }

    /** A {@code com.kindinject.clickgui.GuiRenderer} bound to this frame, or null. */
    public Object renderer() { return renderer; }
}
