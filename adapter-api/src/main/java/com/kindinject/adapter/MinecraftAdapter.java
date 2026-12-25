package com.kindinject.adapter;

import com.kindinject.clickgui.ClickGUIManager;
import com.kindinject.clickgui.GuiRenderer;
import com.kindinject.client.game.GameBridge;
import com.kindinject.common.GameVersion;

/** Version specific integration with a running Minecraft client. */
public interface MinecraftAdapter {

    GameVersion version();

    /** Confirms the running game really is this version (classes + signatures present). */
    boolean detect();

    /** Resolves reflective handles. Must not touch game state that requires the main thread. */
    boolean initialize();

    /** Chat and key access for client code; valid after {@link #initialize()}. */
    GameBridge gameBridge();

    /** True when a world and player are loaded. Main thread only. */
    boolean isInGame();

    /** Current world object (runtime class), or null. Game thread only. */
    Object world();

    /** Current local player object (runtime class), or null. Game thread only. */
    Object player();

    /**
     * Hook ids this adapter leaves out because an optional mapping failed the {@link #detect()} check.
     * Modules that need one of them are marked unavailable.
     */
    default java.util.Set<String> unavailableHooks() { return java.util.Collections.emptySet(); }

    /** Registers this version's hooks with the registry given in the context. */
    void registerHooks();

    /** Mapping table this adapter resolves against the running game. */
    MappingTable mappings();

    /** Called once on the game thread from the first tick: builds the ClickGUI screen class. */
    void initializeOnGameThread(ClickGUIManager manager);

    /**
     * Renderer for the current frame. {@code graphics} is the object the render hook received
     * (GuiGraphics on 1.21.11, null on 1.8.9).
     */
    GuiRenderer renderer(Object graphics);

    /** True when the given object is an instance of this adapter's generated ClickGUI screen. */
    boolean isClickGUIScreen(Object screen);

    /** True when any screen (menu, chat, inventory, title screen) is currently shown. */
    boolean isAnyScreenOpen();

    void openClickGUI();

    void closeClickGUI();

    boolean isClickGUIOpen();

    /** ClickGUI may be toggled only when no other screen (chat, inventory, ...) is open. */
    boolean canToggleClickGUI();

    /** Key code the adapter uses for RIGHT SHIFT in this version's input system. */
    int rightShiftKeyCode();

    /** Translates a version native key code to the portable (GLFW numbered) code; -1 when unknown. */
    int toPortableKey(int nativeKey);

    /** Decodes the raw key hook payload into {keyCode, action(1=press,0=release,2=repeat)} or null. */
    int[] decodeKey(int action, Object event);

    /** Mapping namespace / loader description for diagnostics. */
    String describeEnvironment();

    void shutdown();
}
