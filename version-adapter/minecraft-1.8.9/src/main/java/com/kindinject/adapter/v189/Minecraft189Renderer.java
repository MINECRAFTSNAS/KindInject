package com.kindinject.adapter.v189;

import com.kindinject.adapter.HookException;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.clickgui.GuiRenderer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/**
 * GuiRenderer on the legacy 1.8.9 pipeline: Gui.drawRect / Gui.drawGradientRect / FontRenderer in
 * ScaledResolution coordinates, transforms through GlStateManager's matrix stack. Only called from
 * the render thread (GuiIngame / GuiScreen draw hooks). {@link #begin()} / {@link #end()} save and
 * restore the blend state and the current color so vanilla rendering after us is unaffected.
 */
public final class Minecraft189Renderer implements GuiRenderer {
    private static final int GL_BLEND = 0x0BE2;

    private final Object minecraft;
    private final Method drawRect, drawGradient, drawShadow, drawPlain, stringWidth, srWidth, srHeight, srScale;
    private final Method glPush, glPop, glTranslate, glScale, glEnableBlend, glDisableBlend, glBlendFunc, glColor;
    private final Field fontField, fontHeight;
    private final Constructor<?> scaledRes;
    private final Object guiHelper;
    private final Method glIsEnabled;
    private int width, height, scale = 2, depth;
    private boolean blendWasOn;

    public Minecraft189Renderer(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        drawRect = m.resolveMethod(cl, M_DRAW_RECT);
        drawGradient = m.resolveMethod(cl, M_DRAW_GRADIENT);
        drawShadow = m.resolveMethod(cl, M_DRAW_STRING_SHADOW);
        drawPlain = m.resolveMethod(cl, M_DRAW_STRING);
        stringWidth = m.resolveMethod(cl, M_STRING_WIDTH);
        fontField = m.resolveField(cl, F_FONT_RENDERER);
        fontHeight = m.resolveField(cl, F_FONT_HEIGHT);
        srWidth = m.resolveMethod(cl, M_SR_WIDTH);
        srHeight = m.resolveMethod(cl, M_SR_HEIGHT);
        srScale = m.resolveMethod(cl, M_SR_SCALE);
        glPush = m.resolveMethod(cl, M_GL_PUSH);
        glPop = m.resolveMethod(cl, M_GL_POP);
        glTranslate = m.resolveMethod(cl, M_GL_TRANSLATE);
        glScale = m.resolveMethod(cl, M_GL_SCALE);
        glEnableBlend = m.resolveMethod(cl, M_GL_ENABLE_BLEND);
        glDisableBlend = m.resolveMethod(cl, M_GL_DISABLE_BLEND);
        glBlendFunc = m.resolveMethod(cl, M_GL_BLEND_FUNC);
        glColor = m.resolveMethod(cl, M_GL_COLOR);
        Class<?> sr = m.resolveClass(cl, SCALED_RES);
        scaledRes = MappingTable.findConstructor(sr, "(L" + m.c(MINECRAFT) + ";)V");
        if (scaledRes == null) throw new HookException("ScaledResolution(Minecraft) constructor not found");
        try {
            // a plain Gui instance gives access to the protected drawGradientRect
            Constructor<?> gc = m.resolveClass(cl, GUI).getDeclaredConstructor();
            gc.setAccessible(true);
            guiHelper = gc.newInstance();
            Class<?> gl11 = Class.forName("org.lwjgl.opengl.GL11", false, cl);
            glIsEnabled = gl11.getMethod("glIsEnabled", int.class);
        } catch (ReflectiveOperationException e) {
            throw new HookException("1.8.9 renderer setup failed", e);
        }
    }

    /** Re-reads the scaled resolution. Call once per frame before drawing. */
    public Minecraft189Renderer beginFrame() {
        try {
            Object res = scaledRes.newInstance(minecraft);
            width = (Integer) Reflect.call(srWidth, res);
            height = (Integer) Reflect.call(srHeight, res);
            scale = Math.max(1, (Integer) Reflect.call(srScale, res));
        } catch (ReflectiveOperationException e) {
            throw new HookException("ScaledResolution failed", e);
        }
        return this;
    }

    private Object font() { return Reflect.get(fontField, minecraft); }

    public int screenWidth() { return width; }
    public int screenHeight() { return height; }
    public int scaleFactor() { return scale; }

    public void rect(int x1, int y1, int x2, int y2, int argb) {
        if (x2 <= x1 || y2 <= y1) return;
        Reflect.call(drawRect, null, x1, y1, x2, y2, argb);
    }

    public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        if (x2 <= x1 || y2 <= y1) return;
        Reflect.call(drawGradient, guiHelper, x1, y1, x2, y2, top, bottom);
    }

    public void text(String text, int x, int y, int argb, boolean shadow) {
        // drawRect leaves blending off; translucent text (fades) needs it on
        Reflect.call(glEnableBlend, null);
        Reflect.call(glBlendFunc, null, 770, 771, 1, 0);
        if (shadow) Reflect.call(drawShadow, font(), text, (float) x, (float) y, argb);
        else Reflect.call(drawPlain, font(), text, x, y, argb);
    }

    public int textWidth(String text) { return (Integer) Reflect.call(stringWidth, font(), text); }

    public int fontHeight() { return Reflect.getInt(fontHeight, font()); }

    public boolean supportsTransform() { return true; }

    public void pushTransform(float tx, float ty, float s) {
        Reflect.call(glPush, null);
        depth++;
        Reflect.call(glTranslate, null, tx, ty, 0f);
        Reflect.call(glScale, null, s, s, 1f);
    }

    public void popTransform() {
        if (depth == 0) return;
        depth--;
        Reflect.call(glPop, null);
    }

    public void begin() {
        depth = 0;
        Object on = Reflect.call(glIsEnabled, null, GL_BLEND);
        blendWasOn = Boolean.TRUE.equals(on);
    }

    public void end() {
        while (depth > 0) popTransform();
        if (blendWasOn) Reflect.call(glEnableBlend, null); else Reflect.call(glDisableBlend, null);
        Reflect.call(glColor, null, 1f, 1f, 1f, 1f);
    }
}
