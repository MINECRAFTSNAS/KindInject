package com.kindinject.clickgui;

import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;

import java.util.ArrayList;
import java.util.List;

/** The module list of one category. */
public final class CategoryPanel {
    private final Category category;
    private final List<ModuleButton> buttons = new ArrayList<ModuleButton>();

    public CategoryPanel(Category category, List<Module> modules) {
        this.category = category;
        for (Module m : modules) buttons.add(new ModuleButton(m));
    }

    public Category category() { return category; }
    public List<ModuleButton> buttons() { return buttons; }

    public void render(GuiRenderer r, Theme t, int x, int y, int w, int maxY, double mx, double my, long now) {
        if (buttons.isEmpty()) {
            r.text("No modules in this category", x + 6, y + 6, t.textDim, false);
            return;
        }
        int cy = y;
        int hidden = 0;
        for (ModuleButton b : buttons) {
            if (cy + b.height() > maxY) { hidden++; continue; }
            b.render(r, t, x, cy, w, mx, my, now);
            cy += b.height();
        }
        if (hidden > 0) r.text("+" + hidden + " more", x + 6, maxY - r.fontHeight(), t.textDim, false);
    }

    public boolean click(int x, int y, int w, int maxY, double mx, double my, int button, ClickGUI.Actions actions) {
        int cy = y;
        for (ModuleButton b : buttons) {
            if (cy + b.height() > maxY) continue;
            if (b.click(x, cy, w, mx, my, button, actions)) return true;
            cy += b.height();
        }
        return false;
    }
}
