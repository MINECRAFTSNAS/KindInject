package com.kindinject.clickgui;

import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.client.settings.Setting;

import java.util.EnumMap;
import java.util.Map;

/**
 * Version independent ClickGUI: layout, hit testing, dragging and animation. Each Minecraft version
 * supplies a {@link GuiRenderer} and forwards its screen callbacks here, in GUI-scaled coordinates.
 */
public final class ClickGUI {

    /** Side effects the GUI asks for; implemented by the manager. */
    public interface Actions {
        void toggle(Module module);
        void settingChanged(Module module, Setting<?> setting);
        void close();
    }

    static final int HEADER = 24, TABS = 20, FOOTER = 16, PAD = 8;

    private final ModuleManager modules;
    private final Theme theme;
    private final String versionLabel;
    private final Actions actions;
    private final Map<Category, CategoryPanel> panels = new EnumMap<Category, CategoryPanel>(Category.class);
    private final Animation tabSlide = new Animation(0f, 16f);
    private final Animation openAnim = new Animation(0f, 18f);

    private Category selected = Category.COMBAT;
    private int x = Integer.MIN_VALUE, y;
    private int w, h;
    private boolean dragging;
    private double dragDx, dragDy;
    private String toast;
    private int fontHeight = 9;
    private long toastUntil;

    public ClickGUI(ModuleManager modules, Theme theme, String versionLabel, Actions actions) {
        this.modules = modules;
        this.theme = theme;
        this.versionLabel = versionLabel;
        this.actions = actions;
        rebuild();
    }

    /** Re-reads the module list (e.g. after modules were registered). */
    public void rebuild() {
        panels.clear();
        for (Category c : Category.values()) panels.put(c, new CategoryPanel(c, modules.byCategory(c)));
    }

    public Category selected() { return selected; }
    public void select(Category c) { selected = c; }
    public int x() { return x; }
    public int y() { return y; }
    public int width() { return w; }
    public int height() { return h; }
    public boolean dragging() { return dragging; }
    public Map<Category, CategoryPanel> panels() { return panels; }

    public void showToast(String text, long nowNanos) {
        toast = text;
        toastUntil = nowNanos + 2_500_000_000L;
    }

    public void onOpen() { openAnim.target(1f); dragging = false; }

    public void onClose() { openAnim.target(0f); dragging = false; }

    /** Clamps size and position to the current screen (handles resolution / GUI scale changes). */
    void layout(int sw, int sh) {
        w = Math.max(200, Math.min(theme.width, sw - 10));
        h = Math.max(140, Math.min(theme.height, sh - 10));
        if (x == Integer.MIN_VALUE) { x = (sw - w) / 2; y = (sh - h) / 2; }
        x = Math.max(0, Math.min(x, sw - w));
        y = Math.max(0, Math.min(y, sh - h));
    }

    public void render(GuiRenderer r, double mx, double my, long now) {
        layout(r.screenWidth(), r.screenHeight());
        if (dragging) {
            x = (int) (mx - dragDx);
            y = (int) (my - dragDy);
            layout(r.screenWidth(), r.screenHeight());
        }
        float open = openAnim.update(now);
        int yo = (int) ((1f - open) * 8);
        Theme t = theme;
        int x1 = x, y1 = y + yo, x2 = x + w, y2 = y + h + yo;

        Draw.shadow(r, x1, y1, x2, y2, t.radius, t.shadow);
        Draw.roundRect(r, x1, y1, x2, y2, t.radius, t.background);

        // header
        Draw.roundRect(r, x1, y1, x2, y1 + HEADER, t.radius, t.header);
        r.rect(x1, y1 + HEADER - t.radius, x2, y1 + HEADER, t.header);
        int hy = y1 + (HEADER - r.fontHeight()) / 2 + 1;
        r.rect(x1 + PAD, hy - 1, x1 + PAD + 3, hy + r.fontHeight() - 1, t.accent);
        r.text("CLIENT", x1 + PAD + 7, hy, t.text, true);
        String ver = versionLabel;
        int closeX = x2 - PAD - r.textWidth("x");
        boolean closeHover = Draw.inside(mx, my, closeX - 4, y1, x2, y1 + HEADER);
        r.text("x", closeX, hy, closeHover ? 0xFFFF6B6B : t.textDim, false);
        r.text(ver, closeX - 10 - r.textWidth(ver), hy, t.textDim, false);

        // tabs
        Category[] cats = Category.values();
        int tabY = y1 + HEADER + 4;
        int tabW = (w - PAD * 2) / cats.length;
        tabSlide.target(selected.ordinal());
        // Animation works in [0,1] units for any target; use it as a float position here
        float slide = tabSlide.update(now);
        for (int i = 0; i < cats.length; i++) {
            int tx = x1 + PAD + i * tabW;
            String label = cats[i].displayName().toUpperCase();
            boolean hover = Draw.inside(mx, my, tx, tabY, tx + tabW, tabY + TABS);
            int color = cats[i] == selected ? t.text : (hover ? Draw.mix(t.textDim, t.text, 0.5f) : t.textDim);
            r.text(label, tx + (tabW - r.textWidth(label)) / 2, tabY + 4, color, false);
        }
        int ux = (int) (x1 + PAD + slide * tabW);
        r.rect(ux + 6, tabY + TABS - 4, ux + tabW - 6, tabY + TABS - 2, t.accent);
        r.rect(x1 + PAD, tabY + TABS - 1, x2 - PAD, tabY + TABS, 0x22FFFFFF);

        // content
        int cy = tabY + TABS + 6;
        r.text(selected.displayName(), x1 + PAD, cy, t.text, true);
        fontHeight = r.fontHeight();
        int listY = cy + r.fontHeight() + 5;
        int maxY = y2 - FOOTER - 2;
        panels.get(selected).render(r, t, x1 + PAD, listY, w - PAD * 2, maxY, mx, my, now);

        // footer
        int fy = y2 - FOOTER + (FOOTER - r.fontHeight()) / 2;
        String hint = "RIGHT SHIFT";
        r.text(hint, x2 - PAD - r.textWidth(hint), fy, t.textDim, false);
        if (toast != null && now < toastUntil) {
            r.text(toast, x1 + PAD, fy, t.accent, false);
        } else {
            r.text(modules.enabledModules().size() + " enabled", x1 + PAD, fy, t.textDim, false);
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (x == Integer.MIN_VALUE || !Draw.inside(mx, my, x, y, x + w, y + h)) return false;
        // close button
        if (button == 0 && Draw.inside(mx, my, x + w - PAD - 10, y, x + w, y + HEADER)) {
            actions.close();
            return true;
        }
        if (button == 0 && Draw.inside(mx, my, x, y, x + w, y + HEADER)) {
            dragging = true;
            dragDx = mx - x;
            dragDy = my - y;
            return true;
        }
        Category[] cats = Category.values();
        int tabY = y + HEADER + 4;
        int tabW = (w - PAD * 2) / cats.length;
        for (int i = 0; i < cats.length; i++) {
            int tx = x + PAD + i * tabW;
            if (Draw.inside(mx, my, tx, tabY, tx + tabW, tabY + TABS)) {
                selected = cats[i];
                return true;
            }
        }
        int listY = tabY + TABS + 6 + fontHeight + 5; // same layout as render()
        panels.get(selected).click(x + PAD, listY, w - PAD * 2, y + h - FOOTER - 2, mx, my, button, actions);
        return true; // clicks inside the window never fall through to the game
    }

    public boolean mouseReleased(double mx, double my, int button) {
        boolean was = dragging;
        dragging = false;
        return was;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (!dragging) return false;
        x = (int) (mx - dragDx);
        y = (int) (my - dragDy);
        return true;
    }
}
