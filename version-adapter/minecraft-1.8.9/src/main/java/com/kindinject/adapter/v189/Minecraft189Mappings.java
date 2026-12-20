package com.kindinject.adapter.v189;

import com.kindinject.adapter.MappingTable;

/**
 * MCP (stable_22) names -> Notch runtime names of the vanilla 1.8.9 client jar.
 * Generated from MCP joined.srg + methods.csv/fields.csv and cross-checked in tests against the
 * real jar; verified again against the live game before any hook is installed.
 */
public final class Minecraft189Mappings {
    private Minecraft189Mappings() {}

    public static final String MINECRAFT = "net/minecraft/client/Minecraft";
    public static final String GUI_SCREEN = "net/minecraft/client/gui/GuiScreen";
    public static final String GUI_INGAME = "net/minecraft/client/gui/GuiIngame";
    public static final String GUI = "net/minecraft/client/gui/Gui";
    public static final String FONT = "net/minecraft/client/gui/FontRenderer";
    public static final String SCALED_RES = "net/minecraft/client/gui/ScaledResolution";
    public static final String ENTITY_RENDERER = "net/minecraft/client/renderer/EntityRenderer";

    public static final String M_GET_MINECRAFT = MINECRAFT + "#getMinecraft";
    public static final String M_RUN_TICK = MINECRAFT + "#runTick";
    public static final String M_DISPATCH_KEYPRESSES = MINECRAFT + "#dispatchKeypresses";
    public static final String M_DISPLAY_GUI_SCREEN = MINECRAFT + "#displayGuiScreen";
    public static final String F_CURRENT_SCREEN = MINECRAFT + "#currentScreen";
    public static final String F_THE_PLAYER = MINECRAFT + "#thePlayer";
    public static final String F_THE_WORLD = MINECRAFT + "#theWorld";
    public static final String F_FONT_RENDERER = MINECRAFT + "#fontRendererObj";
    public static final String M_RENDER_OVERLAY = GUI_INGAME + "#renderGameOverlay";
    public static final String M_RENDER_WORLD_PASS = ENTITY_RENDERER + "#renderWorldPass";
    public static final String M_DRAW_RECT = GUI + "#drawRect";
    public static final String M_DRAW_STRING_SHADOW = FONT + "#drawStringWithShadow";
    public static final String M_DRAW_STRING = FONT + "#drawString";
    public static final String M_STRING_WIDTH = FONT + "#getStringWidth";
    public static final String F_FONT_HEIGHT = FONT + "#FONT_HEIGHT";
    public static final String M_SR_WIDTH = SCALED_RES + "#getScaledWidth";
    public static final String M_SR_HEIGHT = SCALED_RES + "#getScaledHeight";
    public static final String M_SCREEN_INIT = GUI_SCREEN + "#<init>";
    public static final String M_SCREEN_DRAW = GUI_SCREEN + "#drawScreen";
    public static final String M_SCREEN_CLICK = GUI_SCREEN + "#mouseClicked";
    public static final String M_SCREEN_RELEASE = GUI_SCREEN + "#mouseReleased";
    public static final String M_SCREEN_DRAG = GUI_SCREEN + "#mouseClickMove";
    public static final String M_SCREEN_KEY = GUI_SCREEN + "#keyTyped";
    public static final String M_SCREEN_CLOSED = GUI_SCREEN + "#onGuiClosed";
    public static final String M_SCREEN_PAUSES = GUI_SCREEN + "#doesGuiPauseGame";

    public static MappingTable create() {
        return new MappingTable("notch-1.8.9 (MCP stable_22)")
                .cls(MINECRAFT, "ave")
                .cls(GUI_SCREEN, "axu")
                .cls(GUI_INGAME, "avo")
                .cls(GUI, "avp")
                .cls(FONT, "avn")
                .cls(SCALED_RES, "avr")
                .cls(ENTITY_RENDERER, "bfk")
                .staticMethod(M_GET_MINECRAFT, "ave", "A", "()Lave;")
                .method(M_RUN_TICK, "ave", "s", "()V")
                .method(M_DISPATCH_KEYPRESSES, "ave", "Z", "()V")
                .method(M_DISPLAY_GUI_SCREEN, "ave", "a", "(Laxu;)V")
                .field(F_CURRENT_SCREEN, "ave", "m", "Laxu;")
                .field(F_THE_PLAYER, "ave", "h", "Lbew;")
                .field(F_THE_WORLD, "ave", "f", "Lbdb;")
                .field(F_FONT_RENDERER, "ave", "k", "Lavn;")
                .method(M_RENDER_OVERLAY, "avo", "a", "(F)V")
                .method(M_RENDER_WORLD_PASS, "bfk", "a", "(IFJ)V")
                .staticMethod(M_DRAW_RECT, "avp", "a", "(IIIII)V")
                .method(M_DRAW_STRING_SHADOW, "avn", "a", "(Ljava/lang/String;FFI)I")
                .method(M_DRAW_STRING, "avn", "a", "(Ljava/lang/String;III)I")
                .method(M_STRING_WIDTH, "avn", "a", "(Ljava/lang/String;)I")
                .field(F_FONT_HEIGHT, "avn", "a", "I")
                .method(M_SR_WIDTH, "avr", "a", "()I")
                .method(M_SR_HEIGHT, "avr", "b", "()I")
                .method(M_SCREEN_INIT, "axu", "<init>", "()V")
                .method(M_SCREEN_DRAW, "axu", "a", "(IIF)V")
                .method(M_SCREEN_CLICK, "axu", "a", "(III)V")
                .method(M_SCREEN_RELEASE, "axu", "b", "(III)V")
                .method(M_SCREEN_DRAG, "axu", "a", "(IIIJ)V")
                .method(M_SCREEN_KEY, "axu", "a", "(CI)V")
                .method(M_SCREEN_CLOSED, "axu", "m", "()V")
                .method(M_SCREEN_PAUSES, "axu", "d", "()Z");
    }
}
