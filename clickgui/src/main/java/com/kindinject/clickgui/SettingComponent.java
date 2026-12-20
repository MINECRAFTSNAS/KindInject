package com.kindinject.clickgui;

import com.kindinject.client.settings.BooleanSetting;
import com.kindinject.client.settings.ModeSetting;
import com.kindinject.client.settings.NumberSetting;
import com.kindinject.client.settings.Setting;

/** One editable setting row shown under an expanded module. */
public final class SettingComponent {
    public static final int HEIGHT = 14;
    private final Setting<?> setting;

    public SettingComponent(Setting<?> setting) { this.setting = setting; }

    public Setting<?> setting() { return setting; }

    public void render(GuiRenderer r, Theme t, int x, int y, int w, double mx, double my) {
        boolean hover = Draw.inside(mx, my, x, y, x + w, y + HEIGHT);
        r.rect(x, y, x + w, y + HEIGHT, hover ? t.rowHover : t.panel);
        int ty = y + (HEIGHT - r.fontHeight()) / 2 + 1;
        r.text(setting.name(), x + 14, ty, t.textDim, false);
        String v = valueText();
        r.text(v, x + w - 8 - r.textWidth(v), ty, setting instanceof BooleanSetting && ((BooleanSetting) setting).get() ? t.accent : t.text, false);
    }

    String valueText() {
        if (setting instanceof BooleanSetting) return ((BooleanSetting) setting).get() ? "ON" : "OFF";
        if (setting instanceof NumberSetting) {
            double d = ((NumberSetting) setting).get();
            return d == Math.rint(d) ? String.valueOf((long) d) : String.format(java.util.Locale.ROOT, "%.2f", d);
        }
        return setting.serialize();
    }

    /** Left click increases / toggles / cycles, right click decreases numbers. */
    public boolean click(int button) {
        if (setting instanceof BooleanSetting) { ((BooleanSetting) setting).toggle(); return true; }
        if (setting instanceof ModeSetting) { ((ModeSetting) setting).cycle(); return true; }
        if (setting instanceof NumberSetting) {
            NumberSetting n = (NumberSetting) setting;
            double step = (n.max() - n.min()) / 20.0;
            n.set(n.get() + (button == 1 ? -step : step));
            return true;
        }
        return false;
    }
}
