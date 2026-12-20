package com.kindinject.bridge;

/** Receiver of calls that the ASM hooks inject into Minecraft code. Implemented by the agent. */
public interface HookListener {
    void onTick();
    void onKey(int action, Object event);
    void onRender2D(Object graphics);
    void onRender3D();

    void screenRender(Object screen, Object graphics, int mouseX, int mouseY, float partialTicks);
    boolean screenMouseClicked(Object screen, double x, double y, int button);
    boolean screenMouseReleased(Object screen, double x, double y, int button);
    boolean screenMouseDragged(Object screen, double x, double y, int button);
    boolean screenKey(Object screen, int keyCode, char typedChar);
    void screenClosed(Object screen);

    /** A hook threw; the bridge keeps the game alive and reports here. */
    void onHookError(String hook, Throwable error, boolean disabled);
}
