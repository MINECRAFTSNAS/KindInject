package com.kindinject.clickgui;

import com.kindinject.client.config.ConfigManager;
import com.kindinject.client.input.Keys;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.client.settings.Setting;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns the ClickGUI, its toasts and its open state, and connects it to the existing
 * {@link ModuleManager} and {@link ConfigManager}. Open / close requests from key hooks are queued
 * and applied on the next game tick, so a screen is never swapped in the middle of input dispatch
 * or rendering; a short debounce protects against key repeat and double events. Closing plays the
 * fade-out first and removes the screen on the first tick after it finished.
 */
public final class ClickGUIManager {

    /** Version specific screen operations. */
    public interface ScreenHost {
        void open();
        void close();
        boolean isOpen();
        boolean canOpen();

        /**
         * True when the GUI may open over the screen that is showing now (death screen, the
         * survival inventory, the ESC game menu). False with no screen or any other screen.
         */
        default boolean canOpenOverScreen() { return false; }

        /** Draws the screen the GUI was opened over (as a still backdrop, no hover / no input). */
        default void renderBackdrop(Object graphics, float partialTicks) {}

        /** The GUI pauses singleplayer only when the screen it was opened over does (ESC menu). */
        default boolean pausesGame() { return false; }
    }

    public static final long DEBOUNCE_NANOS = 200_000_000L;
    public static final String CLIENT_VERSION = com.kindinject.client.Client.VERSION;

    private final ModuleManager modules;
    private final Toasts toasts;
    private final ClickGUI gui;
    private final AtomicBoolean toggleRequested = new AtomicBoolean();
    private volatile ScreenHost host;
    private volatile boolean registered;
    private volatile ConfigManager config;
    private volatile int guiKey = Keys.RIGHT_SHIFT;
    private volatile String injectionStatus = "Injected";
    private long lastToggle;
    private boolean announcedOpen;

    public ClickGUIManager(ModuleManager modules, Theme theme, String versionLabel) {
        this.modules = modules;
        this.toasts = new Toasts(theme);
        this.gui = new ClickGUI(modules, theme, versionLabel, new ClickGUI.Services() {
            public void toggle(Module m) {
                ClickGUIManager.this.modules.toggle(m);
            }

            public void settingChanged(Module m, Setting<?> s) { /* value already on the module's Setting */ }

            public void requestClose() { ClickGUIManager.this.requestClose(); }




            public int guiKey() { return guiKey; }

            public void setGuiKey(int key) { if (Keys.bindable(key)) guiKey = key; }

            public void toast(Toasts.Kind kind, String title, String message) { toasts.post(kind, title, message); }

            public String clientVersion() { return CLIENT_VERSION; }

            public String injectionStatus() { return injectionStatus; }
        }, toasts);
    }

    public ClickGUI gui() { return gui; }
    public Toasts toasts() { return toasts; }
    public int guiKey() { return guiKey; }
    public void setGuiKey(int key) { if (Keys.bindable(key)) guiKey = key; }
    public void setInjectionStatus(String status) { injectionStatus = status; }

    /** Registers the GUI's own config section (theme, position, size, last category, GUI key). */
    public void attachConfig(ConfigManager config) {
        this.config = config;
        config.addSection(gui.configSection());
        config.snapshot(); // loads every class a save needs (the shutdown hook saves at JVM exit)
    }

    /** Registers the version specific screen host. After this the GUI is usable. */
    public void register(ScreenHost host) {
        this.host = host;
        this.registered = true;
    }

    public boolean isRegistered() { return registered; }

    /** Called from the key hook or the screen (any thread). */
    public void requestToggle() { toggleRequested.set(true); }

    /** Close with the fade-out; the screen is removed by the next ticks. */
    public void requestClose() {
        ScreenHost h = host;
        if (h != null && h.isOpen()) gui.beginClose(System.nanoTime());
    }

    /** Called on the game thread every tick. @return true when the GUI was opened or closed */
    public boolean processToggle(long nowNanos) {
        ScreenHost h = host;
        if (h == null) { toggleRequested.set(false); return false; }
        boolean changed = false;
        if (toggleRequested.getAndSet(false)) {
            if (lastToggle == 0 || nowNanos - lastToggle >= DEBOUNCE_NANOS) {
                if (h.isOpen()) {
                    gui.beginClose(nowNanos);
                    lastToggle = nowNanos;
                    changed = true;
                } else if (h.canOpen()) {
                    gui.onOpen(nowNanos);
                    h.open();
                    lastToggle = nowNanos;
                    changed = true;
                    if (!announcedOpen) {
                        toasts.post(Toasts.Kind.SUCCESS, "CLIENT", "ClickGUI opened successfully.");
                        announcedOpen = true;
                    }
                }
            }
        }
        if (h.isOpen() && gui.closeFinished(nowNanos)) {
            h.close();
            changed = true;
        }
        return changed;
    }

    /** The screen was removed (by the GUI's close or by the game, e.g. death screen). */
    public void onScreenClosed() {
        gui.onClose();
        announcedOpen = false;
        toasts.post(Toasts.Kind.INFO, "CLIENT", "ClickGUI closed.");
    }

    public boolean isOpen() {
        ScreenHost h = host;
        return h != null && h.isOpen();
    }

    /** Called by the generated screen before the GUI draws. */
    public void renderBackdrop(Object graphics, float partialTicks) {
        ScreenHost h = host;
        if (h != null) h.renderBackdrop(graphics, partialTicks);
    }

    public boolean pausesGame() {
        ScreenHost h = host;
        return h != null && h.pausesGame();
    }

    /**
     * Key pressed while a game screen is showing. Only the GUI key acts, and only over the screens
     * the host allows; module key binds stay world-only.
     */
    public void onScreenKey(int portableKey) {
        ScreenHost h = host;
        if (portableKey == guiKey && h != null && h.canOpenOverScreen()) requestToggle();
    }

    /** HUD pass (GUI closed): draws pending toasts. */
    public void renderHud(GuiRenderer r, long now) {
        if (toasts.isEmpty() || isOpen()) return;
        Canvas c = new Canvas().bind(r);
        r.begin();
        try { toasts.render(c, now); } finally { r.end(); }
    }

    /** Key pressed in the world (no screen open). Toggles the GUI or a module bound to the key. */
    public void onWorldKey(int portableKey) {
        if (portableKey == guiKey) { requestToggle(); return; }
        if (portableKey < 0) return;
        for (Module m : modules.all()) {
            if (m.getKeyBind() == portableKey) {
                modules.toggle(m);
                toasts.post(Toasts.Kind.INFO, m.getName(), m.isEnabled() ? "Enabled" : "Disabled");
            }
        }
    }
}
