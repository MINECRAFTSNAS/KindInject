package com.kindinject.adapter.v189;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.clickgui.GuiRenderer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/**
 * GuiRenderer on the legacy 1.8.9 pipeline: Gui.drawRect + FontRenderer, in ScaledResolution
 * coordinates. Only called from the render thread (GuiIngame / GuiScreen draw hooks).
 */
public final class Minecraft189Renderer implements GuiRenderer {
    private final Object minecraft;
    private final Method drawRect, drawShadow, drawPlain, stringWidth, srWidth, srHeight;
    private final Field fontField, fontHeight;
    private final Constructor<?> scaledRes;
    private int width, height;

    public Minecraft189Renderer(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        drawRect = m.resolveMethod(cl, M_DRAW_RECT);
        drawShadow = m.resolveMethod(cl, M_DRAW_STRING_SHADOW);
        drawPlain = m.resolveMethod(cl, M_DRAW_STRING);
        stringWidth = m.resolveMethod(cl, M_STRING_WIDTH);
        fontField = m.resolveField(cl, F_FONT_RENDERER);
        fontHeight = m.resolveField(cl, F_FONT_HEIGHT);
        srWidth = m.resolveMethod(cl, M_SR_WIDTH);
        srHeight = m.resolveMethod(cl, M_SR_HEIGHT);
        Class<?> sr = m.resolveClass(cl, SCALED_RES);
        scaledRes = MappingTable.findConstructor(sr, "(L" + m.c(MINECRAFT) + ";)V");
        if (scaledRes == null) throw new com.kindinject.adapter.HookException("ScaledResolution(Minecraft) constructor not found");
    }

    /** Re-reads the scaled resolution. Call once per frame before drawing. */
    public Minecraft189Renderer beginFrame() {
        try {
            Object res = scaledRes.newInstance(minecraft);
            width = (Integer) Reflect.call(srWidth, res);
            height = (Integer) Reflect.call(srHeight, res);
        } catch (ReflectiveOperationException e) {
            throw new com.kindinject.adapter.HookException("ScaledResolution failed", e);
        }
        return this;
    }

    private Object font() { return Reflect.get(fontField, minecraft); }

    public int screenWidth() { return width; }
    public int screenHeight() { return height; }

    public void rect(int x1, int y1, int x2, int y2, int argb) {
        if (x2 <= x1 || y2 <= y1) return;
        Reflect.call(drawRect, null, x1, y1, x2, y2, argb);
    }

    public void text(String text, int x, int y, int argb, boolean shadow) {
        if (shadow) Reflect.call(drawShadow, font(), text, (float) x, (float) y, argb);
        else Reflect.call(drawPlain, font(), text, x, y, argb);
    }

    public int textWidth(String text) { return (Integer) Reflect.call(stringWidth, font(), text); }

    public int fontHeight() { return Reflect.getInt(fontHeight, font()); }
}
