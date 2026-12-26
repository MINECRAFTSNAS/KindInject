package com.kindinject.bridge;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Static entry points called from transformed Minecraft methods.
 * <p>
 * Every call is guarded: an exception in client code is reported and never propagates into the
 * game. A hook that keeps failing is disabled after {@link #MAX_ERRORS} errors.
 */
public final class HookBridge {
    public static final String INTERNAL_NAME = "com/kindinject/bridge/HookBridge";
    public static final int MAX_ERRORS = 25;

    private static volatile HookListener listener;
    private static final ConcurrentHashMap<String, AtomicInteger> errors = new ConcurrentHashMap<String, AtomicInteger>();
    private static final ConcurrentHashMap<String, AtomicInteger> calls = new ConcurrentHashMap<String, AtomicInteger>();

    private HookBridge() {}

    public static void install(HookListener l) { listener = l; errors.clear(); }

    public static void uninstall() { listener = null; }

    public static boolean installed() { return listener != null; }

    /** How many times a hook has fired (diagnostics / verification). */
    public static int callCount(String hook) {
        AtomicInteger c = calls.get(hook);
        return c == null ? 0 : c.get();
    }

    private static HookListener enter(String hook) {
        HookListener l = listener;
        if (l == null) return null;
        AtomicInteger e = errors.get(hook);
        if (e != null && e.get() >= MAX_ERRORS) return null;
        AtomicInteger c = calls.get(hook);
        if (c == null) { calls.putIfAbsent(hook, new AtomicInteger()); c = calls.get(hook); }
        c.incrementAndGet();
        return l;
    }

    private static void fail(String hook, Throwable t) {
        AtomicInteger e = errors.get(hook);
        if (e == null) { errors.putIfAbsent(hook, new AtomicInteger()); e = errors.get(hook); }
        int n = e.incrementAndGet();
        HookListener l = listener;
        if (l != null && (n == 1 || n == MAX_ERRORS)) {
            try { l.onHookError(hook, t, n >= MAX_ERRORS); } catch (Throwable ignored) { /* never break the game */ }
        }
    }

    // ---- world / input hooks --------------------------------------------------------------

    public static void onTick() {
        HookListener l = enter("tick");
        if (l != null) try { l.onTick(); } catch (Throwable t) { fail("tick", t); }
    }

    public static void onKey(int action, Object event) {
        HookListener l = enter("key");
        if (l != null) try { l.onKey(action, event); } catch (Throwable t) { fail("key", t); }
    }

    public static void onRender2D(Object graphics) {
        HookListener l = enter("render2d");
        if (l != null) try { l.onRender2D(graphics); } catch (Throwable t) { fail("render2d", t); }
    }

    // HUD hooks that need a local of the hooked method: the HEAD hook stores it, the TAIL hook
    // (which must not read locals, see InsertCallHook) uses the stored value. Render thread only.
    private static Object pendingGraphics;

    public static void onRender2DBegin(Object graphics) { pendingGraphics = graphics; }

    public static void onRender2DEnd() {
        Object g = pendingGraphics;
        pendingGraphics = null;
        onRender2D(g);
    }

    public static void onRender3D() {
        HookListener l = enter("render3d");
        if (l != null) try { l.onRender3D(); } catch (Throwable t) { fail("render3d", t); }
    }

    /**
     * Called at the head of the game's "send chat line" method.
     * @return true when the client consumed the line and the game must not send it
     */
    public static boolean onChatSend(String message) {
        HookListener l = enter("chat");
        if (l != null) try { return l.onChatSend(message); } catch (Throwable t) { fail("chat", t); }
        return false;
    }

    // ---- generated ClickGUI screen callbacks ----------------------------------------------

    public static void screenRender(Object screen, Object graphics, int mx, int my, float pt) {
        HookListener l = enter("screen.render");
        if (l != null) try { l.screenRender(screen, graphics, mx, my, pt); } catch (Throwable t) { fail("screen.render", t); }
    }

    public static boolean screenMouseClicked(Object screen, double x, double y, int button) {
        HookListener l = enter("screen.click");
        if (l != null) try { return l.screenMouseClicked(screen, x, y, button); } catch (Throwable t) { fail("screen.click", t); }
        return false;
    }

    public static boolean screenMouseReleased(Object screen, double x, double y, int button) {
        HookListener l = enter("screen.release");
        if (l != null) try { return l.screenMouseReleased(screen, x, y, button); } catch (Throwable t) { fail("screen.release", t); }
        return false;
    }

    public static boolean screenMouseDragged(Object screen, double x, double y, int button) {
        HookListener l = enter("screen.drag");
        if (l != null) try { return l.screenMouseDragged(screen, x, y, button); } catch (Throwable t) { fail("screen.drag", t); }
        return false;
    }

    public static boolean screenKey(Object screen, int key, char ch) {
        HookListener l = enter("screen.key");
        if (l != null) try { return l.screenKey(screen, key, ch); } catch (Throwable t) { fail("screen.key", t); }
        return false;
    }

    public static boolean screenScroll(Object screen, double x, double y, double amount) {
        HookListener l = enter("screen.scroll");
        if (l != null) try { return l.screenScrolled(screen, x, y, amount); } catch (Throwable t) { fail("screen.scroll", t); }
        return false;
    }

    public static boolean screenChar(Object screen, int codepoint) {
        HookListener l = enter("screen.char");
        if (l != null) try { return l.screenChar(screen, codepoint); } catch (Throwable t) { fail("screen.char", t); }
        return false;
    }

    public static boolean screenPauses(Object screen) {
        HookListener l = enter("screen.pause");
        if (l != null) try { return l.screenPauses(screen); } catch (Throwable t) { fail("screen.pause", t); }
        return false;
    }

    public static void screenClosed(Object screen) {
        HookListener l = enter("screen.close");
        if (l != null) try { l.screenClosed(screen); } catch (Throwable t) { fail("screen.close", t); }
    }

    public static final ThreadLocal<Boolean> BYPASS = new ThreadLocal<Boolean>(){
        protected Boolean initialValue() {
            return Boolean.FALSE;
        }
    };

    public static void beginBypass() {
        BYPASS.set(Boolean.TRUE);
    }

    public static void endBypass() {
        BYPASS.set(Boolean.FALSE);
    }

    public static boolean onPacketSend(Object packet) {
        if (BYPASS.get()) return false;   // bypass 期间直接放行
        HookListener l = enter("packet.send");
        if (l != null) try { return l.onPacketSend(packet); } catch (Throwable t) { fail("packet.send", t); }
        return false;
    }
}
