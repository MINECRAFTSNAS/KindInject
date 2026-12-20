package com.kindinject.clickgui;

import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.client.settings.Setting;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns the ClickGUI instance and its open state. Toggle requests coming from the key hook are
 * queued and applied on the next game tick so the screen is never swapped in the middle of input
 * dispatch. A short debounce protects against key repeat / double events.
 */
public final class ClickGUIManager {

    /** Version specific screen operations. */
    public interface ScreenHost {
        void open();
        void close();
        boolean isOpen();
        boolean canOpen();
    }

    public static final long DEBOUNCE_NANOS = 200_000_000L;

    private final ModuleManager modules;
    private final ClickGUI gui;
    private final AtomicBoolean toggleRequested = new AtomicBoolean();
    private volatile ScreenHost host;
    private volatile boolean registered;
    private long lastToggle;

    public ClickGUIManager(ModuleManager modules, Theme theme, String versionLabel) {
        this.modules = modules;
        this.gui = new ClickGUI(modules, theme, versionLabel, new ClickGUI.Actions() {
            public void toggle(Module m) {
                ClickGUIManager.this.modules.toggle(m);
                gui().showToast(m.getName() + " (" + m.getCategory().displayName() + ") " + (m.isEnabled() ? "ON" : "OFF"), System.nanoTime());
            }
            public void settingChanged(Module m, Setting<?> s) {
                gui().showToast(m.getName() + ": " + s.name() + " = " + s.serialize(), System.nanoTime());
            }
            public void close() {
                ScreenHost h = host;
                if (h != null && h.isOpen()) h.close();
            }
        });
    }

    public ClickGUI gui() { return gui; }

    /** Registers the version specific screen host. After this the GUI is usable. */
    public void register(ScreenHost host) {
        this.host = host;
        this.registered = true;
    }

    public boolean isRegistered() { return registered; }

    /** Called from the key hook (any thread). */
    public void requestToggle() { toggleRequested.set(true); }

    /** Called on the game thread every tick. @return true when the GUI was opened or closed */
    public boolean processToggle(long nowNanos) {
        if (!toggleRequested.getAndSet(false)) return false;
        ScreenHost h = host;
        if (h == null) return false;
        if (lastToggle != 0 && nowNanos - lastToggle < DEBOUNCE_NANOS) return false;
        if (h.isOpen()) {
            h.close();
        } else if (h.canOpen()) {
            gui.onOpen();
            h.open();
        } else {
            return false;
        }
        lastToggle = nowNanos;
        return true;
    }

    public boolean isOpen() {
        ScreenHost h = host;
        return h != null && h.isOpen();
    }
}
