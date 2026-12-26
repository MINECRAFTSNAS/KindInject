package com.kindinject.bridge;

/** Receiver of calls that the ASM hooks inject into Minecraft code. Implemented by the agent. */
public interface HookListener {
    void onTick();
    void onKey(int action, Object event);
    void onRender2D(Object graphics);
    void onRender3D();

    /** The player is about to send a chat line. @return true to cancel sending it */
    boolean onChatSend(String message);
    boolean onPacketSend(Object packet);

    void screenRender(Object screen, Object graphics, int mouseX, int mouseY, float partialTicks);
    boolean screenMouseClicked(Object screen, double x, double y, int button);
    boolean screenMouseReleased(Object screen, double x, double y, int button);
    boolean screenMouseDragged(Object screen, double x, double y, int button);
    boolean screenKey(Object screen, int keyCode, char typedChar);
    void screenClosed(Object screen);
    /** Whether the ClickGUI screen pauses singleplayer (it follows the screen it was opened over). */
    boolean screenPauses(Object screen);
    /** Mouse wheel; x/y are -1 when the version does not report a position with the event. */
    boolean screenScrolled(Object screen, double x, double y, double amount);
    /** A typed character (1.21.11 CharacterEvent; 1.8.9 delivers characters with screenKey). */
    boolean screenChar(Object screen, int codepoint);

    /** A hook threw; the bridge keeps the game alive and reports here. */
    void onHookError(String hook, Throwable error, boolean disabled);
}
