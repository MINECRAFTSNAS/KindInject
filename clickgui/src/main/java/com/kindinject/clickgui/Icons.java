package com.kindinject.clickgui;

import java.util.HashMap;
import java.util.Map;

/**
 * Pixel icons drawn with rectangles (no textures, no special Unicode glyphs, so they render the
 * same on every version and font). 'X' is a full pixel, 'o' a half transparent one. All icons are
 * 11 x 11 so they align with the 9 unit Minecraft font.
 */
public final class Icons {
    private Icons() {}

    public static final int SIZE = 11;

    private static final Map<String, String[]> ICONS = new HashMap<String, String[]>();

    static {
        put("combat",
                "XX.......XX",
                "XXX.....XXX",
                ".XXX...XXX.",
                "..XXX.XXX..",
                "...XXXXX...",
                "....XXX....",
                "...XXXXX...",
                ".X.XX.XX.X.",
                "..XX...XX..",
                ".XoX...XoX.",
                "XX.......XX");
        put("movement",
                "......XX...",
                "......XX...",
                "...XXXX....",
                "..X.XXX.X..",
                ".X..XXX..X.",
                "....XXX....",
                "...XX.XX...",
                "..XX...XX..",
                "..X.....X..",
                ".XX.....XX.",
                "...........");
        put("player",
                "...XXXXX...",
                "..XXXXXXX..",
                "..XXXXXXX..",
                "..XXXXXXX..",
                "...XXXXX...",
                "...........",
                "..XXXXXXX..",
                ".XXXXXXXXX.",
                "XXXXXXXXXXX",
                "XXXXXXXXXXX",
                "...........");
        put("render",
                "XXXXXXXXXXX",
                "X.........X",
                "X.ooooooo.X",
                "X.ooooooo.X",
                "X.ooooooo.X",
                "X.........X",
                "XXXXXXXXXXX",
                "....XXX....",
                "....XXX....",
                "..XXXXXXX..",
                "...........");
        put("other",
                ".....X.....",
                "...XXoXX...",
                ".XXoooooXX.",
                "XXXooooXXXX",
                "X..XXoXX..X",
                "X....X....X",
                "X....X....X",
                "X....X....X",
                ".XX..X..XX.",
                "...XXXXX...",
                ".....X.....");
        put("demo",
                ".....X.....",
                ".....X.....",
                "....XXX....",
                "...XXXXX...",
                "XXXXXXXXXXX",
                "..XXXXXXX..",
                "...XXXXX...",
                "....XXX....",
                ".....X.....",
                ".....X.....",
                "...........");
        put("hud",
                "XXXXXXXXXXX",
                "XoooooooooX",
                "XoXXXooooo X".replace(" ", ""),
                "XoooooooooX",
                "XoooooooooX",
                "XoooooooooX",
                "XoooooooooX",
                "XoooooooooX",
                "XooooXXXXoX",
                "XoooooooooX",
                "XXXXXXXXXXX");
        put("gear",
                "....X.X....",
                ".X.XXXXX.X.",
                "..XXXXXXX..",
                ".XXX...XXX.",
                "XXX.....XXX",
                ".XX.....XX.",
                "XXX.....XXX",
                ".XXX...XXX.",
                "..XXXXXXX..",
                ".X.XXXXX.X.",
                "....X.X....");
        put("close",
                "...........",
                ".X.......X.",
                "..X.....X..",
                "...X...X...",
                "....X.X....",
                ".....X.....",
                "....X.X....",
                "...X...X...",
                "..X.....X..",
                ".X.......X.",
                "...........");
        put("back",
                "...........",
                "....X......",
                "...XX......",
                "..XXX......",
                ".XXXXXXXXX.",
                "XXXXXXXXXX.",
                ".XXXXXXXXX.",
                "..XXX......",
                "...XX......",
                "....X......",
                "...........");
        put("check",
                "...........",
                "...........",
                ".........X.",
                "........XX.",
                ".......XX..",
                ".X....XX...",
                ".XX..XX....",
                "..XXXX.....",
                "...XX......",
                "...........",
                "...........");
        put("error",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                "...........",
                ".....X.....",
                ".....X.....",
                "...........",
                "...........");
        put("info",
                ".....X.....",
                ".....X.....",
                "...........",
                "....XX.....",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                "....XXX....",
                "...........",
                "...........");
        put("save",
                "XXXXXXXXX..",
                "X.XXXXX.XX.",
                "X.XXXXX.XXX",
                "X.......XXX",
                "XXXXXXXXXXX",
                "XX.......XX",
                "XX.XXXXX.XX",
                "XX.......XX",
                "XX.XXXXX.XX",
                "XX.......XX",
                "XXXXXXXXXXX");
        put("load",
                ".....X.....",
                ".....X.....",
                ".....X.....",
                "..X..X..X..",
                "...X.X.X...",
                "....XXX....",
                ".....X.....",
                "X.........X",
                "X.........X",
                "XXXXXXXXXXX",
                "...........");
        put("reset",
                "...XXXXX...",
                "..XX...XX..",
                ".XX.....X..",
                ".X.........",
                "XXX........",
                ".X.......X.",
                ".........X.",
                "..X.....XX.",
                "..XX...XX..",
                "...XXXXX...",
                "...........");
        put("logo",
                ".....X.....",
                "....XXX....",
                "...XXoXX...",
                "..XXoooXX..",
                ".XXoo.ooXX.",
                "XXoo...ooXX",
                ".XXoo.ooXX.",
                "..XXoooXX..",
                "...XXoXX...",
                "....XXX....",
                ".....X.....");
        put("chevron",
                "...........",
                "...........",
                "...........",
                ".X.......X.",
                "..X.....X..",
                "...X...X...",
                "....X.X....",
                ".....X.....",
                "...........",
                "...........",
                "...........");
        put("keyboard",
                "...........",
                "...........",
                "XXXXXXXXXXX",
                "X.X.X.X.X.X",
                "XXXXXXXXXXX",
                "X.X.X.X.X.X",
                "XXXXXXXXXXX",
                "X..XXXXX..X",
                "XXXXXXXXXXX",
                "...........",
                "...........");
    }

    private static void put(String id, String... rows) {
        if (rows.length != SIZE) throw new IllegalStateException("icon " + id + " has " + rows.length + " rows");
        for (String r : rows) if (r.length() != SIZE) throw new IllegalStateException("icon " + id + " row '" + r + "'");
        ICONS.put(id, rows);
    }

    public static boolean has(String id) { return ICONS.containsKey(id); }

    /** Draws icon {@code id} (falls back to "other") with each icon pixel {@code px} units wide. */
    public static void draw(Canvas c, String id, int x, int y, int px, int argb) {
        String[] rows = ICONS.get(id);
        if (rows == null) rows = ICONS.get("other");
        int half = Theme.alpha(argb, 0.45f);
        for (int ry = 0; ry < rows.length; ry++) {
            String row = rows[ry];
            int start = -1;
            char kind = 0;
            for (int rx = 0; rx <= row.length(); rx++) {
                char ch = rx < row.length() ? row.charAt(rx) : '.';
                if (ch != kind) {
                    if (start >= 0 && kind != '.') {
                        c.rect(x + start * px, y + ry * px, x + rx * px, y + (ry + 1) * px, kind == 'o' ? half : argb);
                    }
                    start = rx;
                    kind = ch;
                }
            }
        }
    }
}
