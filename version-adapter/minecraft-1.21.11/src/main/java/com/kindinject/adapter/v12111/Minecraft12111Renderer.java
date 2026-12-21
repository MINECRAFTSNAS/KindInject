package com.kindinject.adapter.v12111;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.clickgui.GuiRenderer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/**
 * GuiRenderer over the 1.21.11 GuiGraphics API. GuiGraphics records draw calls into the GUI render
 * state that the game submits later, so we only ever draw through the instance the game handed to
 * the hook for the current frame. Transforms use GuiGraphics.pose() (a JOML Matrix3x2fStack) and
 * are always popped; layers use GuiGraphics.nextStratum().
 */
public final class Minecraft12111Renderer implements GuiRenderer {
    private final Object minecraft;
    private final Method fill, fillGradient, drawString, guiWidth, guiHeight, fontWidth, pose, nextStratum, getWindow, guiScale;
    private final Field font, lineHeight;
    private Method push, pop, translate, scale;
    private Object graphics;
    private int depth;

    public Minecraft12111Renderer(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        fill = m.resolveMethod(cl, M_FILL);
        fillGradient = m.resolveMethod(cl, M_FILL_GRADIENT);
        drawString = m.resolveMethod(cl, M_DRAW_STRING);
        guiWidth = m.resolveMethod(cl, M_GUI_WIDTH);
        guiHeight = m.resolveMethod(cl, M_GUI_HEIGHT);
        fontWidth = m.resolveMethod(cl, M_FONT_WIDTH);
        pose = m.resolveMethod(cl, M_POSE);
        nextStratum = m.resolveMethod(cl, M_NEXT_STRATUM);
        getWindow = m.resolveMethod(cl, M_GET_WINDOW);
        guiScale = m.resolveMethod(cl, M_GUI_SCALE);
        font = m.resolveField(cl, F_FONT);
        lineHeight = m.resolveField(cl, F_LINE_HEIGHT);
        try {
            Class<?> stack = pose.getReturnType(); // org.joml.Matrix3x2fStack from the game's class path
            push = stack.getMethod("pushMatrix");
            pop = stack.getMethod("popMatrix");
            translate = stack.getMethod("translate", float.class, float.class);
            scale = stack.getMethod("scale", float.class, float.class);
        } catch (NoSuchMethodException e) {
            push = pop = translate = scale = null; // drawing still works, only without scaling
        }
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

    public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        if (x2 <= x1 || y2 <= y1) return;
        Reflect.call(fillGradient, graphics, x1, y1, x2, y2, top, bottom);
    }

    public void text(String text, int x, int y, int argb, boolean shadow) {
        Reflect.call(drawString, graphics, font(), text, x, y, argb, shadow);
    }

    public int textWidth(String text) { return (Integer) Reflect.call(fontWidth, font(), text); }

    public int fontHeight() { return Reflect.getInt(lineHeight, font()); }

    public int scaleFactor() {
        Object window = Reflect.call(getWindow, minecraft);
        return Math.max(1, (Integer) Reflect.call(guiScale, window));
    }

    public boolean supportsTransform() { return push != null; }

    public void pushTransform(float tx, float ty, float s) {
        if (push == null) return;
        Object stack = Reflect.call(pose, graphics);
        Reflect.call(push, stack);
        depth++;
        Reflect.call(translate, stack, tx, ty);
        Reflect.call(scale, stack, s, s);
    }

    public void popTransform() {
        if (push == null || depth == 0) return;
        depth--;
        Reflect.call(pop, Reflect.call(pose, graphics));
    }

    public void newLayer() { Reflect.call(nextStratum, graphics); }

    public void begin() { depth = 0; }

    /** Pops any transform a failed draw left behind, so the game's matrix stack stays balanced. */
    public void end() {
        while (depth > 0) popTransform();
    }
}
