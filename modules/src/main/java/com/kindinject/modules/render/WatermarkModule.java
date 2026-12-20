package com.kindinject.modules.render;

import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.clickgui.Draw;
import com.kindinject.clickgui.GuiRenderer;

/** Cosmetic HUD label. Drawn from the real Render2D hook, so it doubles as a hook check. */
public final class WatermarkModule extends Module {
    private final String text;

    public WatermarkModule(String versionLabel) {
        super("HUD Watermark", "Shows the client name on the HUD", Category.RENDER);
        this.text = "KindInject " + versionLabel;
    }

    @Override public void onEnable() {}
    @Override public void onDisable() {}

    @Override
    public void onRender2D(Object renderer) {
        if (!(renderer instanceof GuiRenderer)) return;
        GuiRenderer r = (GuiRenderer) renderer;
        int w = r.textWidth(text) + 10;
        Draw.roundRect(r, 4, 4, 4 + w, 4 + r.fontHeight() + 6, 3, 0xB0141519);
        r.rect(4, 4, 6, 4 + r.fontHeight() + 6, 0xFF7C5CFF);
        r.text(text, 9, 7, 0xFFE8E9ED, true);
    }
}
