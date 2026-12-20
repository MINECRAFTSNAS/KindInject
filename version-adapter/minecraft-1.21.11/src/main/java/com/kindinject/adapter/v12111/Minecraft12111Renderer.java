package com.kindinject.adapter.v12111;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.clickgui.GuiRenderer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/**
 * GuiRenderer over the modern GuiGraphics API. GuiGraphics in 1.21.11 records draw calls into the
 * GUI render state that the game submits later, so we only ever draw through the instance the game
 * handed to the hook for the current frame.
 */
public final class Minecraft12111Renderer implements GuiRenderer {
    private final Object minecraft;
    private final Method fill, drawString, guiWidth, guiHeight, fontWidth;
    private final Field font, lineHeight;
    private Object graphics;

    public Minecraft12111Renderer(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        fill = m.resolveMethod(cl, M_FILL);
        drawString = m.resolveMethod(cl, M_DRAW_STRING);
        guiWidth = m.resolveMethod(cl, M_GUI_WIDTH);
        guiHeight = m.resolveMethod(cl, M_GUI_HEIGHT);
        fontWidth = m.resolveMethod(cl, M_FONT_WIDTH);
        font = m.resolveField(cl, F_FONT);
        lineHeight = m.resolveField(cl, F_LINE_HEIGHT);
    }

    public Minecraft12111Renderer with(Object guiGraphics) {
        if (guiGraphics == null) throw new IllegalArgumentException("GuiGraphics is null");
        this.graphics = guiGraphics;
        return this;
    }

    private Object font() { return Reflect.get(font, minecraft); }

    public int screenWidth() { return (Integer) Reflect.call(guiWidth, graphics); }
    public int screenHeight() { return (Integer) Reflect.call(guiHeight, graphics); }

    public void rect(int x1, int y1, int x2, int y2, int argb) {
        if (x2 <= x1 || y2 <= y1) return;
        Reflect.call(fill, graphics, x1, y1, x2, y2, argb);
    }

    public void text(String text, int x, int y, int argb, boolean shadow) {
        Reflect.call(drawString, graphics, font(), text, x, y, argb, shadow);
    }

    public int textWidth(String text) { return (Integer) Reflect.call(fontWidth, font(), text); }

    public int fontHeight() { return Reflect.getInt(lineHeight, font()); }
}
