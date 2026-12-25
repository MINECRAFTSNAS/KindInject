package com.kindinject.adapter.v189;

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
import java.lang.reflect.Method;
import java.util.List;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/** Vanilla Minecraft 1.8.9 (Notch names, LWJGL 2, legacy GuiScreen). */
public final class Minecraft189Adapter implements MinecraftAdapter {

    private final AdapterContext ctx;
    private final MappingTable mappings;
    private Object minecraft;
    private Field currentScreen, thePlayer, theWorld;
    private Minecraft189Renderer renderer;
    private GameBridge gameBridge;
    private volatile Minecraft189ClickGUI clickGui;

    public Minecraft189Adapter(AdapterContext ctx) {
        this.ctx = ctx;
        this.mappings = Minecraft189Mappings.create(ctx.runtimeNames());
    }

    public GameVersion version() { return GameVersion.V1_8_9; }

    public MappingTable mappings() { return mappings; }

    public boolean detect() {
        List<String> skipped = new java.util.ArrayList<String>();
        List<String> problems = mappings.requiredProblems(ctx.gameClassLoader(), skipped);
        for (String p : problems) ctx.log().warn("1.8.9 mapping check: " + p);
        for (String p : skipped) ctx.log().warn("1.8.9 optional mapping not found, its feature is disabled: " + p);
        return problems.isEmpty();
    }

    @Override
    public java.util.Set<String> unavailableHooks() {
        return Minecraft189Hooks.unavailable(mappings);
    }

    public boolean initialize() {
        ClassLoader cl = ctx.gameClassLoader();
        Method getMc = mappings.resolveMethod(cl, M_GET_MINECRAFT);
        minecraft = Reflect.call(getMc, null);
        if (minecraft == null) throw new HookException("Minecraft.getMinecraft() returned null (game still starting)");
        currentScreen = mappings.resolveField(cl, F_CURRENT_SCREEN);
        thePlayer = mappings.resolveField(cl, F_THE_PLAYER);
        theWorld = mappings.resolveField(cl, F_THE_WORLD);
        renderer = new Minecraft189Renderer(cl, mappings, minecraft);
        gameBridge = new Minecraft189GameBridge(cl, mappings, minecraft);
        return true;
    }

    public GameBridge gameBridge() { return gameBridge; }

    public boolean isInGame() {
        return Reflect.get(thePlayer, minecraft) != null && Reflect.get(theWorld, minecraft) != null;
    }

    public Object world() { return Reflect.get(theWorld, minecraft); }

    public Object player() { return Reflect.get(thePlayer, minecraft); }

    public void registerHooks() {
        Object hud = Reflect.get(mappings.resolveField(ctx.gameClassLoader(), F_INGAME_GUI), minecraft);
        String hudOwner = mappings.effectiveOwner(M_RENDER_OVERLAY, hud);
        if (!hudOwner.equals(mappings.get(M_RENDER_OVERLAY).owner)) ctx.log().info("HUD is drawn by " + hudOwner + " (loader override); render2d hook goes there");
        for (GameHook h : Minecraft189Hooks.create(mappings, hudOwner)) ctx.hooks().register(h);
    }

    public void initializeOnGameThread(ClickGUIManager manager) {
        Minecraft189ClickGUI host = new Minecraft189ClickGUI(ctx.gameClassLoader(), getClass().getClassLoader(), mappings, minecraft, ctx.instrumentation());
        clickGui = host;
        manager.register(host);
    }

    public GuiRenderer renderer(Object graphics) { return renderer.beginFrame(); }

    public boolean isClickGUIScreen(Object screen) {
        Minecraft189ClickGUI h = clickGui;
        return h != null && h.screenClass().isInstance(screen);
    }

    public boolean isAnyScreenOpen() { return Reflect.get(currentScreen, minecraft) != null; }

    public void openClickGUI() { requireGui().open(); }

    public void closeClickGUI() { requireGui().close(); }

    public boolean isClickGUIOpen() { Minecraft189ClickGUI h = clickGui; return h != null && h.isOpen(); }

    public boolean canToggleClickGUI() { return !isAnyScreenOpen() || isClickGUIOpen(); }

    public int rightShiftKeyCode() { return Minecraft189Input.KEY_RSHIFT; }

    public int[] decodeKey(int action, Object event) { return Minecraft189Input.decode(action, event); }

    public int toPortableKey(int nativeKey) { return Minecraft189Input.toPortable(nativeKey); }

    public String describeEnvironment() {
        return "Minecraft 1.8.9 " + ctx.loader() + ", " + mappings.namespace() + ", class loader " + ctx.gameClassLoader().getClass().getName();
    }

    public void shutdown() {
        Minecraft189ClickGUI h = clickGui;
        if (h != null && h.isOpen()) h.close();
    }

    private Minecraft189ClickGUI requireGui() {
        Minecraft189ClickGUI h = clickGui;
        if (h == null) throw new IllegalStateException("ClickGUI not initialized yet (waiting for first game tick)");
        return h;
    }
}
