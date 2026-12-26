package com.kindinject.adapter.v12111;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.RuntimeNames;

/**
 * Mojang (official) names -> obfuscated runtime names of the vanilla 1.21.11 client jar.
 * Taken from Mojang's client_mappings.txt for 1.21.11 and cross-checked in tests; verified again
 * against the live game before any hook is installed. Forge/NeoForge use Mojang names at runtime
 * (see {@link #create(RuntimeNames)}); Fabric (intermediary names) is rejected by detection.
 */
public final class Minecraft12111Mappings {
    private Minecraft12111Mappings() {}

    public static final String MINECRAFT = "net/minecraft/client/Minecraft";
    public static final String KEYBOARD = "net/minecraft/client/KeyboardHandler";
    public static final String GUI = "net/minecraft/client/gui/Gui";
    public static final String GAME_RENDERER = "net/minecraft/client/renderer/GameRenderer";
    public static final String GUI_GRAPHICS = "net/minecraft/client/gui/GuiGraphics";
    public static final String FONT = "net/minecraft/client/gui/Font";
    public static final String SCREEN = "net/minecraft/client/gui/screens/Screen";
    public static final String DEATH_SCREEN = "net/minecraft/client/gui/screens/DeathScreen";
    public static final String PAUSE_SCREEN = "net/minecraft/client/gui/screens/PauseScreen";
    public static final String INVENTORY_SCREEN = "net/minecraft/client/gui/screens/inventory/InventoryScreen";
    public static final String CONTAINER_HANDLER = "net/minecraft/client/gui/components/events/ContainerEventHandler";
    public static final String COMPONENT = "net/minecraft/network/chat/Component";
    public static final String KEY_EVENT = "net/minecraft/client/input/KeyEvent";
    public static final String MOUSE_EVENT = "net/minecraft/client/input/MouseButtonEvent";
    public static final String DELTA_TRACKER = "net/minecraft/client/DeltaTracker";
    public static final String CHAR_EVENT = "net/minecraft/client/input/CharacterEvent";
    public static final String WINDOW = "com/mojang/blaze3d/platform/Window";
    public static final String LOCAL_PLAYER = "net/minecraft/client/player/LocalPlayer";
    public static final String PACKET_LISTENER = "net/minecraft/client/multiplayer/ClientPacketListener";
    public static final String MUTABLE_COMPONENT = "net/minecraft/network/chat/MutableComponent";
    public static final String OPTIONS = "net/minecraft/client/Options";
    public static final String KEY_MAPPING = "net/minecraft/client/KeyMapping";
    public static final String DEBUG_OVERLAY = "net/minecraft/client/gui/components/DebugScreenOverlay";
    public static final String M_LIVING_ENTITY_IS_DEAD = "net/minecraft/world/entity/LivingEntity#isDeadOrDying";

    public static final String M_GET_INSTANCE = MINECRAFT + "#getInstance";
    public static final String M_TICK = MINECRAFT + "#tick";
    public static final String M_SET_SCREEN = MINECRAFT + "#setScreen";
    public static final String F_SCREEN = MINECRAFT + "#screen";
    public static final String F_PLAYER = MINECRAFT + "#player";
    public static final String F_LEVEL = MINECRAFT + "#level";
    public static final String F_FONT = MINECRAFT + "#font";
    public static final String F_GUI = MINECRAFT + "#gui";
    public static final String M_KEY_PRESS = KEYBOARD + "#keyPress";
    public static final String M_GUI_RENDER = GUI + "#render";
    public static final String M_RENDER_LEVEL = GAME_RENDERER + "#renderLevel";
    public static final String M_FILL = GUI_GRAPHICS + "#fill";
    public static final String M_DRAW_STRING = GUI_GRAPHICS + "#drawString";
    public static final String M_GUI_WIDTH = GUI_GRAPHICS + "#guiWidth";
    public static final String M_GUI_HEIGHT = GUI_GRAPHICS + "#guiHeight";
    public static final String M_FONT_WIDTH = FONT + "#width";
    public static final String F_LINE_HEIGHT = FONT + "#lineHeight";
    public static final String M_LITERAL = COMPONENT + "#literal";
    public static final String M_SCREEN_INIT = SCREEN + "#<init>";
    public static final String M_SCREEN_RENDER = SCREEN + "#render";
    public static final String M_SCREEN_BACKGROUND = SCREEN + "#renderBackground";
    public static final String M_SCREEN_KEY = SCREEN + "#keyPressed";
    public static final String M_SCREEN_REMOVED = SCREEN + "#removed";
    public static final String M_SCREEN_PAUSE = SCREEN + "#isPauseScreen";
    public static final String M_MOUSE_CLICKED = CONTAINER_HANDLER + "#mouseClicked";
    public static final String M_MOUSE_RELEASED = CONTAINER_HANDLER + "#mouseReleased";
    public static final String M_MOUSE_DRAGGED = CONTAINER_HANDLER + "#mouseDragged";
    public static final String M_KEY_KEY = KEY_EVENT + "#key";
    public static final String M_FILL_GRADIENT = GUI_GRAPHICS + "#fillGradient";
    public static final String M_POSE = GUI_GRAPHICS + "#pose";
    public static final String M_NEXT_STRATUM = GUI_GRAPHICS + "#nextStratum";
    public static final String M_MOUSE_SCROLLED = CONTAINER_HANDLER + "#mouseScrolled";
    public static final String M_CHAR_TYPED = CONTAINER_HANDLER + "#charTyped";
    public static final String M_CHAR_CODEPOINT = CHAR_EVENT + "#codepoint";
    public static final String M_GET_WINDOW = MINECRAFT + "#getWindow";
    public static final String M_GUI_SCALE = WINDOW + "#getGuiScale";
    public static final String M_MOUSE_X = MOUSE_EVENT + "#x";
    public static final String M_MOUSE_Y = MOUSE_EVENT + "#y";
    public static final String M_MOUSE_BUTTON = MOUSE_EVENT + "#button";
    public static final String F_CONNECTION = LOCAL_PLAYER + "#connection";
    public static final String M_DISPLAY_CLIENT_MESSAGE = LOCAL_PLAYER + "#displayClientMessage";
    public static final String M_SEND_CHAT = PACKET_LISTENER + "#sendChat";
    public static final String F_OPTIONS = MINECRAFT + "#options";
    public static final String F_KEY_SPRINT = OPTIONS + "#keySprint";
    public static final String M_SET_DOWN = KEY_MAPPING + "#setDown";
    public static final String M_GET_DEBUG_OVERLAY = MINECRAFT + "#getDebugOverlay";
    public static final String M_SHOW_DEBUG_SCREEN = DEBUG_OVERLAY + "#showDebugScreen";

    public static final String OVERLAY_NAMESPACE = "official-1.21.11 (Forge/NeoForge: Mojang names)";
    public static final String OVERLAY_RESOURCE = "/kindinject/mappings/1.21.11-mojang.tsv";

    /**
     * The table for the names this game runs with. Obfuscated: the table below. Forge 1.21.11 runs with Mojang names:
     * the bundled overlay generated from the official mapping files (see the mapping tests).
     */
    public static MappingTable create(RuntimeNames names) {
        if (names == null || names == RuntimeNames.OBFUSCATED) return create();
        if (names != RuntimeNames.MOJANG) throw new IllegalArgumentException("Minecraft 1.21.11 does not run with " + names.label() + " names");
        return MappingTable.overlayResource(create(), OVERLAY_NAMESPACE, Minecraft12111Mappings.class, OVERLAY_RESOURCE);
    }

    public static MappingTable create() {
        return new MappingTable("official-obf-1.21.11 (Mojang client_mappings)")
                .cls(MINECRAFT, "gfj").cls(KEYBOARD, "gfi").cls(GUI, "giq").cls(GAME_RENDERER, "hob")
                .cls(GUI_GRAPHICS, "gir").cls(FONT, "gio").cls(SCREEN, "gsb")
                .cls(DEATH_SCREEN, "grg").cls(PAUSE_SCREEN, "grx").cls(INVENTORY_SCREEN, "gul").cls(CONTAINER_HANDLER, "gml")
                .cls(COMPONENT, "yh").cls(KEY_EVENT, "gzb").cls(MOUSE_EVENT, "gzc").cls(DELTA_TRACKER, "gez")
                .cls(CHAR_EVENT, "gyy").cls(WINDOW, "fyk")
                .cls(LOCAL_PLAYER, "hnh").cls(PACKET_LISTENER, "hig").cls("net/minecraft/client/multiplayer/ClientCommonPacketListenerImpl", "hia").cls(MUTABLE_COMPONENT, "yw")
                .cls(OPTIONS, "gfo").cls(KEY_MAPPING, "gfh").cls(DEBUG_OVERLAY, "gjm")
                .staticMethod(M_GET_INSTANCE, "gfj", "V", "()Lgfj;")
                .method(M_TICK, "gfj", "x", "()V")
                .method(M_SET_SCREEN, "gfj", "a", "(Lgsb;)V")
                .field(F_SCREEN, "gfj", "x", "Lgsb;")
                .field(F_PLAYER, "gfj", "s", "Lhnh;")
                .field(F_LEVEL, "gfj", "r", "Lhif;")
                .field(F_FONT, "gfj", "g", "Lgio;")
                .field(F_GUI, "gfj", "j", "Lgiq;")
                .method(M_KEY_PRESS, "gfi", "a", "(JILgzb;)V")
                .method(M_GUI_RENDER, "giq", "a", "(Lgir;Lgez;)V")
                .method(M_RENDER_LEVEL, "hob", "b", "(Lgez;)V")
                .method(M_FILL, "gir", "a", "(IIIII)V")
                .method(M_DRAW_STRING, "gir", "a", "(Lgio;Ljava/lang/String;IIIZ)V")
                .method(M_GUI_WIDTH, "gir", "a", "()I")
                .method(M_FILL_GRADIENT, "gir", "a", "(IIIIII)V")
                .method(M_POSE, "gir", "e", "()Lorg/joml/Matrix3x2fStack;")
                .method(M_NEXT_STRATUM, "gir", "c", "()V")
                .method(M_MOUSE_SCROLLED, "gml", "a", "(DDDD)Z")
                .method(M_CHAR_TYPED, "gml", "a", "(Lgyy;)Z")
                .method(M_CHAR_CODEPOINT, "gyy", "c", "()I")
                .method(M_GET_WINDOW, "gfj", "aR", "()Lfyk;")
                .method(M_GUI_SCALE, "fyk", "s", "()I")
                .method(M_GUI_HEIGHT, "gir", "b", "()I")
                .method(M_FONT_WIDTH, "gio", "b", "(Ljava/lang/String;)I")
                .field(F_LINE_HEIGHT, "gio", "b", "I")
                .staticMethod(M_LITERAL, "yh", "b", "(Ljava/lang/String;)Lyw;")
                .method(M_SCREEN_INIT, "gsb", "<init>", "(Lyh;)V")
                .method(M_SCREEN_RENDER, "gsb", "a", "(Lgir;IIF)V")
                .method(M_SCREEN_BACKGROUND, "gsb", "b", "(Lgir;IIF)V")
                .method(M_SCREEN_KEY, "gsb", "a", "(Lgzb;)Z")
                .method(M_SCREEN_REMOVED, "gsb", "aZ_", "()V")
                .method(M_SCREEN_PAUSE, "gsb", "ba_", "()Z")
                .method(M_MOUSE_CLICKED, "gml", "a", "(Lgzc;Z)Z")
                .method(M_MOUSE_RELEASED, "gml", "b", "(Lgzc;)Z")
                .method(M_MOUSE_DRAGGED, "gml", "a", "(Lgzc;DD)Z")
                .method(M_KEY_KEY, "gzb", "t", "()I")
                .method(M_MOUSE_X, "gzc", "u", "()D")
                .method(M_MOUSE_Y, "gzc", "v", "()D")
                .method(M_MOUSE_BUTTON, "gzc", "t", "()I")
                .field(F_CONNECTION, "hnh", "b", "Lhig;")
                .method(M_DISPLAY_CLIENT_MESSAGE, "hnh", "a", "(Lyh;Z)V")
                .method(M_SEND_CHAT, "hig", "c", "(Ljava/lang/String;)V")
                .field(F_OPTIONS, "gfj", "k", "Lgfo;")
                .field(F_KEY_SPRINT, "gfo", "y", "Lgfh;")
                .method(M_SET_DOWN, "gfh", "a", "(Z)V")
                .method(M_GET_DEBUG_OVERLAY, "gfj", "aT", "()Lgjm;")
                .method(M_SHOW_DEBUG_SCREEN, "gjm", "b", "()Z")
                .method("net/minecraft/client/multiplayer/ClientCommonPacketListenerImpl#send",
                        "hia", "b", "(Laay;)V")
                .method(M_LIVING_ENTITY_IS_DEAD, "chl", "fa", "()Z");
    }
}
