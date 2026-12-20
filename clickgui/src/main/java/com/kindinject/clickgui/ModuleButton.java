package com.kindinject.clickgui;

import com.kindinject.client.module.Module;
import com.kindinject.client.settings.Setting;

import java.util.ArrayList;
import java.util.List;

/** A module row with an animated ON/OFF switch. Right click expands its settings. */
public final class ModuleButton {
    public static final int HEIGHT = 20;

    private final Module module;
    private final Animation toggle;
    private final List<SettingComponent> settings = new ArrayList<SettingComponent>();
    private boolean expanded;

    public ModuleButton(Module module) {
        this.module = module;
        this.toggle = new Animation(module.isEnabled() ? 1f : 0f, 14f);
        for (Setting<?> s : module.getSettings()) settings.add(new SettingComponent(s));
    }

    public Module module() { return module; }
    public boolean expanded() { return expanded; }
    public List<SettingComponent> settings() { return settings; }

    public int height() {
        return HEIGHT + (expanded ? settings.size() * SettingComponent.HEIGHT : 0);
    }

    public void render(GuiRenderer r, Theme t, int x, int y, int w, double mx, double my, long now) {
        toggle.target(module.isEnabled() ? 1f : 0f);
        float a = toggle.update(now);
        boolean hover = Draw.inside(mx, my, x, y, x + w, y + HEIGHT);
        Draw.roundRect(r, x, y, x + w, y + HEIGHT - 2, 3, hover ? t.rowHover : t.row);
        int ty = y + (HEIGHT - 2 - r.fontHeight()) / 2 + 1;
        r.text(module.getName(), x + 7, ty, Draw.mix(t.text, t.accent, a * 0.35f), false);
        if (!settings.isEmpty()) r.text(expanded ? "-" : "+", x + w - 52, ty, t.textDim, false);

        // switch
        int sw = 22, sh = 10;
        int sx = x + w - sw - 8, sy = y + (HEIGHT - 2 - sh) / 2;
        Draw.roundRect(r, sx, sy, sx + sw, sy + sh, sh / 2, Draw.mix(t.switchOff, t.accent, a));
        int kx = sx + 1 + (int) ((sw - sh) * a);
        Draw.roundRect(r, kx, sy + 1, kx + sh - 2, sy + sh - 1, (sh - 2) / 2, t.knob);
        String state = a > 0.5f ? "ON" : "OFF";
        r.text(state, sx - 6 - r.textWidth(state) - (settings.isEmpty() ? 0 : 12), ty, a > 0.5f ? t.accent : t.textDim, false);

        if (expanded) {
            int sy2 = y + HEIGHT;
            for (SettingComponent c : settings) {
                c.render(r, t, x, sy2, w, mx, my);
                sy2 += SettingComponent.HEIGHT;
            }
        }
    }

    /** @return true when the click was consumed. Toggling is delegated to the caller. */
    public boolean click(int x, int y, int w, double mx, double my, int button, ClickGUI.Actions actions) {
        if (Draw.inside(mx, my, x, y, x + w, y + HEIGHT)) {
            if (button == 0) { actions.toggle(module); return true; }
            if (button == 1 && !settings.isEmpty()) { expanded = !expanded; return true; }
            return false;
        }
        if (expanded) {
            int sy = y + HEIGHT;
            for (SettingComponent c : settings) {
                if (Draw.inside(mx, my, x, sy, x + w, sy + SettingComponent.HEIGHT)) {
                    boolean changed = c.click(button);
                    if (changed) actions.settingChanged(module, c.setting());
                    return true;
                }
                sy += SettingComponent.HEIGHT;
            }
        }
        return false;
    }
}
