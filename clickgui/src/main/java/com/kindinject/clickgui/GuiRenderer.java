package com.kindinject.clickgui;

/** Minimal drawing surface implemented separately for 1.8.9 (Gui/FontRenderer) and 1.21.11 (GuiGraphics). */
public interface GuiRenderer {
    int screenWidth();
    int screenHeight();
    /** Filled rectangle, x2/y2 exclusive, ARGB color. */
    void rect(int x1, int y1, int x2, int y2, int argb);
    void text(String text, int x, int y, int argb, boolean shadow);
    int textWidth(String text);
    int fontHeight();
}
