package com.kindinject.clickgui;

/**
 * Drawing surface implemented once per Minecraft version (1.8.9: Gui/FontRenderer/GlStateManager,
 * 1.21.11: GuiGraphics/Font/Matrix3x2fStack). All coordinates are GUI-scaled units, the same
 * space Minecraft uses for its own screens. Everything the ClickGUI draws goes through here.
 */
public interface GuiRenderer {
    int screenWidth();
    int screenHeight();

    /** Filled rectangle, x2/y2 exclusive, ARGB color. */
    void rect(int x1, int y1, int x2, int y2, int argb);

    void text(String text, int x, int y, int argb, boolean shadow);

    int textWidth(String text);

    int fontHeight();

    /** Vertical gradient (top color to bottom color). Default: flat top color. */
    default void gradient(int x1, int y1, int x2, int y2, int top, int bottom) { rect(x1, y1, x2, y2, top); }

    /** GUI scale factor (real pixels per GUI unit). */
    default int scaleFactor() { return 2; }

    /** True when {@link #pushTransform} really scales (used for large text and the open animation). */
    default boolean supportsTransform() { return false; }

    /** Translates to (tx, ty) then scales by {@code scale}. Must be paired with {@link #popTransform}. */
    default void pushTransform(float tx, float ty, float scale) {}

    default void popTransform() {}

    /** Starts a new layer drawn above everything before it (GuiGraphics strata on 1.21.11). */
    default void newLayer() {}

    /** Called before and after a frame of ClickGUI drawing to set up and restore render state. */
    default void begin() {}

    default void end() {}
}
