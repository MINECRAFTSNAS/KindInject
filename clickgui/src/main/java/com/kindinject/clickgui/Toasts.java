package com.kindinject.clickgui;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Small in-game notifications: status icon, short title, one-line description, slide-in
 * animation, auto dismiss. Drawn in the bottom-right corner, stacking upwards: away from the
 * crosshair, hotbar, chat (bottom-left) and Minecraft's own toasts (top-right). Thread safe: toasts may be posted from any thread.
 */
public final class Toasts {
    public enum Kind { SUCCESS, ERROR, INFO }

    public static final long LIFE_NANOS = 2_600_000_000L;
    static final long IN_NANOS = Tween.OPEN * 1_000_000L, OUT_NANOS = 200_000_000L;
    public static final int MAX = 3;

    public static final class Toast {
        public final Kind kind;
        public final String title, message;
        long start = -1;

        Toast(Kind kind, String title, String message) {
            this.kind = kind;
            this.title = title;
            this.message = message;
        }
    }

    private final Theme theme;
    private final List<Toast> toasts = new ArrayList<Toast>();

    public Toasts(Theme theme) { this.theme = theme; }

    public synchronized void post(Kind kind, String title, String message) {
        toasts.add(new Toast(kind, title, message));
        while (toasts.size() > MAX) toasts.remove(0);
    }

    public synchronized List<Toast> active() { return new ArrayList<Toast>(toasts); }

    public synchronized boolean isEmpty() { return toasts.isEmpty(); }

    public synchronized void render(Canvas c, long now) { render(c, now, false); }

    /**
     * @param overGui true while the ClickGUI is open: the hotbar is not interactive then, so the
     *                toasts sit at the very bottom, below the window, instead of above the hotbar
     */
    public synchronized void render(Canvas c, long now, boolean overGui) {
        if (toasts.isEmpty()) return;
        Theme t = theme;
        int fh = c.fontHeight();
        // keep clear of the hotbar / health / hunger area when the screen is too narrow for both
        int widest = 120;
        for (Toast tt : toasts) widest = Math.max(widest, Math.max(c.textWidth(tt.title), c.textWidth(tt.message)) + 36);
        widest = Math.min(widest, Math.max(120, c.width() / 2));
        boolean overlapsHud = !overGui && c.width() - 6 - widest < c.width() / 2 + 91 + 4;
        int y = c.height() - (overGui ? 3 : 6) - (overlapsHud ? 52 : 0);
        Iterator<Toast> it = toasts.iterator();
        while (it.hasNext()) {
            Toast toast = it.next();
            if (toast.start < 0) toast.start = now;
            long age = now - toast.start;
            if (age > LIFE_NANOS + OUT_NANOS) { it.remove(); continue; }
            float in = Math.min(1f, age / (float) IN_NANOS);
            float out = age > LIFE_NANOS ? 1f - (age - LIFE_NANOS) / (float) OUT_NANOS : 1f;
            float a = Tween.ease(in) * Math.max(0f, out);
            int hh = c.fontHeight() * 2 + 10;
            y -= Math.round((hh + 4) * Math.min(1f, a + 0.3f));
            int w = Math.max(c.textWidth(toast.title), c.textWidth(toast.message)) + 36;
            w = Math.min(Math.max(w, 120), Math.max(120, c.width() / 2));
            int h = fh * 2 + 10;
            int slide = Math.round((1f - Tween.ease(in)) * 24);
            int x2 = c.width() - 6 + slide, x1 = x2 - w;
            float old = c.setAlpha(a);
            int accent = toast.kind == Kind.SUCCESS ? t.success : toast.kind == Kind.ERROR ? t.error : t.secondary;
            c.shadow(x1, y, x2, y + h, 5, 4, t.shadow);
            c.round(x1, y, x2, y + h, 5, Theme.withAlpha(t.panel, 0xF2));
            c.outline(x1, y, x2, y + h, 5, t.border);
            c.roundSide(x1, y, x1 + 3, y + h, 2, accent, true);
            int ic = y + h / 2;
            c.circle(x1 + 15, ic, 7, Theme.withAlpha(accent, 0x40));
            c.icon(toast.kind == Kind.SUCCESS ? "check" : toast.kind == Kind.ERROR ? "error" : "info", x1 + 10, ic - 5, 1, accent);
            String msg = c.ellipsize(toast.message, w - 34);
            c.text(toast.title, x1 + 27, y + 5, t.text, false);
            c.text(msg, x1 + 27, y + 6 + fh, t.textSecondary, false);
            c.setAlpha(old);
        }
    }
}
