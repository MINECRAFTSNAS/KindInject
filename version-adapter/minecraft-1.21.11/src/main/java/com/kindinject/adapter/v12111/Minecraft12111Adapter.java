package com.kindinject.adapter.v12111;

import com.kindinject.adapter.AdapterContext;
import com.kindinject.adapter.GameHook;
import com.kindinject.adapter.HookException;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.MinecraftAdapter;
import com.kindinject.adapter.Reflect;
import com.kindinject.clickgui.ClickGUIManager;
import com.kindinject.clickgui.GuiRenderer;
import com.kindinject.client.game.GameBridge;
import com.kindinject.common.GameVersion;

import java.lang.reflect.Field;
import java.util.List;

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/** Vanilla Minecraft 1.21.11 (obfuscated official jar, Java 21, GLFW, Screen/GuiGraphics). */
public final class Minecraft12111Adapter implements MinecraftAdapter {

    private final AdapterContext ctx;
    private final MappingTable mappings;
    private Object minecraft;
    private Field screen, player, level;
    private Minecraft12111Renderer renderer;
    private Minecraft12111Input input;
    private GameBridge gameBridge;
    private volatile Minecraft12111ClickGUI clickGui;

    public Minecraft12111Adapter(AdapterContext ctx) {
        this.ctx = ctx;
        this.mappings = Minecraft12111Mappings.create(ctx.runtimeNames());
    }

    public GameVersion version() { return GameVersion.V1_21_11; }

    public MappingTable mappings() { return mappings; }

    public boolean detect() {
        List<String> skipped = new java.util.ArrayList<String>();
        List<String> problems = mappings.requiredProblems(ctx.gameClassLoader(), skipped);
        for (String p : problems) ctx.log().warn("1.21.11 mapping check: " + p);
        for (String p : skipped) ctx.log().warn("1.21.11 optional mapping not found, its feature is disabled: " + p);
        return problems.isEmpty();
    }

    @Override
    public java.util.Set<String> unavailableHooks() {
        return Minecraft12111Hooks.unavailable(mappings);
    }

    public boolean initialize() {
        ClassLoader cl = ctx.gameClassLoader();
        minecraft = Reflect.call(mappings.resolveMethod(cl, M_GET_INSTANCE), null);
        if (minecraft == null) throw new HookException("Minecraft.getInstance() returned null (game still starting)");
        screen = mappings.resolveField(cl, F_SCREEN);
        player = mappings.resolveField(cl, F_PLAYER);
        level = mappings.resolveField(cl, F_LEVEL);
        renderer = new Minecraft12111Renderer(cl, mappings, minecraft);
        gameBridge = new Minecraft12111GameBridge(cl, mappings, minecraft);
        input = new Minecraft12111Input(mappings.resolveClass(cl, KEY_EVENT), mappings.resolveMethod(cl, M_KEY_KEY));
        return true;
    }

    public GameBridge gameBridge() { return gameBridge; }

    public boolean isInGame() { return Reflect.get(player, minecraft) != null && Reflect.get(level, minecraft) != null; }

    public Object world() { return Reflect.get(level, minecraft); }

    public Object player() { return Reflect.get(player, minecraft); }

    public void registerHooks() {
        Object hud = Reflect.get(mappings.resolveField(ctx.gameClassLoader(), F_GUI), minecraft);
        String hudOwner = mappings.effectiveOwner(M_GUI_RENDER, hud);
        if (!hudOwner.equals(mappings.get(M_GUI_RENDER).owner)) ctx.log().info("HUD is drawn by " + hudOwner + " (loader override); render2d hook goes there");
        for (GameHook h : Minecraft12111Hooks.create(mappings, hudOwner)) ctx.hooks().register(h);
    }

    public void initializeOnGameThread(ClickGUIManager manager) {
        Minecraft12111ClickGUI host = new Minecraft12111ClickGUI(ctx.gameClassLoader(), getClass().getClassLoader(), mappings, minecraft, ctx.instrumentation());
        clickGui = host;
        manager.register(host);
    }

    public GuiRenderer renderer(Object graphics) { return renderer.with(graphics); }

    public boolean isClickGUIScreen(Object s) { Minecraft12111ClickGUI h = clickGui; return h != null && h.screenClass().isInstance(s); }

    public boolean isAnyScreenOpen() { return Reflect.get(screen, minecraft) != null; }

    public void openClickGUI() { requireGui().open(); }

    public void closeClickGUI() { requireGui().close(); }

    public boolean isClickGUIOpen() { Minecraft12111ClickGUI h = clickGui; return h != null && h.isOpen(); }

    public boolean canToggleClickGUI() { return !isAnyScreenOpen() || isClickGUIOpen(); }

    public int rightShiftKeyCode() { return Minecraft12111Input.GLFW_KEY_RIGHT_SHIFT; }

    public int[] decodeKey(int action, Object event) { return input.decode(action, event); }

    /** 1.21.11 already uses GLFW codes, which are the portable codes. */
    public int toPortableKey(int nativeKey) { return nativeKey; }

    public String describeEnvironment() {
        return "Minecraft 1.21.11 " + ctx.loader() + ", " + mappings.namespace() + ", class loader " + ctx.gameClassLoader().getClass().getName();
    }

    public void shutdown() { Minecraft12111ClickGUI h = clickGui; if (h != null && h.isOpen()) h.close(); }

    private Minecraft12111ClickGUI requireGui() {
        Minecraft12111ClickGUI h = clickGui;
        if (h == null) throw new IllegalStateException("ClickGUI not initialized yet (waiting for first game tick)");
        return h;
    }
}
