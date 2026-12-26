package com.kindinject.adapter.v189;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.RuntimeNames;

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
    public static final String GUI_GAME_OVER = "net/minecraft/client/gui/GuiGameOver";
    public static final String GUI_INGAME_MENU = "net/minecraft/client/gui/GuiIngameMenu";
    public static final String GUI_INVENTORY = "net/minecraft/client/gui/inventory/GuiInventory";
    public static final String GUI = "net/minecraft/client/gui/Gui";
    public static final String FONT = "net/minecraft/client/gui/FontRenderer";
    public static final String SCALED_RES = "net/minecraft/client/gui/ScaledResolution";
    public static final String ENTITY_RENDERER = "net/minecraft/client/renderer/EntityRenderer";
    public static final String GL_STATE = "net/minecraft/client/renderer/GlStateManager";
    public static final String RENDER_HELPER = "net/minecraft/client/renderer/RenderHelper";
    public static final String PLAYER_SP = "net/minecraft/client/entity/EntityPlayerSP";
    public static final String CHAT_TEXT = "net/minecraft/util/ChatComponentText";
    public static final String CHAT_COMP = "net/minecraft/util/IChatComponent";
    public static final String GAME_SETTINGS = "net/minecraft/client/settings/GameSettings";
    public static final String KEY_BINDING = "net/minecraft/client/settings/KeyBinding";
    public static final String F_ENTITY_IS_DEAD = "net/minecraft/entity/Entity#isDead";

    public static final String M_GET_MINECRAFT = MINECRAFT + "#getMinecraft";
    public static final String M_RUN_TICK = MINECRAFT + "#runTick";
    public static final String M_DISPATCH_KEYPRESSES = MINECRAFT + "#dispatchKeypresses";
    public static final String M_DISPLAY_GUI_SCREEN = MINECRAFT + "#displayGuiScreen";
    public static final String F_CURRENT_SCREEN = MINECRAFT + "#currentScreen";
    public static final String F_THE_PLAYER = MINECRAFT + "#thePlayer";
    public static final String F_THE_WORLD = MINECRAFT + "#theWorld";
    public static final String F_FONT_RENDERER = MINECRAFT + "#fontRendererObj";
    public static final String F_INGAME_GUI = MINECRAFT + "#ingameGUI";
    public static final String M_RENDER_OVERLAY = GUI_INGAME + "#renderGameOverlay";
    public static final String M_RENDER_WORLD_PASS = ENTITY_RENDERER + "#renderWorldPass";
    public static final String M_DRAW_RECT = GUI + "#drawRect";
    public static final String M_DRAW_STRING_SHADOW = FONT + "#drawStringWithShadow";
    public static final String M_DRAW_STRING = FONT + "#drawString";
    public static final String M_STRING_WIDTH = FONT + "#getStringWidth";
    public static final String F_FONT_HEIGHT = FONT + "#FONT_HEIGHT";
    public static final String M_SR_WIDTH = SCALED_RES + "#getScaledWidth";
    public static final String M_SR_HEIGHT = SCALED_RES + "#getScaledHeight";
    public static final String M_SR_SCALE = SCALED_RES + "#getScaleFactor";
    public static final String M_DRAW_GRADIENT = GUI + "#drawGradientRect";
    public static final String M_GUI_INIT = GUI + "#<init>";
    public static final String M_GL_PUSH = GL_STATE + "#pushMatrix";
    public static final String M_GL_POP = GL_STATE + "#popMatrix";
    public static final String M_GL_TRANSLATE = GL_STATE + "#translate";
    public static final String M_GL_SCALE = GL_STATE + "#scale";
    public static final String M_GL_ENABLE_BLEND = GL_STATE + "#enableBlend";
    public static final String M_GL_DISABLE_BLEND = GL_STATE + "#disableBlend";
    public static final String M_GL_BLEND_FUNC = GL_STATE + "#tryBlendFuncSeparate";
    public static final String M_GL_COLOR = GL_STATE + "#color";
    public static final String M_GL_CLEAR = GL_STATE + "#clear";
    public static final String M_RH_DISABLE_ITEM_LIGHTING = RENDER_HELPER + "#disableStandardItemLighting";
    public static final String M_SCREEN_MOUSE_INPUT = GUI_SCREEN + "#handleMouseInput";
    public static final String M_SCREEN_INIT = GUI_SCREEN + "#<init>";
    public static final String M_SCREEN_DRAW = GUI_SCREEN + "#drawScreen";
    public static final String M_SCREEN_CLICK = GUI_SCREEN + "#mouseClicked";
    public static final String M_SCREEN_RELEASE = GUI_SCREEN + "#mouseReleased";
    public static final String M_SCREEN_DRAG = GUI_SCREEN + "#mouseClickMove";
    public static final String M_SCREEN_KEY = GUI_SCREEN + "#keyTyped";
    public static final String M_SCREEN_CLOSED = GUI_SCREEN + "#onGuiClosed";
    public static final String M_SCREEN_PAUSES = GUI_SCREEN + "#doesGuiPauseGame";
    public static final String M_ADD_CHAT = PLAYER_SP + "#addChatMessage";
    public static final String M_SEND_CHAT = PLAYER_SP + "#sendChatMessage";
    public static final String M_CHAT_TEXT_INIT = CHAT_TEXT + "#<init>";
    public static final String F_GAME_SETTINGS = MINECRAFT + "#gameSettings";
    public static final String F_KEY_SPRINT = GAME_SETTINGS + "#keyBindSprint";
    public static final String F_KEY_PRESSED = KEY_BINDING + "#pressed";
    public static final String F_SHOW_DEBUG = GAME_SETTINGS + "#showDebugInfo";
    public static final String F_SEND_QUEUE = PLAYER_SP + "#sendQueue";

    public static final String OVERLAY_NAMESPACE = "srg-1.8.9 (Forge: MCP classes, SRG members)";
    public static final String OVERLAY_RESOURCE = "/kindinject/mappings/1.8.9-srg.tsv";

    /**
     * The table for the names this game runs with. Obfuscated: the table below. Forge 1.8.9 runs with SRG names:
     * the bundled overlay generated from the official mapping files (see the mapping tests).
     */
    public static MappingTable create(RuntimeNames names) {
        if (names == null || names == RuntimeNames.OBFUSCATED) return create();
        if (names != RuntimeNames.SRG) throw new IllegalArgumentException("Minecraft 1.8.9 does not run with " + names.label() + " names");
        return MappingTable.overlayResource(create(), OVERLAY_NAMESPACE, Minecraft189Mappings.class, OVERLAY_RESOURCE);
    }

    public static MappingTable create() {
        return new MappingTable("notch-1.8.9 (MCP stable_22)")
                .cls(MINECRAFT, "ave")
                .cls(GUI_SCREEN, "axu")
                .cls(GUI_INGAME, "avo")
                .cls(GUI_GAME_OVER, "axe")
                .cls(GUI_INGAME_MENU, "axp")
                .cls(GUI_INVENTORY, "azc")
                .cls(GUI, "avp")
                .cls(FONT, "avn")
                .cls(SCALED_RES, "avr")
                .cls(ENTITY_RENDERER, "bfk")
                .cls(GL_STATE, "bfl")
                .cls(RENDER_HELPER, "avc")
                .cls(PLAYER_SP, "bew")
                .cls(CHAT_TEXT, "fa")
                .cls(CHAT_COMP, "eu")
                .cls(GAME_SETTINGS, "avh")
                .cls(KEY_BINDING, "avb")
                .staticMethod(M_GET_MINECRAFT, "ave", "A", "()Lave;")
                .method(M_RUN_TICK, "ave", "s", "()V")
                .method(M_DISPATCH_KEYPRESSES, "ave", "Z", "()V")
                .method(M_DISPLAY_GUI_SCREEN, "ave", "a", "(Laxu;)V")
                .field(F_CURRENT_SCREEN, "ave", "m", "Laxu;")
                .field(F_THE_PLAYER, "ave", "h", "Lbew;")
                .field(F_THE_WORLD, "ave", "f", "Lbdb;")
                .field(F_FONT_RENDERER, "ave", "k", "Lavn;")
                .field(F_INGAME_GUI, "ave", "q", "Lavo;")
                .method(M_RENDER_OVERLAY, "avo", "a", "(F)V")
                .method(M_RENDER_WORLD_PASS, "bfk", "a", "(IFJ)V")
                .staticMethod(M_DRAW_RECT, "avp", "a", "(IIIII)V")
                .method(M_DRAW_STRING_SHADOW, "avn", "a", "(Ljava/lang/String;FFI)I")
                .method(M_DRAW_STRING, "avn", "a", "(Ljava/lang/String;III)I")
                .method(M_STRING_WIDTH, "avn", "a", "(Ljava/lang/String;)I")
                .field(F_FONT_HEIGHT, "avn", "a", "I")
                .method(M_SR_WIDTH, "avr", "a", "()I")
                .method(M_SR_HEIGHT, "avr", "b", "()I")
                .method(M_SR_SCALE, "avr", "e", "()I")
                .method(M_DRAW_GRADIENT, "avp", "a", "(IIIIII)V")
                .method(M_GUI_INIT, "avp", "<init>", "()V")
                .staticMethod(M_GL_PUSH, "bfl", "E", "()V")
                .staticMethod(M_GL_POP, "bfl", "F", "()V")
                .staticMethod(M_GL_TRANSLATE, "bfl", "b", "(FFF)V")
                .staticMethod(M_GL_SCALE, "bfl", "a", "(FFF)V")
                .staticMethod(M_GL_ENABLE_BLEND, "bfl", "l", "()V")
                .staticMethod(M_GL_DISABLE_BLEND, "bfl", "k", "()V")
                .staticMethod(M_GL_BLEND_FUNC, "bfl", "a", "(IIII)V")
                .staticMethod(M_GL_COLOR, "bfl", "c", "(FFFF)V")
                .staticMethod(M_GL_CLEAR, "bfl", "m", "(I)V")
                .staticMethod(M_RH_DISABLE_ITEM_LIGHTING, "avc", "a", "()V")
                .method(M_SCREEN_MOUSE_INPUT, "axu", "k", "()V")
                .method(M_SCREEN_INIT, "axu", "<init>", "()V")
                .method(M_SCREEN_DRAW, "axu", "a", "(IIF)V")
                .method(M_SCREEN_CLICK, "axu", "a", "(III)V")
                .method(M_SCREEN_RELEASE, "axu", "b", "(III)V")
                .method(M_SCREEN_DRAG, "axu", "a", "(IIIJ)V")
                .method(M_SCREEN_KEY, "axu", "a", "(CI)V")
                .method(M_SCREEN_CLOSED, "axu", "m", "()V")
                .method(M_SCREEN_PAUSES, "axu", "d", "()Z")
                .method(M_ADD_CHAT, "bew", "a", "(Leu;)V")
                .method(M_SEND_CHAT, "bew", "e", "(Ljava/lang/String;)V")
                .method(M_CHAT_TEXT_INIT, "fa", "<init>", "(Ljava/lang/String;)V")
                .field(F_GAME_SETTINGS, "ave", "t", "Lavh;")
                .field(F_KEY_SPRINT, "avh", "ae", "Lavb;")
                .field(F_KEY_PRESSED, "avb", "h", "Z")
                .field(F_SHOW_DEBUG, "avh", "aC", "Z")
                .method("net/minecraft/client/network/NetHandlerPlayClient#addToSendQueue",
                        "bcy", "a", "(Lff;)V")
                .field(F_SEND_QUEUE, "bew", "a", "Lbcy;")
                .field(F_ENTITY_IS_DEAD, "pk", "I", "Z");
    }
}
