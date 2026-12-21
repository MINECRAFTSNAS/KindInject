package com.kindinject.clickgui;

/**
 * A clickable region recorded while drawing a frame (immediate mode). Input is tested against the
 * regions of the last drawn frame, so layout code exists only once. Later regions win.
 */
abstract class Hit {
    int x1, y1, x2, y2;
    Object owner;
    String label;

    boolean contains(double mx, double my) { return mx >= x1 && mx < x2 && my >= y1 && my < y2; }

    /** @return true when the press was handled */
    boolean press(double mx, double my, int button) { return false; }

    /** Called while the mouse is held after a handled press (sliders, pickers, window drag). */
    void drag(double mx, double my) {}

    void release(double mx, double my) {}

    /** @return true when the wheel was handled; {@code amount} > 0 scrolls up */
    boolean scroll(double amount) { return false; }

    boolean draggable() { return false; }
}
