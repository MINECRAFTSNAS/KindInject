package com.kindinject.modules.render;

import com.kindinject.clickgui.Draw;
import com.kindinject.clickgui.GuiRenderer;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.BooleanSetting;
import com.kindinject.client.settings.ColorSetting;
import com.kindinject.client.settings.ModeSetting;

/** Cosmetic HUD label. Drawn from the real Render2D hook, so it doubles as a hook check. */
public final class WatermarkModule extends Module {
    private final String text;
    public final ModeSetting position = addSetting(new ModeSetting("Position", "Top Left", "Top Left", "Top Right").dropdown());
    public final ColorSetting accent = addSetting(new ColorSetting("Accent", 0xFF713CF5, false));
    public final BooleanSetting showVersion = addSetting(new BooleanSetting("Show Version", true));

    public WatermarkModule(String versionLabel) {
        super("HUD Watermark", "Shows the client name on the HUD", Category.RENDER, true);
        this.text = versionLabel;
    }

    @Override public String iconId() { return "hud"; }
    @Override public void onEnable() {}
    @Override public void onDisable() {}

    public String label() { return showVersion.get() ? "KindInject " + text : "KindInject"; }

    @Override
    public void onRender2D(Object renderer) {
        if (!(renderer instanceof GuiRenderer)) return;
        GuiRenderer r = (GuiRenderer) renderer;
        String label = label();
        int w = r.textWidth(label) + 10, hgt = r.fontHeight() + 6;
        int x = "Top Right".equals(position.get()) ? r.screenWidth() - 4 - w : 4;
        r.begin();
        try {
            Draw.roundRect(r, x, 4, x + w, 4 + hgt, 3, 0xB0141519);
            r.rect(x, 4, x + 2, 4 + hgt, accent.get());
            r.text(label, x + 5, 7, 0xFFE8E9ED, true);
        } finally {
            r.end();
        }
    }
}
