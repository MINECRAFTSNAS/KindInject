package com.kindinject.clickgui;

import com.kindinject.client.config.ConfigManager;
import com.kindinject.client.config.Json;
import com.kindinject.client.input.Keys;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.client.settings.BooleanSetting;
import com.kindinject.client.settings.ColorSetting;
import com.kindinject.client.settings.KeybindSetting;
import com.kindinject.client.settings.ModeSetting;
import com.kindinject.client.settings.NumberSetting;
import com.kindinject.client.settings.Setting;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Version independent ClickGUI: layout, drawing (through {@link Canvas}), hit testing, scrolling,
 * dragging, settings editors and animations. The version adapters only provide a
 * {@link GuiRenderer} and forward their screen's input callbacks, in GUI-scaled coordinates and
 * portable (GLFW numbered) key codes.
 * <p>
 * Layout: sidebar (brand + five categories) | center (category banner + scrollable module cards,
 * or the settings panel of one module) | right panel (Module Info / Client Information). Configs are managed with the .config command.
 */
public final class ClickGUI {

    /** What the GUI needs from the rest of the client. Implemented by {@link ClickGUIManager}. */
    public interface Services {
        void toggle(Module module);
        void settingChanged(Module module, Setting<?> setting);
        void requestClose();
        int guiKey();
        void setGuiKey(int key);
        void toast(Toasts.Kind kind, String title, String message);
        String clientVersion();
        String injectionStatus();
    }

    /** Old name kept for code written against 0.1.0. */
    public interface Actions extends Services {}

    private static final Object GUI_KEY = new Object();

    private final ModuleManager modules;
    private final Theme theme;
    private final String mcVersion;
    private final Services svc;
    private final Toasts toasts;
    private final Canvas c = new Canvas();

    private final List<Hit> hits = new ArrayList<Hit>();
    private Hit active;

    // ---- state ---------------------------------------------------------------------------
    private Category selected = Category.COMBAT;
    private Module selectedModule;
    private Module settingsModule;

    private int x, y, w, h, sf = 2;
    private boolean placed;
    private float posFx = 0.5f, posFy = 0.5f;
    private int customWpx, customHpx;
    private boolean dragging, resizing;
    private double dragDx, dragDy;
    private int resizeStartW, resizeStartH;
    private double resizeMx, resizeMy;

    private double mouseX = -1, mouseY = -1;
    private long now;

    // ---- animation -------------------------------------------------------------------------
    private final Tween openT = new Tween(0f, Tween.OPEN);
    private final Tween closeT = new Tween(1f, Tween.CLOSE);
    private boolean closing, isOpen;
    private final Tween contentT = new Tween(1f, Tween.CATEGORY);
    private final Tween settingsT = new Tween(1f, Tween.PANEL);
    private final Tween sidebarT = new Tween(0f, Tween.CATEGORY);
    private final Map<String, Tween> hovers = new HashMap<String, Tween>();
    private final Map<Object, Tween> switches = new IdentityHashMap<Object, Tween>();
    private final Map<Category, Scroll> scrolls = new EnumMap<Category, Scroll>(Category.class);
    private final Scroll settingsScroll = new Scroll();
    private final Scroll infoScroll = new Scroll();

    // ---- focus ------------------------------------------------------------------------------
    private Object capture;                 // Module, KeybindSetting or GUI_KEY waiting for a key
    private NumberSetting editing;          // number input with keyboard focus
    private Module editingModule;
    private final StringBuilder editText = new StringBuilder();
    private ModeSetting openDropdown;
    private ColorSetting openColor;
    private float[] colorHsv;               // h, s, v, a of the open color picker

    public ClickGUI(ModuleManager modules, Theme theme, String mcVersion, Services services) {
        this(modules, theme, mcVersion, services, new Toasts(theme));
    }

    public ClickGUI(ModuleManager modules, Theme theme, String mcVersion, Services services, Toasts toasts) {
        this.modules = modules;
        this.theme = theme;
        this.mcVersion = mcVersion;
        this.svc = services;
        this.toasts = toasts;
        for (Category cat : Category.values()) scrolls.put(cat, new Scroll());
        sidebarT.set(selected.ordinal());
    }

    // ---- accessors (tests, config, adapters) ------------------------------------------------

    public Category selected() { return selected; }
    public Module selectedModule() { return selectedModule; }
    public Module settingsModule() { return settingsModule; }
    public int x() { return x; }
    public int y() { return y; }
    public int width() { return w; }
    public int height() { return h; }
    public boolean dragging() { return dragging; }
    public boolean isClosing() { return closing; }
    public Theme theme() { return theme; }
    public Toasts toasts() { return toasts; }
    public boolean capturingKey() { return capture != null; }
    public NumberSetting editing() { return editing; }
    public ModeSetting openDropdown() { return openDropdown; }
    public ColorSetting openColor() { return openColor; }
    public float scroll(Category cat) { return scrolls.get(cat).target; }
    public float maxScroll(Category cat) { return scrolls.get(cat).max; }
    public int lastDrawCalls() { return c.drawCalls(); }

    /**
     * Center of the clickable region named {@code label} in the last drawn frame, or null.
     * Used by tests and by the in-game interaction check.
     */
    public double[] locate(String label) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (label.equals(h.label)) return new double[] { (h.x1 + h.x2) / 2.0, (h.y1 + h.y2) / 2.0, h.x1, h.y1, h.x2, h.y2 };
        }
        return null;
    }

    /** Labels of every clickable region of the last frame (diagnostics). */
    public List<String> labels() {
        List<String> out = new ArrayList<String>();
        for (Hit h : hits) if (h.label != null) out.add(h.label);
        return out;
    }

    public void select(Category cat) {
        if (cat == selected && settingsModule == null) return;
        selected = cat;
        settingsModule = null;
        closePopups();
        contentT.set(0f);
        contentT.target(1f, now);
        sidebarT.target(cat.ordinal(), now);
    }

    public void selectModule(Module m) { selectedModule = m; }

    public void openSettings(Module m) {
        if (m == null || m.getSettings().isEmpty()) return;
        if (!m.isAvailable()) { svc.toast(Toasts.Kind.INFO, m.getName(), "Not available in this game"); return; }
        selectedModule = m;
        settingsModule = m;
        closePopups();
        settingsScroll.reset();
        settingsT.set(0f);
        settingsT.target(1f, now);
    }

    public void closeSettings() {
        if (settingsModule == null) return;
        commitEdit();
        settingsModule = null;
        closePopups();
        contentT.set(0f);
        contentT.target(1f, now);
    }

    /** Re-reads module data (kept for 0.1.0 callers; the GUI reads ModuleManager every frame). */
    public void rebuild() {}

    // ---- open / close ------------------------------------------------------------------------

    public void onOpen() { onOpen(System.nanoTime()); }

    public void onOpen(long t) {
        now = t;
        isOpen = true;
        closing = false;
        openT.set(0f);
        openT.target(1f, t);
        dragging = resizing = false;
        active = null;
        contentT.set(1f);
    }

    /** Starts the fade out; {@link #closeFinished} turns true when the screen may be removed. */
    public void beginClose(long t) {
        if (closing) return;
        commitEdit();
        closePopups();
        capture = null;
        closing = true;
        closeT.set(currentOpen(t));
        closeT.target(0f, t);
    }

    public boolean closeFinished(long t) { return closing && closeT.done(t); }

    /** The screen was removed (by us or by the game). */
    public void onClose() {
        commitEdit();
        closePopups();
        capture = null;
        closing = false;
        isOpen = false;
        dragging = resizing = false;
        active = null;
    }

    private float currentOpen(long t) { return closing ? closeT.value(t) : openT.value(t); }

    public float openProgress(long t) { return currentOpen(t); }

    // ---- layout ------------------------------------------------------------------------------

    private int sbw, rpw, pad = 8, headerH = 22, bannerH;
    private boolean compact;

    void layout(int sw, int sh, int scale) {
        sf = Math.max(1, scale);
        int minW = Math.round(760f / sf), minH = Math.round(480f / sf), maxW = Math.round(1100f / sf), maxH = Math.round(720f / sf);
        int ww = customWpx > 0 ? Math.round(customWpx / (float) sf) : Math.round(sw * 0.78f);
        int hh = customHpx > 0 ? Math.round(customHpx / (float) sf) : Math.round(sh * 0.65f);
        ww = clamp(ww, minW, maxW);
        hh = clamp(hh, minH, maxH);
        // never larger than the screen; keep a usable minimum on very small windows / large GUI scale
        ww = Math.max(Math.min(ww, sw - 8), Math.min(sw - 2, 300));
        hh = Math.max(Math.min(hh, sh - 8), Math.min(sh - 2, 190));
        w = ww;
        h = hh;
        x = Math.round(posFx * Math.max(0, sw - w));
        y = Math.round(posFy * Math.max(0, sh - h));
        placed = true;
        // narrow windows (large GUI scale): icon-only sidebar so the module cards keep their text
        compact = w < 400;
        sbw = compact ? 32 : clamp(Math.round(w * 0.21f), 90, 130);
        rpw = clamp(Math.round(w * 0.27f), 112, 180);
        bannerH = h < 230 ? 36 : 44;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private void moveTo(int nx, int ny, int sw, int sh) {
        int fx = Math.max(0, sw - w), fy = Math.max(0, sh - h);
        nx = clamp(nx, 0, fx);
        ny = clamp(ny, 0, fy);
        posFx = fx == 0 ? 0.5f : nx / (float) fx;
        posFy = fy == 0 ? 0.5f : ny / (float) fy;
        x = nx;
        y = ny;
    }

    // ---- rendering ---------------------------------------------------------------------------

    public void render(GuiRenderer r, double mx, double my, long t) {
        now = t;
        mouseX = mx;
        mouseY = my;
        c.bind(r);
        hits.clear();
        int sw = r.screenWidth(), sh = r.screenHeight();
        lastSw = sw;
        lastSh = sh;
        layout(sw, sh, r.scaleFactor());
        if (dragging && active == null) {
            moveTo((int) Math.round(mx - dragDx), (int) Math.round(my - dragDy), sw, sh);
        }
        if (active != null) active.drag(mx, my);

        float a = isOpen || closing ? currentOpen(t) : 1f;
        boolean transform = a < 0.999f && r.supportsTransform();
        r.begin();
        try {
            if (transform) {
                float s = 0.95f + 0.05f * a;
                float cx = x + w / 2f, cy = y + h / 2f;
                r.pushTransform(cx - s * cx, cy - s * cy, s);
            }
            try {
                c.setAlpha(a);
                drawWindow();
            } finally {
                if (transform) r.popTransform();
            }
            c.setAlpha(1f);
            r.newLayer();
            toasts.render(c, t, true);
        } finally {
            r.end();
        }
    }

    private void drawWindow() {
        Theme t = theme;
        int rad = t.radius + 2;
        c.shadow(x, y, x + w, y + h, rad, 10, t.shadow);
        c.glow(x, y, x + w, y + h, rad, 4, Theme.withAlpha(t.primary, 0x30));
        c.round(x, y, x + w, y + h, rad, t.background);
        c.roundSide(x, y, x + sbw, y + h, rad, t.sidebar, true);
        c.rect(x + sbw, y + 1, x + sbw + 1, y + h - 1, t.border);
        c.outline(x, y, x + w, y + h, rad, t.border);
        hitBlock(x, y, x + w, y + h); // everything inside the window is ours

        drawSidebar();
        drawHeader();
        drawRightPanel();
        drawCenter();
        drawResizeGrip();
    }

    // ---- sidebar -----------------------------------------------------------------------------

    private void drawSidebar() {
        Theme t = theme;
        int fh = c.fontHeight();
        int bx = compact ? x + (sbw - 17) / 2 : x + 9, by = y + 10;
        c.glow(bx, by, bx + 17, by + 17, 5, 3, Theme.withAlpha(t.secondary, 0x50));
        c.roundGradientH(bx, by, bx + 17, by + 17, 5, t.primary, t.secondary);
        c.icon("logo", bx + 3, by + 3, 1, t.text);
        if (!compact) {
            c.text("CLIENT", bx + 23, by + 1, t.text, true);
            c.text("v" + svc.clientVersion(), bx + 23, by + fh + 2, t.textDisabled, false);
        }
        label("drag.brand");
        dragZone(x, y, x + sbw, y + 34);
        c.rect(x + 8, y + 34, x + sbw - 8, y + 35, t.border);

        Category[] cats = Category.values();
        int itemH = 20, gap = 3, top = y + 42;
        float sel = sidebarT.value(now);
        int ix1 = x + (compact ? 4 : 6), ix2 = x + sbw - (compact ? 4 : 6);
        int sy = Math.round(top + sel * (itemH + gap));
        c.glow(ix1, sy, ix2, sy + itemH, 5, 3, Theme.withAlpha(t.primary, 0x38));
        c.roundGradientH(ix1, sy, ix2, sy + itemH, 5, Theme.withAlpha(t.primary, 0xB0), Theme.withAlpha(t.secondary, 0x30));
        c.round(ix1, sy + 4, ix1 + 2, sy + itemH - 4, 1, t.accent);
        for (int i = 0; i < cats.length; i++) {
            final Category cat = cats[i];
            int iy = top + i * (itemH + gap);
            boolean on = cat == selected;
            float hv = hover("cat." + cat, ix1, iy, ix2, iy + itemH);
            if (!on && hv > 0f) c.round(ix1, iy, ix2, iy + itemH, 5, Theme.alpha(t.cardHover, hv * 0.9f));
            int ic = on ? t.text : Theme.mix(t.textSecondary, t.text, hv);
            int iconX = compact ? ix1 + (ix2 - ix1 - Icons.SIZE) / 2 + 1 : ix1 + 7;
            c.icon(cat.iconId(), iconX, iy + (itemH - Icons.SIZE) / 2, 1, on ? t.accent : ic);
            if (!compact) c.text(c.ellipsize(cat.displayName(), ix2 - ix1 - 26), ix1 + 23, iy + (itemH - fh) / 2 + 1, ic, on);
            label("cat:" + cat.name());
            hit(new Hit() {
                boolean press(double mx, double my, int b) { if (b == 0) { select(cat); return true; } return false; }
            }, ix1, iy, ix2, iy + itemH);
        }

        // bottom: toggle key hint (the compact sidebar has no room; Client Information shows it)
        if (compact) return;
        String key = Keys.name(svc.guiKey());
        int ky = y + h - 10 - fh - 6;
        c.rect(x + 8, ky - 6, x + sbw - 8, ky - 5, t.border);
        int kw = c.textWidth(key) + 8;
        int kx2 = x + sbw - 9;
        if (c.textWidth("Toggle") + kw + 6 <= kx2 - (x + 10)) c.text("Toggle", x + 10, ky + 3, t.textDisabled, false);
        else kx2 = x + (sbw + kw) / 2;
        c.round(kx2 - kw, ky, kx2, ky + fh + 5, 3, t.card);
        c.outline(kx2 - kw, ky, kx2, ky + fh + 5, 3, t.border);
        c.text(key, kx2 - kw + 4, ky + 3, t.accent, false);
    }

    // ---- header ------------------------------------------------------------------------------

    private void drawHeader() {
        Theme t = theme;
        int fh = c.fontHeight();
        int hx1 = x + sbw + pad, hx2 = x + w - pad, hy = y + 6;
        label("drag");
        dragZone(hx1, y, hx2 - 18, y + headerH);
        String crumb = settingsModule != null ? settingsModule.getName() + " / Settings" : selected.displayName();
        c.text("ClickGUI", hx1, hy + 3, t.textDisabled, false);
        int cw = c.textWidth("ClickGUI");
        c.text("/", hx1 + cw + 4, hy + 3, t.textDisabled, false);
        c.text(c.ellipsize(crumb, hx2 - hx1 - cw - 90), hx1 + cw + 12, hy + 3, t.textSecondary, false);

        String chip = "MC " + mcVersion;
        int chw = c.textWidth(chip) + 8;
        int bx2 = hx2, bx1 = bx2 - 15;
        int chx2 = bx1 - 5;
        c.round(chx2 - chw, hy + 1, chx2, hy + fh + 5, 3, Theme.withAlpha(t.primary, 0x30));
        c.text(chip, chx2 - chw + 4, hy + 3, t.accent, false);
        float hv = hover("close", bx1, hy, bx2, hy + 15);
        c.round(bx1, hy, bx2, hy + 15, 4, Theme.mix(Theme.withAlpha(t.card, 0xB0), Theme.withAlpha(t.error, 0xB0), hv));
        c.icon("close", bx1 + 2, hy + 2, 1, Theme.mix(t.textSecondary, t.text, hv));
        label("close");
        hit(new Hit() {
            boolean press(double mx, double my, int b) { if (b == 0) { svc.requestClose(); return true; } return false; }
        }, bx1, hy, bx2, hy + 15);
        c.rect(hx1, y + headerH + 2, hx2, y + headerH + 3, t.border);
    }

    // ---- right panel ---------------------------------------------------------------------------

    private void drawRightPanel() {
        Theme t = theme;
        int fh = c.fontHeight();
        int rx2 = x + w - pad, rx1 = rx2 - rpw;
        int top = y + headerH + 8, bottom = y + h - pad;

        // Module Info / Client Information (full height; configs are handled by the .config command)
        int iy2 = bottom;
        c.round(rx1, top, rx2, iy2, 6, t.panel);
        c.outline(rx1, top, rx2, iy2, 6, t.border);
        Module m = selectedModule;
        c.icon("info", rx1 + 7, top + 6, 1, t.accent);
        String title = m != null ? "Module Info" : "Client Information";
        if (c.textWidth(title) > rx2 - rx1 - 30) title = m != null ? "Module" : "Client Info";
        c.text(title, rx1 + 22, top + 7, t.text, false);
        if (m != null) {
            float hv = hover("info.clear", rx2 - 16, top + 4, rx2 - 4, top + 16);
            c.icon("close", rx2 - 15, top + 5, 1, Theme.mix(t.textDisabled, t.text, hv));
            label("info.clear");
            hit(new Hit() {
                boolean press(double mx, double my, int b) { selectedModule = null; settingsModule = null; return true; }
            }, rx2 - 16, top + 4, rx2 - 4, top + 16);
        }
        c.rect(rx1 + 7, top + 20, rx2 - 7, top + 21, t.border);
        final Scroll isc = infoScroll;
        label("info.list");
        hit(new Hit() {
            boolean scroll(double amount) { isc.by(-amount * 20); return true; }
        }, rx1, top + 21, rx2, iy2);
        c.pushClip(rx1, top + 21, rx2, iy2 - 3);
        int ry0 = top + 26 - Math.round(isc.update(now));
        int ry = ry0;
        int lx = rx1 + 8, vx = rx2 - 8;
        if (m != null) {
            ry = infoRow("Name", m.getName(), t.text, lx, vx, ry);
            ry = infoRow("Status", m.isEnabled() ? "Enabled" : "Disabled", m.isEnabled() ? t.success : t.textDisabled, lx, vx, ry);
            ry = infoRow("Category", m.getCategory().displayName(), t.text, lx, vx, ry);
            ry = keyRow("Keybind", m, m.getKeyBind(), lx, vx, ry);
            c.text("Description", lx, ry, t.textSecondary, false);
            ry += fh + 3;
            String desc = m.getDescription() + (m.isDemo() ? " (Demo: no gameplay effect)" : "");
            for (String line : wrap(desc, vx - lx, 4)) { c.text(line, lx, ry, t.text, false); ry += fh + 2; }
        } else {
            int enabled = modules.enabledModules().size();
            ry = infoRow("Client Version", "Client", "v" + svc.clientVersion(), t.text, lx, vx, ry);
            ry = infoRow("Minecraft Version", "Minecraft", mcVersion, t.text, lx, vx, ry);
            String st = svc.injectionStatus();
            boolean good = st != null && st.toLowerCase(Locale.ROOT).startsWith("inject");
            ry = infoRow("Injection Status", "Injection", st == null ? "Unknown" : st, good ? t.success : t.error, lx, vx, ry);
            ry = infoRow("Loaded Modules", "Modules", modules.all().size() + " (" + enabled + " on)", t.text, lx, vx, ry);
            ry = keyRow("GUI Key", GUI_KEY, svc.guiKey(), lx, vx, ry);
        }
        c.popClip();
        isc.setMax(Math.max(0, (ry - ry0) - (iy2 - 3 - (top + 26))));
        if (isc.max > 0) scrollbar(isc, rx2 - 4, top + 23, iy2 - 4, (ry - ry0) + 4);
    }

    private int infoRow(String label, String value, int color, int lx, int vx, int ry) {
        return infoRow(label, label, value, color, lx, vx, ry);
    }

    /** Label left, value right; uses the short label, then a second line, when space runs out. */
    private int infoRow(String label, String shortLabel, String value, int color, int lx, int vx, int ry) {
        int fh = c.fontHeight();
        if (c.textWidth(label) + c.textWidth(value) + 6 > vx - lx) label = shortLabel;
        c.text(label, lx, ry, theme.textSecondary, false);
        int max = vx - lx - c.textWidth(label) - 6;
        if (c.textWidth(value) <= max) {
            c.textRight(value, vx, ry, color, false);
            return ry + fh + 4;
        }
        // narrow panel: value on its own line
        c.textRight(c.ellipsize(value, vx - lx), vx, ry + fh + 1, color, false);
        return ry + 2 * fh + 5;
    }

    private int keyRow(String label, final Object target, int key, int lx, int vx, int ry) {
        Theme t = theme;
        int fh = c.fontHeight();
        c.text(label, lx, ry, t.textSecondary, false);
        boolean cap = capture == target;
        String txt = cap ? "Press a key" : key < 0 ? "None" : Keys.name(key);
        int kw = c.textWidth(txt) + 8;
        int y1 = ry - 2, y2 = ry + fh + 1;
        float hv = hover("key." + System.identityHashCode(target), vx - kw, y1, vx, y2);
        float pulse = cap ? 0.6f + 0.4f * (float) Math.sin(now / 1.5e8) : 0f;
        c.round(vx - kw, y1, vx, y2, 3, Theme.mix(t.card, t.cardHover, hv));
        c.outline(vx - kw, y1, vx, y2, 3, cap ? Theme.alpha(t.secondary, pulse) : t.border);
        c.text(txt, vx - kw + 4, ry, cap ? t.accent : key < 0 ? t.textDisabled : t.text, false);
        Hit kh = new Hit() {
            boolean press(double mx, double my, int b) {
                capture = capture == target ? null : target;
                return true;
            }
        };
        kh.owner = KEY_OWNER;
        label("key:" + label);
        hit(kh, vx - kw, y1, vx, y2);
        return ry + fh + 5;
    }

    private void button(String id, String label, String icon, int x1, int y1, int x2, int y2, boolean primary, final Runnable action) {
        Theme t = theme;
        float hv = hover(id, x1, y1, x2, y2);
        if (primary) {
            if (hv > 0) c.glow(x1, y1, x2, y2, 4, 2, Theme.alpha(Theme.withAlpha(t.secondary, 0x60), hv));
            c.roundGradientH(x1, y1, x2, y2, 4, Theme.mix(t.primary, t.secondary, hv * 0.3f), Theme.mix(t.secondary, t.accent, hv * 0.2f));
        } else {
            c.round(x1, y1, x2, y2, 4, Theme.mix(t.card, t.cardHover, hv));
            c.outline(x1, y1, x2, y2, 4, Theme.mix(t.border, t.borderStrong, hv));
        }
        int fh = c.fontHeight();
        int tw = c.textWidth(label) + 15;
        int tx = x1 + (x2 - x1 - tw) / 2;
        c.icon(icon, tx, y1 + (y2 - y1 - Icons.SIZE) / 2, 1, primary ? t.text : Theme.mix(t.textSecondary, t.accent, hv));
        c.text(label, tx + 15, y1 + (y2 - y1 - fh) / 2 + 1, t.text, false);
        label(id);
        hit(new Hit() {
            boolean press(double mx, double my, int b) { if (b == 0) { action.run(); return true; } return false; }
        }, x1, y1, x2, y2);
    }

    // ---- center: banner + module list / settings ---------------------------------------------

    private int cx1, cx2, listTop, listBottom;

    private void drawCenter() {
        Theme t = theme;
        int fh = c.fontHeight();
        cx1 = x + sbw + pad;
        cx2 = x + w - pad - rpw - pad;
        int by = y + headerH + 8;

        // category banner
        int bx1 = cx1, bx2 = cx2, by2 = by + bannerH;
        c.roundGradientH(bx1, by, bx2, by2, 7, Theme.withAlpha(t.indigo, 0xE0), Theme.withAlpha(t.secondary, 0xC8));
        c.gradientV(bx1 + 2, by + bannerH / 2, bx2 - 2, by2 - 1, 0x00000000, 0x40000000);
        // decorative rings on the right side of the banner
        int rcx = bx2 - 26, rcy = by + bannerH / 2;
        c.circle(rcx, rcy, bannerH / 2 + 6, 0x12FFFFFF);
        c.circle(rcx + 10, rcy - 6, bannerH / 3, 0x14FFFFFF);
        c.outline(bx1, by, bx2, by2, 7, 0x30FFFFFF);
        boolean small = bannerH < 40;
        int iconPx = small ? 2 : 2;
        int isz = Icons.SIZE * iconPx;
        int iy = by + (bannerH - isz) / 2;
        c.round(bx1 + 8, iy - 3, bx1 + 14 + isz, iy + isz + 3, 6, 0x28FFFFFF);
        c.icon(selected.iconId(), bx1 + 11, iy, iconPx, t.text);
        int tx = bx1 + 22 + isz;
        float ts = small ? 1.25f : 1.5f;
        int titleH = Math.round(fh * (c.renderer().supportsTransform() ? ts : 1f));
        int ty = by + (bannerH - titleH - fh - 3) / 2;
        c.textScaled(selected.displayName(), tx, ty, ts, t.text, true);
        c.text(c.ellipsize(selected.description(), bx2 - tx - 10), tx, ty + titleH + 3, 0xDDEDE9FE, false);
        int count = modules.byCategory(selected).size();
        String chip = count + (count == 1 ? " module" : " modules");
        int chw = c.textWidth(chip) + 8;
        if (tx + c.scaledWidth(selected.displayName(), ts) + chw + 16 <= bx2) {
            c.round(bx2 - chw - 8, by + 6, bx2 - 8, by + 6 + fh + 4, 3, 0x33000000);
            c.text(chip, bx2 - chw - 4, by + 8, t.text, false);
        }

        listTop = by2 + 6;
        listBottom = y + h - pad;
        if (settingsModule != null) drawSettings();
        else drawModuleList();
    }

    private void drawModuleList() {
        Theme t = theme;
        int fh = c.fontHeight();
        final Scroll sc = scrolls.get(selected);
        List<Module> list = modules.byCategory(selected);
        int cardH = h < 230 ? 30 : 34, gap = 5;
        int content = list.size() * (cardH + gap) - gap;
        sc.setMax(Math.max(0, content - (listBottom - listTop)));
        float scroll = sc.update(now);
        float ca = contentT.value(now);
        int off = Math.round((1f - ca) * 6);
        float old = c.setAlpha(c.alpha() * ca);

        label("list");
        hit(new Hit() {
            boolean scroll(double amount) { sc.by(-amount * 26); return true; }
        }, cx1, listTop, cx2, listBottom);
        c.pushClip(cx1 - 2, listTop, cx2 + 2, listBottom);
        if (list.isEmpty()) {
            c.textCentered("No modules registered in " + selected.displayName(), (cx1 + cx2) / 2, listTop + 20, t.textDisabled, false);
            c.textCentered("Modules are added through the Module API.", (cx1 + cx2) / 2, listTop + 22 + fh, t.textDisabled, false);
        }
        boolean bar = sc.max > 0;
        int right = bar ? cx2 - 5 : cx2;
        for (int i = 0; i < list.size(); i++) {
            final Module m = list.get(i);
            int y1 = listTop + off + i * (cardH + gap) - Math.round(scroll), y2 = y1 + cardH;
            if (!c.visible(cx1, y1, right, y2)) continue;
            drawModuleCard(m, cx1, y1, right, y2);
        }
        c.popClip();
        if (bar) scrollbar(sc, cx2 - 3, listTop, listBottom, content);
        c.setAlpha(old);
    }

    private void drawModuleCard(final Module m, int x1, int y1, int x2, int y2) {
        if (!m.isAvailable()) { drawUnavailableCard(m, x1, y1, x2, y2); return; }
        Theme t = theme;
        int fh = c.fontHeight();
        float hv = hover("mod." + m.id(), x1, y1, x2, y2);
        boolean sel = m == selectedModule;
        c.round(x1, y1, x2, y2, 6, Theme.mix(t.card, t.cardHover, hv));
        c.outline(x1, y1, x2, y2, 6, sel ? t.borderStrong : Theme.mix(Theme.withAlpha(t.border, 0x22), t.border, hv));
        label("card:" + m.id());
        hit(new Hit() {
            boolean press(double mx, double my, int b) {
                if (b == 0) { selectedModule = selectedModule == m ? null : m; return true; }
                if (b == 1) {
                    if (!m.getSettings().isEmpty()) openSettings(m);
                    else { selectedModule = m; svc.toast(Toasts.Kind.INFO, m.getName(), "This module has no settings."); }
                    return true;
                }
                return false;
            }
        }, x1, y1, x2, y2);

        int box = y2 - y1 - 10;
        int bx = x1 + 6, by = y1 + 5;
        c.round(bx, by, bx + box, by + box, 5, Theme.withAlpha(t.primary, m.isEnabled() ? 0x66 : 0x2E));
        c.icon(Icons.has(m.iconId()) ? m.iconId() : m.getCategory().iconId(), bx + (box - Icons.SIZE) / 2, by + (box - Icons.SIZE) / 2, 1,
                m.isEnabled() ? t.text : t.accent);

        // switch
        int swW = 22, swH = 12;
        int sx2 = x2 - 8, sx1 = sx2 - swW, sy1 = y1 + (y2 - y1 - swH) / 2;
        drawSwitch(m, m.isEnabled(), sx1, sy1, sx2, sy1 + swH);
        label("switch:" + m.id());
        hit(new Hit() {
            boolean press(double mx, double my, int b) { if (b == 0) { svc.toggle(m); return true; } return false; }
        }, sx1 - 3, sy1 - 3, sx2 + 3, sy1 + swH + 3);

        int textRight = sx1 - 8;
        if (!m.getSettings().isEmpty()) {
            int gx2 = sx1 - 7, gx1 = gx2 - 15, gy1 = y1 + (y2 - y1 - 15) / 2;
            float gh = hover("gear." + m.id(), gx1, gy1, gx2, gy1 + 15);
            if (gh > 0) c.round(gx1, gy1, gx2, gy1 + 15, 4, Theme.alpha(Theme.withAlpha(t.primary, 0x55), gh));
            c.icon("gear", gx1 + 2, gy1 + 2, 1, Theme.mix(t.textSecondary, t.accent, gh));
            label("gear:" + m.id());
            hit(new Hit() {
                boolean press(double mx, double my, int b) { openSettings(m); return true; }
            }, gx1, gy1, gx2, gy1 + 15);
            textRight = gx1 - 4;
        }
        int tx = bx + box + 8;
        int nameY = y1 + (y2 - y1) / 2 - fh;
        c.text(c.ellipsize(m.getName(), textRight - tx), tx, nameY, m.isEnabled() ? t.text : Theme.mix(t.text, t.textSecondary, 0.25f), false);
        c.text(c.ellipsize(m.getDescription(), textRight - tx), tx, nameY + fh + 2, t.textSecondary, false);
    }

    /** Greyed-out card: no switch action, no settings; a click only says why. */
    private void drawUnavailableCard(final Module m, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        int fh = c.fontHeight();
        float old = c.setAlpha(c.alpha() * 0.45f);
        c.round(x1, y1, x2, y2, 6, t.card);
        c.outline(x1, y1, x2, y2, 6, Theme.withAlpha(t.border, 0x22));
        label("card:" + m.id());
        hit(new Hit() {
            boolean press(double mx, double my, int b) {
                if (b == 0 || b == 1) { svc.toast(Toasts.Kind.INFO, m.getName(), "Not available in this game"); return true; }
                return false;
            }
        }, x1, y1, x2, y2);
        int box = y2 - y1 - 10;
        int bx = x1 + 6, by = y1 + 5;
        c.round(bx, by, bx + box, by + box, 5, Theme.withAlpha(t.textDisabled, 0x2E));
        c.icon(Icons.has(m.iconId()) ? m.iconId() : m.getCategory().iconId(), bx + (box - Icons.SIZE) / 2, by + (box - Icons.SIZE) / 2, 1, t.textDisabled);
        int swW = 22, swH = 12;
        int sx2 = x2 - 8, sx1 = sx2 - swW, sy1 = y1 + (y2 - y1 - swH) / 2;
        drawSwitch(m, false, sx1, sy1, sx2, sy1 + swH);
        label("switch:" + m.id());
        int textRight = sx1 - 8;
        int tx = bx + box + 8;
        int nameY = y1 + (y2 - y1) / 2 - fh;
        c.text(c.ellipsize(m.getName(), textRight - tx), tx, nameY, t.textDisabled, false);
        c.text(c.ellipsize("Not available in this game", textRight - tx), tx, nameY + fh + 2, t.textDisabled, false);
        c.setAlpha(old);
    }

    private void drawSwitch(Object key, boolean on, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        Tween tw = switches.get(key);
        if (tw == null) { tw = new Tween(on ? 1f : 0f, Tween.TOGGLE); switches.put(key, tw); }
        tw.target(on ? 1f : 0f, now);
        float v = tw.value(now);
        int rr = (y2 - y1) / 2;
        c.round(x1, y1, x2, y2, rr, t.switchOff);
        if (v > 0.01f) {
            float old = c.setAlpha(c.alpha() * v);
            c.glow(x1, y1, x2, y2, rr, 2, Theme.withAlpha(t.secondary, 0x50));
            c.roundGradientH(x1, y1, x2, y2, rr, t.primary, t.secondary);
            c.setAlpha(old);
        }
        int kd = y2 - y1 - 4;
        int kx = x1 + 2 + Math.round(v * (x2 - x1 - 4 - kd));
        c.round(kx, y1 + 2, kx + kd, y2 - 2, kd / 2, Theme.mix(0xFFC9C7DA, t.knob, v));
    }

    private void scrollbar(Scroll sc, int bx, int top, int bottom, int content) {
        int view = bottom - top;
        if (content <= view) return;
        int th = Math.max(14, view * view / content);
        int ty = top + Math.round((view - th) * (sc.current / Math.max(1f, sc.max)));
        c.round(bx, top, bx + 2, bottom, 1, 0x22FFFFFF);
        c.round(bx, ty, bx + 2, ty + th, 1, Theme.withAlpha(theme.secondary, 0xC0));
    }

    // ---- settings panel ----------------------------------------------------------------------

    private void drawSettings() {
        final Module m = settingsModule;
        Theme t = theme;
        int fh = c.fontHeight();
        float sa = settingsT.value(now);
        int slide = Math.round((1f - sa) * 14);
        float old = c.setAlpha(c.alpha() * sa);
        int x1 = cx1 + slide, x2 = cx2 + slide;

        // header: back, title, reset
        int hy = listTop;
        float bh = hover("set.back", x1, hy, x1 + 46, hy + 15);
        c.round(x1, hy, x1 + 46, hy + 15, 4, Theme.mix(t.card, t.cardHover, bh));
        c.icon("back", x1 + 4, hy + 2, 1, Theme.mix(t.textSecondary, t.accent, bh));
        c.text("Back", x1 + 18, hy + 4, t.text, false);
        label("set.back");
        hit(new Hit() {
            boolean press(double mx, double my, int b) { closeSettings(); return true; }
        }, x1, hy, x1 + 46, hy + 15);
        String rs = "Reset";
        int rw = c.textWidth(rs) + 10;
        float rh = hover("set.reset", x2 - rw, hy, x2, hy + 15);
        c.round(x2 - rw, hy, x2, hy + 15, 4, Theme.mix(t.card, Theme.withAlpha(t.error, 0x55), rh));
        c.text(rs, x2 - rw + 5, hy + 4, Theme.mix(t.textSecondary, t.text, rh), false);
        label("set.reset");
        hit(new Hit() {
            boolean press(double mx, double my, int b) {
                for (Setting<?> s : m.getSettings()) { s.reset(); svc.settingChanged(m, s); }
                svc.toast(Toasts.Kind.SUCCESS, m.getName(), "Settings restored to defaults.");
                return true;
            }
        }, x2 - rw, hy, x2, hy + 15);
        String title = m.getName() + " Settings";
        c.text(c.ellipsize(title, x2 - rw - x1 - 60), x1 + 54, hy + 4, t.text, true);

        final int top = hy + 21, bottom = listBottom;
        final Scroll sc = settingsScroll;
        List<Setting<?>> settings = m.getSettings();
        int[] heights = new int[settings.size()];
        int content = 0;
        for (int i = 0; i < settings.size(); i++) { heights[i] = rowHeight(settings.get(i), x2 - x1); content += heights[i] + 5; }
        content = Math.max(0, content - 5);
        sc.setMax(Math.max(0, content - (bottom - top)));
        float scroll = sc.update(now);
        label("settings.list");
        hit(new Hit() {
            boolean scroll(double amount) { sc.by(-amount * 26); return true; }
        }, x1, top, x2, bottom);
        boolean bar = sc.max > 0;
        int right = bar ? x2 - 5 : x2;
        c.pushClip(x1 - 2, top, x2 + 2, bottom);
        int ry = top - Math.round(scroll);
        for (int i = 0; i < settings.size(); i++) {
            Setting<?> s = settings.get(i);
            if (c.visible(x1, ry, right, ry + heights[i])) drawSettingRow(m, s, x1, ry, right, ry + heights[i]);
            ry += heights[i] + 5;
        }
        c.popClip();
        if (bar) scrollbar(sc, x2 - 3, top, bottom, content);
        c.setAlpha(old);
    }

    private int rowHeight(Setting<?> s, int width) {
        int fh = c.fontHeight();
        int base = fh + 13;
        if (s instanceof NumberSetting && ((NumberSetting) s).style() == NumberSetting.Style.SLIDER) return base + 10;
        if (s instanceof ModeSetting) {
            ModeSetting ms = (ModeSetting) s;
            if (ms.style() == ModeSetting.Style.DROPDOWN) return base + (openDropdown == ms ? ms.modes().size() * (fh + 5) + 4 : 0);
            return segmentsFit(ms, width) ? base + fh + 6 : base;
        }
        if (s instanceof ColorSetting && openColor == s) return base + 58;
        return base;
    }

    private boolean segmentsFit(ModeSetting ms, int width) {
        int need = 0;
        for (String mode : ms.modes()) need += c.textWidth(mode) + 8;
        return need <= width - 16;
    }

    private void drawSettingRow(final Module m, final Setting<?> s, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        int fh = c.fontHeight();
        float hv = hover("row." + m.id() + "." + s.name(), x1, y1, x2, y2);
        c.round(x1, y1, x2, y2, 5, Theme.mix(t.card, t.cardHover, hv * 0.6f));
        c.outline(x1, y1, x2, y2, 5, Theme.withAlpha(t.border, 0x30));
        int ly = y1 + 7;
        c.text(c.ellipsize(s.name(), (x2 - x1) / 2 - 8), x1 + 8, ly, t.text, false);
        int rx = x2 - 8;

        if (s instanceof BooleanSetting) {
            final BooleanSetting b = (BooleanSetting) s;
            int sx1 = rx - 22, sy1 = y1 + (fh + 13 - 12) / 2;
            drawSwitch(b, b.get(), sx1, sy1, rx, sy1 + 12);
            label("set:" + s.name());
            hit(new Hit() {
                boolean press(double mx, double my, int btn) { b.toggle(); svc.settingChanged(m, b); return true; }
            }, x1, y1, x2, y2);
        } else if (s instanceof NumberSetting) {
            NumberSetting n = (NumberSetting) s;
            if (n.style() == NumberSetting.Style.SLIDER) drawSlider(m, n, x1, y1, x2, y2);
            else drawNumberInput(m, n, rx, y1);
        } else if (s instanceof ModeSetting) {
            ModeSetting ms = (ModeSetting) s;
            if (ms.style() == ModeSetting.Style.DROPDOWN) drawDropdown(m, ms, x1, y1, x2, y2);
            else drawModeSelector(m, ms, x1, y1, x2, y2);
        } else if (s instanceof ColorSetting) {
            drawColor(m, (ColorSetting) s, x1, y1, x2, y2);
        } else if (s instanceof KeybindSetting) {
            drawKeybind(m, (KeybindSetting) s, rx, y1);
        } else {
            c.textRight(s.serialize(), rx, ly, t.textSecondary, false);
        }
    }

    private void drawSlider(final Module m, final NumberSetting n, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        int fh = c.fontHeight();
        c.textRight(n.display(), x2 - 8, y1 + 7, t.accent, false);
        final int tx1 = x1 + 8, tx2 = x2 - 8;
        int ty = y1 + fh + 13;
        float f = (float) n.fraction();
        int fx = tx1 + Math.round(f * (tx2 - tx1));
        boolean dragNow = active != null && active.owner == n;
        float hv = hover("slider." + m.id() + n.name(), tx1 - 2, ty - 5, tx2 + 2, ty + 7);
        c.round(tx1, ty, tx2, ty + 4, 2, t.switchOff);
        c.roundGradientH(tx1, ty, Math.max(tx1 + 4, fx), ty + 4, 2, t.primary, t.secondary);
        if (dragNow || hv > 0) c.circle(fx, ty + 2, 6, Theme.alpha(Theme.withAlpha(t.secondary, 0x55), dragNow ? 1f : hv));
        c.circle(fx, ty + 2, 4, t.knob);
        Hit h = new Hit() {
            boolean press(double mx, double my, int b) { if (b != 0) return false; drag(mx, my); return true; }
            void drag(double mx, double my) {
                double before = n.get();
                n.setFraction((mx - tx1) / (double) (tx2 - tx1));
                if (n.get() != before) svc.settingChanged(m, n);
            }
            boolean draggable() { return true; }
        };
        h.owner = n;
        label("set:" + n.name());
        hit(h, tx1 - 4, ty - 6, tx2 + 4, ty + 9);
    }

    private void drawNumberInput(final Module m, final NumberSetting n, int rx, int y1) {
        Theme t = theme;
        int fh = c.fontHeight();
        boolean ed = editing == n;
        int bh = fh + 6, by = y1 + 4;
        int boxW = Math.max(44, c.textWidth(n.display()) + 12);
        int plusX2 = rx, plusX1 = rx - 14;
        int boxX2 = plusX1 - 3, boxX1 = boxX2 - boxW;
        int minusX2 = boxX1 - 3, minusX1 = minusX2 - 14;
        stepper("-", minusX1, by, minusX2, by + bh, m, n, -1);
        stepper("+", plusX1, by, plusX2, by + bh, m, n, 1);
        float hv = hover("num." + m.id() + n.name(), boxX1, by, boxX2, by + bh);
        c.round(boxX1, by, boxX2, by + bh, 3, ed ? 0xFF15162A : Theme.mix(0xFF1A1C31, t.cardHover, hv));
        c.outline(boxX1, by, boxX2, by + bh, 3, ed ? t.secondary : t.border);
        String txt = ed ? editText.toString() : n.display();
        c.text(c.ellipsize(txt, boxW - 8), boxX1 + 4, by + 4, ed ? t.text : t.accent, false);
        if (ed && (now / 500_000_000L) % 2 == 0) {
            int cx = boxX1 + 4 + Math.min(boxW - 8, c.textWidth(txt));
            c.rect(cx, by + 3, cx + 1, by + bh - 3, t.accent);
        }
        String kind = n.isInteger() ? "INT" : "DEC";
        c.textRight(kind, minusX1 - 5, by + 4, t.textDisabled, false);
        Hit h = new Hit() {
            boolean press(double mx, double my, int b) {
                if (editing == n) return true;
                commitEdit();
                editing = n;
                editingModule = m;
                editText.setLength(0);
                editText.append(n.display());
                return true;
            }
        };
        h.owner = n;
        label("set:" + n.name());
        hit(h, boxX1, by, boxX2, by + bh);
    }

    private void stepper(String label, int x1, int y1, int x2, int y2, final Module m, final NumberSetting n, final int dir) {
        Theme t = theme;
        float hv = hover("step" + label + m.id() + n.name(), x1, y1, x2, y2);
        c.round(x1, y1, x2, y2, 3, Theme.mix(t.card, Theme.withAlpha(t.primary, 0x88), hv));
        c.outline(x1, y1, x2, y2, 3, t.border);
        c.textCentered(label, (x1 + x2) / 2 + 1, y1 + (y2 - y1 - c.fontHeight()) / 2 + 1, t.text, false);
        label("step" + label + ":" + n.name());
        hit(new Hit() {
            boolean press(double mx, double my, int b) {
                commitEdit();
                double step = n.step() > 0 ? n.step() : (n.isInteger() ? 1 : 0.1);
                n.set(n.get() + dir * step);
                svc.settingChanged(m, n);
                return true;
            }
        }, x1, y1, x2, y2);
    }

    private void drawModeSelector(final Module m, final ModeSetting ms, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        int fh = c.fontHeight();
        if (!segmentsFit(ms, x2 - x1)) {
            // narrow: "< value >" cycler on the right
            String v = ms.get();
            int vw = c.textWidth(v);
            int rx = x2 - 8;
            int bx1 = rx - vw - 28;
            float hv = hover("modec." + m.id() + ms.name(), bx1, y1 + 4, rx, y1 + fh + 10);
            c.round(bx1, y1 + 4, rx, y1 + fh + 10, 3, Theme.mix(t.card, t.cardHover, hv));
            c.outline(bx1, y1 + 4, rx, y1 + fh + 10, 3, t.border);
            c.text("<", bx1 + 4, y1 + 7, t.textSecondary, false);
            c.text(v, bx1 + 14, y1 + 7, t.accent, false);
            c.text(">", rx - 9, y1 + 7, t.textSecondary, false);
            label("set:" + ms.name());
            hit(new Hit() {
                boolean press(double mx, double my, int b) {
                    int i = ms.index() + (b == 1 ? ms.modes().size() - 1 : 1);
                    ms.set(ms.modes().get(i % ms.modes().size()));
                    svc.settingChanged(m, ms);
                    return true;
                }
            }, bx1, y1 + 4, rx, y1 + fh + 10);
            return;
        }
        List<String> modes = ms.modes();
        int sy = y1 + fh + 11, sh = fh + 5;
        int sx1 = x1 + 8, sx2 = x2 - 8;
        int segW = (sx2 - sx1) / modes.size();
        c.round(sx1 - 1, sy - 1, sx2 + 1, sy + sh + 1, 4, 0xFF17182B);
        for (int i = 0; i < modes.size(); i++) {
            final String mode = modes.get(i);
            int a1 = sx1 + i * segW, a2 = i == modes.size() - 1 ? sx2 : a1 + segW;
            boolean on = mode.equals(ms.get());
            float hv = hover("seg." + m.id() + ms.name() + i, a1, sy, a2, sy + sh);
            if (on) c.roundGradientH(a1, sy, a2, sy + sh, 3, t.primary, t.secondary);
            else if (hv > 0) c.round(a1, sy, a2, sy + sh, 3, Theme.alpha(t.cardHover, hv));
            c.textCentered(c.ellipsize(mode, a2 - a1 - 4), (a1 + a2) / 2, sy + 3, on ? t.text : Theme.mix(t.textSecondary, t.text, hv), false);
            label("seg:" + ms.name() + ":" + mode);
            hit(new Hit() {
                boolean press(double mx, double my, int b) { ms.set(mode); svc.settingChanged(m, ms); return true; }
            }, a1, sy, a2, sy + sh);
        }
    }

    private void drawDropdown(final Module m, final ModeSetting ms, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        int fh = c.fontHeight();
        boolean open = openDropdown == ms;
        int rx = x2 - 8;
        int bw = Math.max(70, maxWidth(ms.modes()) + 24);
        bw = Math.min(bw, (x2 - x1) / 2);
        int bx1 = rx - bw, by1 = y1 + 4, by2 = y1 + fh + 10;
        float hv = hover("dd." + m.id() + ms.name(), bx1, by1, rx, by2);
        c.round(bx1, by1, rx, by2, 3, Theme.mix(0xFF1A1C31, t.cardHover, hv));
        c.outline(bx1, by1, rx, by2, 3, open ? t.secondary : t.border);
        c.text(c.ellipsize(ms.get(), bw - 20), bx1 + 5, by1 + 3, t.accent, false);
        c.icon("chevron", rx - 13, by1 + 1, 1, t.textSecondary);
        Hit h = new Hit() {
            boolean press(double mx, double my, int b) { openDropdown = openDropdown == ms ? null : ms; return true; }
        };
        h.owner = ms;
        label("set:" + ms.name());
        hit(h, bx1, by1, rx, by2);
        if (!open) return;
        int oy = y1 + fh + 13;
        for (final String mode : ms.modes()) {
            int o2 = oy + fh + 5;
            boolean on = mode.equals(ms.get());
            float oh = hover("ddo." + m.id() + ms.name() + mode, x1 + 6, oy, x2 - 6, o2);
            c.round(x1 + 6, oy, x2 - 6, o2, 3, on ? Theme.withAlpha(t.primary, 0x66) : Theme.alpha(t.cardHover, 0.4f + oh * 0.6f));
            c.text(mode, x1 + 12, oy + 3, on ? t.text : Theme.mix(t.textSecondary, t.text, oh), false);
            if (on) c.icon("check", x2 - 20, oy + (fh + 5 - Icons.SIZE) / 2, 1, t.accent);
            Hit oh2 = new Hit() {
                boolean press(double mx, double my, int b) { ms.set(mode); svc.settingChanged(m, ms); openDropdown = null; return true; }
            };
            oh2.owner = ms;
            label("opt:" + ms.name() + ":" + mode);
            hit(oh2, x1 + 6, oy, x2 - 6, o2);
            oy = o2;
        }
    }

    private int maxWidth(List<String> l) {
        int mw = 0;
        for (String s : l) mw = Math.max(mw, c.textWidth(s));
        return mw;
    }

    private void drawColor(final Module m, final ColorSetting cs, int x1, int y1, int x2, int y2) {
        Theme t = theme;
        int fh = c.fontHeight();
        boolean open = openColor == cs;
        int rx = x2 - 8;
        String hex = cs.serialize();
        int sw = 22;
        c.textRight(hex, rx - sw - 5, y1 + 7, t.textSecondary, false);
        int sy1 = y1 + 4, sy2 = y1 + fh + 10;
        c.round(rx - sw, sy1, rx, sy2, 3, 0xFF000000 | 0x2A2A2A);
        c.round(rx - sw + 1, sy1 + 1, rx - 1, sy2 - 1, 3, cs.get());
        c.outline(rx - sw, sy1, rx, sy2, 3, open ? t.secondary : t.border);
        Hit h = new Hit() {
            boolean press(double mx, double my, int b) {
                if (openColor == cs) { openColor = null; return true; }
                openColor = cs;
                float[] hsv = ColorSetting.toHsv(cs.get());
                colorHsv = new float[] { hsv[0], hsv[1], hsv[2], ((cs.get() >>> 24) & 0xFF) / 255f };
                return true;
            }
        };
        h.owner = cs;
        label("set:" + cs.name());
        hit(h, rx - sw - 4, sy1, rx, sy2);
        if (!open || colorHsv == null) return;

        // HSV picker: saturation/value square, hue bar, optional alpha bar, preview
        final float[] hsv = colorHsv;
        final int px1 = x1 + 8, py1 = y1 + fh + 14, size = 48;
        final int px2 = px1 + Math.min(size * 2, x2 - x1 - 70), py2 = py1 + size;
        int cols = Math.max(8, (px2 - px1) / 3);
        for (int i = 0; i < cols; i++) {
            int a1 = px1 + (px2 - px1) * i / cols, a2 = px1 + (px2 - px1) * (i + 1) / cols;
            float sat = (i + 0.5f) / cols;
            c.gradientV(a1, py1, a2, py2, ColorSetting.fromHsv(hsv[0], sat, 1f, 255), 0xFF000000);
        }
        c.outline(px1 - 1, py1 - 1, px2 + 1, py2 + 1, 2, t.border);
        int mkx = px1 + Math.round(hsv[1] * (px2 - px1)), mky = py1 + Math.round((1f - hsv[2]) * (py2 - py1));
        c.outline(mkx - 3, mky - 3, mkx + 3, mky + 3, 2, 0xFFFFFFFF);
        Hit sv = new Hit() {
            boolean press(double mx, double my, int b) { drag(mx, my); return true; }
            void drag(double mx, double my) {
                hsv[1] = clampF((float) (mx - px1) / (px2 - px1));
                hsv[2] = 1f - clampF((float) (my - py1) / (py2 - py1));
                apply(m, cs, hsv);
            }
            boolean draggable() { return true; }
        };
        sv.owner = cs;
        label("color.sv");
        hit(sv, px1, py1, px2, py2);

        final int hx1 = px2 + 6, hx2 = hx1 + 8;
        int steps = 24;
        for (int i = 0; i < steps; i++) {
            int a1 = py1 + size * i / steps, a2 = py1 + size * (i + 1) / steps;
            c.gradientV(hx1, a1, hx2, a2, ColorSetting.fromHsv(i / (float) steps, 1f, 1f, 255), ColorSetting.fromHsv((i + 1) / (float) steps, 1f, 1f, 255));
        }
        c.outline(hx1 - 1, py1 - 1, hx2 + 1, py2 + 1, 2, t.border);
        int hy = py1 + Math.round(hsv[0] * size);
        c.rect(hx1 - 2, hy - 1, hx2 + 2, hy + 1, 0xFFFFFFFF);
        Hit hue = new Hit() {
            boolean press(double mx, double my, int b) { drag(mx, my); return true; }
            void drag(double mx, double my) { hsv[0] = clampF((float) (my - py1) / (py2 - py1)) * 0.999f; apply(m, cs, hsv); }
            boolean draggable() { return true; }
        };
        hue.owner = cs;
        label("color.hue");
        hit(hue, hx1 - 2, py1, hx2 + 2, py2);

        int nx = hx2 + 6;
        if (cs.hasAlpha()) {
            final int ax1 = nx, ax2 = nx + 8;
            c.rect(ax1, py1, ax2, py2, 0xFF3A3A3A);
            c.gradientV(ax1, py1, ax2, py2, cs.get() | 0xFF000000, cs.get() & 0x00FFFFFF);
            c.outline(ax1 - 1, py1 - 1, ax2 + 1, py2 + 1, 2, t.border);
            int ay = py1 + Math.round((1f - hsv[3]) * size);
            c.rect(ax1 - 2, ay - 1, ax2 + 2, ay + 1, 0xFFFFFFFF);
            Hit al = new Hit() {
                boolean press(double mx, double my, int b) { drag(mx, my); return true; }
                void drag(double mx, double my) { hsv[3] = 1f - clampF((float) (my - py1) / (py2 - py1)); apply(m, cs, hsv); }
                boolean draggable() { return true; }
            };
            al.owner = cs;
            label("color.alpha");
            hit(al, ax1 - 2, py1, ax2 + 2, py2);
            nx = ax2 + 6;
        }
        if (nx + 20 < x2 - 6) {
            c.round(nx, py1, Math.min(x2 - 8, nx + 26), py1 + 18, 3, cs.get());
            c.outline(nx, py1, Math.min(x2 - 8, nx + 26), py1 + 18, 3, t.border);
        }
    }

    private static float clampF(float v) { return Math.max(0f, Math.min(1f, v)); }

    private void apply(Module m, ColorSetting cs, float[] hsv) {
        int a = cs.hasAlpha() ? Math.round(hsv[3] * 255) : 255;
        cs.set(ColorSetting.fromHsv(hsv[0], hsv[1], hsv[2], a));
        svc.settingChanged(m, cs);
    }

    private void drawKeybind(final Module m, final KeybindSetting ks, int rx, int y1) {
        Theme t = theme;
        int fh = c.fontHeight();
        boolean cap = capture == ks;
        String txt = cap ? "Press a key..." : ks.get() < 0 ? "None" : ks.keyName();
        int kw = Math.max(40, c.textWidth(txt) + 12);
        int by1 = y1 + 4, by2 = y1 + fh + 10;
        float hv = hover("kb." + m.id() + ks.name(), rx - kw, by1, rx, by2);
        float pulse = cap ? 0.6f + 0.4f * (float) Math.sin(now / 1.5e8) : 0f;
        c.round(rx - kw, by1, rx, by2, 3, Theme.mix(0xFF1A1C31, t.cardHover, hv));
        c.outline(rx - kw, by1, rx, by2, 3, cap ? Theme.alpha(t.secondary, pulse) : t.border);
        c.icon("keyboard", rx - kw + 3, by1 + 1, 1, t.textSecondary);
        c.text(txt, rx - kw + 16, by1 + 3, cap ? t.accent : ks.get() < 0 ? t.textDisabled : t.text, false);
        Hit kh = new Hit() {
            boolean press(double mx, double my, int b) { capture = capture == ks ? null : ks; return true; }
        };
        kh.owner = KEY_OWNER;
        label("set:" + ks.name());
        hit(kh, rx - kw, by1, rx, by2);
    }

    private void drawResizeGrip() {
        int gx = x + w - 3, gy = y + h - 3;
        float hv = hover("resize", gx - 9, gy - 9, gx + 3, gy + 3);
        int col = Theme.mix(Theme.withAlpha(theme.textSecondary, 0x55), theme.accent, hv);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j <= i; j++) c.rect(gx - 2 - j * 3, gy - 2 - (i - j) * 3, gx - j * 3, gy - (i - j) * 3, col);
        }
        Hit r = new Hit() {
            boolean press(double mx, double my, int b) {
                if (b != 0) return false;
                resizing = true;
                resizeMx = mx; resizeMy = my;
                resizeStartW = w; resizeStartH = h;
                return true;
            }
            void drag(double mx, double my) {
                customWpx = (int) Math.round((resizeStartW + (mx - resizeMx)) * sf);
                customHpx = (int) Math.round((resizeStartH + (my - resizeMy)) * sf);
            }
            void release(double mx, double my) { resizing = false; }
            boolean draggable() { return true; }
        };
        label("resize");
        hit(r, gx - 9, gy - 9, gx + 3, gy + 3);
    }

    // ---- hit helpers ---------------------------------------------------------------------------

    private String pendingLabel;

    /** Names the next recorded hit region (tests and the interaction script find controls by it). */
    private void label(String l) { pendingLabel = l; }

    private void hit(Hit hit, int x1, int y1, int x2, int y2) {
        hit.label = pendingLabel;
        pendingLabel = null;
        if (closing) return;
        // record only the visible (clipped) part so scrolled-away rows cannot be clicked
        int[] clip = clipRect(x1, y1, x2, y2);
        if (clip == null) return;
        hit.x1 = clip[0]; hit.y1 = clip[1]; hit.x2 = clip[2]; hit.y2 = clip[3];
        hits.add(hit);
    }

    private int[] clipRect(int x1, int y1, int x2, int y2) { return c.intersect(x1, y1, x2, y2); }

    private void hitBlock(int x1, int y1, int x2, int y2) {
        hit(new Hit() {
            boolean press(double mx, double my, int b) { return true; }
        }, x1, y1, x2, y2);
    }

    private void dragZone(int x1, int y1, int x2, int y2) {
        hit(new Hit() {
            boolean press(double mx, double my, int b) {
                if (b != 0) return false;
                dragging = true;
                dragDx = mx - x;
                dragDy = my - y;
                return true;
            }
        }, x1, y1, x2, y2);
    }

    private float hover(String id, int x1, int y1, int x2, int y2) {
        Tween t = hovers.get(id);
        if (t == null) { t = new Tween(0f, Tween.HOVER); hovers.put(id, t); }
        boolean in = !closing && !dragging && mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2 && c.inClip(mouseX, mouseY);
        t.target(in ? 1f : 0f, now);
        return t.value(now);
    }

    // ---- input ----------------------------------------------------------------------------------

    /** @return true when the click was inside the GUI (it never reaches the game then) */
    public boolean mouseClicked(double mx, double my, int button) {
        mouseX = mx;
        mouseY = my;
        if (closing) return true;
        if (!placed) return false;
        Hit target = null;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.contains(mx, my) && h.press(mx, my, button)) { target = h; break; }
        }
        if (target == null || target.owner != editing) commitEdit();
        if (openDropdown != null && (target == null || target.owner != openDropdown)) openDropdown = null;
        if (openColor != null && (target == null || target.owner != openColor)) { openColor = null; colorHsv = null; }
        if (capture != null && target != null && !isKeyHit(target)) capture = null;
        if (target != null && (target.draggable() || resizing)) active = target;
        boolean inside = mx >= x && mx < x + w && my >= y && my < y + h;
        return inside || target != null;
    }

    private static final Object KEY_OWNER = new Object();

    private boolean isKeyHit(Hit h) { return h.owner == KEY_OWNER; }

    public boolean mouseReleased(double mx, double my, int button) {
        boolean was = dragging || active != null;
        if (active != null) active.release(mx, my);
        active = null;
        dragging = false;
        resizing = false;
        return was;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        mouseX = mx;
        mouseY = my;
        if (active != null) { active.drag(mx, my); return true; }
        if (!dragging) return false;
        moveTo((int) Math.round(mx - dragDx), (int) Math.round(my - dragDy), lastSw, lastSh);
        return true;
    }

    private int lastSw = 854, lastSh = 480;

    /** Wheel: {@code amount} in notches, positive = up. Negative coordinates mean "last mouse". */
    public boolean mouseScrolled(double mx, double my, double amount) {
        if (closing || amount == 0) return false;
        if (mx < 0 || my < 0) { mx = mouseX; my = mouseY; }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.contains(mx, my) && h.scroll(amount)) return true;
        }
        return false;
    }

    /**
     * Portable (GLFW numbered) key press.
     * @return true when consumed; false lets the version screen do its default handling
     */
    public boolean keyPressed(int key) {
        if (closing) return true;
        if (capture != null) {
            if (key == Keys.ESCAPE) { capture = null; return true; }
            int bound = key == Keys.BACKSPACE || key == Keys.DELETE ? Keys.NONE : key;
            if (bound != Keys.NONE && !Keys.bindable(bound)) return true;
            Object target = capture;
            capture = null;
            if (target == GUI_KEY) {
                if (bound == Keys.NONE) { svc.toast(Toasts.Kind.ERROR, "CLIENT", "The ClickGUI key cannot be removed."); return true; }
                svc.setGuiKey(bound);
                svc.toast(Toasts.Kind.SUCCESS, "CLIENT", "ClickGUI key set to " + Keys.name(bound) + ".");
            } else if (target instanceof Module) {
                Module m = (Module) target;
                m.setKeyBind(bound);
                svc.toast(Toasts.Kind.SUCCESS, m.getName(), bound == Keys.NONE ? "Keybind removed." : "Bound to " + Keys.name(bound) + ".");
            } else if (target instanceof KeybindSetting) {
                KeybindSetting ks = (KeybindSetting) target;
                ks.set(bound);
                Module owner = settingsModule != null ? settingsModule : selectedModule;
                if (owner != null) svc.settingChanged(owner, ks);
            }
            return true;
        }
        if (editing != null) {
            if (key == Keys.ENTER || key == Keys.KP_ENTER || key == Keys.TAB) { commitEdit(); return true; }
            if (key == Keys.ESCAPE) { editing = null; editingModule = null; return true; }
            if (key == Keys.BACKSPACE) { if (editText.length() > 0) editText.setLength(editText.length() - 1); return true; }
            return true; // characters arrive through charTyped
        }
        if (key == Keys.ESCAPE) {
            if (openDropdown != null) { openDropdown = null; return true; }
            if (openColor != null) { openColor = null; colorHsv = null; return true; }
            if (settingsModule != null) { closeSettings(); return true; }
            svc.requestClose();
            return true;
        }
        if (key == svc.guiKey()) { svc.requestClose(); return true; }
        if (key == Keys.UP || key == Keys.DOWN || key == Keys.PAGE_UP || key == Keys.PAGE_DOWN) {
            Scroll sc = settingsModule != null ? settingsScroll : scrolls.get(selected);
            float d = key == Keys.UP ? -20 : key == Keys.DOWN ? 20 : key == Keys.PAGE_UP ? -100 : 100;
            sc.by(d);
            return true;
        }
        return false;
    }

    /** A typed character (only used by the number inputs). */
    public boolean charTyped(char ch) {
        if (editing == null || closing) return false;
        boolean integer = editing.isInteger();
        if (ch >= '0' && ch <= '9') editText.append(ch);
        else if (ch == '-' && editText.length() == 0 && editing.min() < 0) editText.append(ch);
        else if ((ch == '.' || ch == ',') && !integer && editText.indexOf(".") < 0) editText.append('.');
        else return true;
        if (editText.length() > 16) editText.setLength(16);
        return true;
    }

    /** Applies the text of the focused number input (invalid text is rejected with a toast). */
    public void commitEdit() {
        NumberSetting n = editing;
        Module m = editingModule;
        editing = null;
        editingModule = null;
        if (n == null) return;
        String s = editText.toString().trim();
        if (s.isEmpty() || s.equals("-") || s.equals(".")) return;
        try {
            double v = Double.parseDouble(s);
            double before = n.get();
            n.set(v);
            if (m != null && n.get() != before) svc.settingChanged(m, n);
            if (n.get() != v) svc.toast(Toasts.Kind.INFO, n.name(), "Clamped to " + n.display() + " (range " + fmt(n.min()) + " to " + fmt(n.max()) + ").");
        } catch (NumberFormatException e) {
            svc.toast(Toasts.Kind.ERROR, n.name(), "'" + s + "' is not a number.");
        }
    }

    private static String fmt(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }

    private void closePopups() {
        openDropdown = null;
        openColor = null;
        colorHsv = null;
    }

    private List<String> wrap(String text, int width, int maxLines) {
        List<String> out = new ArrayList<String>();
        if (text == null || text.isEmpty()) return out;
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String cand = line.length() == 0 ? word : line + " " + word;
            if (c.textWidth(cand) <= width) { line.setLength(0); line.append(cand); continue; }
            if (line.length() > 0) out.add(line.toString());
            line.setLength(0);
            line.append(word);
            if (out.size() == maxLines) break;
        }
        if (line.length() > 0 && out.size() < maxLines) out.add(line.toString());
        if (out.size() == maxLines) out.set(maxLines - 1, c.ellipsize(out.get(maxLines - 1) + " ...", width));
        return out;
    }

    // ---- config section ---------------------------------------------------------------------

    /** Theme, position, size and last category, saved in the "gui" section of the config. */
    public ConfigManager.Section configSection() {
        return new ConfigManager.Section() {
            public String name() { return "gui"; }

            public Map<String, Object> save() {
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("theme", theme.name);
                m.put("category", selected.name());
                m.put("x", round3(posFx));
                m.put("y", round3(posFy));
                m.put("customSize", customWpx > 0);
                m.put("width", customWpx > 0 ? customWpx : w * sf);
                m.put("height", customHpx > 0 ? customHpx : h * sf);
                m.put("guiKey", Keys.name(svc.guiKey()));
                return m;
            }

            public void load(Map<String, Object> d) {
                posFx = clampF((float) Json.num(d, "x", 0.5));
                posFy = clampF((float) Json.num(d, "y", 0.5));
                if (Json.bool(d, "customSize", false)) {
                    customWpx = (int) Json.num(d, "width", 0);
                    customHpx = (int) Json.num(d, "height", 0);
                } else {
                    customWpx = customHpx = 0;
                }
                try {
                    Category cat = Category.valueOf(Json.str(d, "category", "COMBAT"));
                    selected = cat;
                    sidebarT.set(cat.ordinal());
                } catch (IllegalArgumentException ignored) { /* unknown category: keep current */ }
                int k = Keys.parse(Json.str(d, "guiKey", "RSHIFT"));
                if (k != Keys.NONE) svc.setGuiKey(k);
            }

            public void reset() {
                posFx = posFy = 0.5f;
                customWpx = customHpx = 0;
                selected = Category.COMBAT;
                sidebarT.set(0);
                selectedModule = null;
                settingsModule = null;
                svc.setGuiKey(Keys.RIGHT_SHIFT);
            }
        };
    }

    private static double round3(float f) { return Math.round(f * 1000) / 1000.0; }

    // ---- smooth scrolling ---------------------------------------------------------------------

    static final class Scroll {
        float target, current, max;
        long last = -1;

        void setMax(float m) {
            max = m;
            target = Math.max(0, Math.min(target, max));
        }

        void by(double d) { target = (float) Math.max(0, Math.min(max, target + d)); }

        void reset() { target = current = 0; last = -1; }

        float update(long now) {
            if (last < 0) { last = now; current = target; return current; }
            float dt = Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            current += (target - current) * (1f - (float) Math.exp(-16f * dt));
            if (Math.abs(target - current) < 0.3f) current = target;
            current = Math.max(0, Math.min(max, current));
            return current;
        }
    }

}
