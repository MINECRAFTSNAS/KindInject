package com.kindinject.agent;

import com.kindinject.adapter.MinecraftAdapter;
import com.kindinject.bridge.HookListener;
import com.kindinject.clickgui.ClickGUIManager;
import com.kindinject.clickgui.GuiRenderer;
import com.kindinject.client.Client;
import com.kindinject.client.event.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Receives the calls the ASM hooks make from inside Minecraft and turns them into client events
 * and ClickGUI actions. Every method here runs on the game's own thread (client/render thread).
 */
public final class ClientHookListener implements HookListener {

    private final Client client;
    private final MinecraftAdapter adapter;
    private final ClickGUIManager gui;
    private final AgentLogger log;
    private final CountDownLatch firstTick = new CountDownLatch(1);
    private final AtomicReference<Throwable> firstTickError = new AtomicReference<Throwable>();
    private volatile String gameThread;
    private long ticks;
    private Object lastWorld, lastPlayer;

    public ClientHookListener(Client client, MinecraftAdapter adapter, ClickGUIManager gui, AgentLogger log) {
        this.client = client;
        this.adapter = adapter;
        this.gui = gui;
        this.log = log;
    }

    public CountDownLatch firstTickLatch() { return firstTick; }
    public Throwable firstTickError() { return firstTickError.get(); }
    public String gameThreadName() { return gameThread; }

    public void onTick() {
        if (firstTick.getCount() > 0) {
            gameThread = Thread.currentThread().getName();
            try {
                adapter.initializeOnGameThread(gui); // builds + registers the version specific screen
            } catch (Throwable t) {
                firstTickError.set(t);
            } finally {
                firstTick.countDown();
            }
        }
        if (!client.isRunning()) return;
        ticks++;
        gui.processToggle(System.nanoTime());
        Object world = adapter.world(), player = adapter.player();
        if (world != lastWorld) { client.eventBus().post(new WorldEvent(lastWorld, world)); lastWorld = world; }
        if (player != lastPlayer) { client.eventBus().post(new PlayerEvent(lastPlayer, player)); lastPlayer = player; }
        client.eventBus().post(new TickEvent(ticks));
    }

    public void onKey(int action, Object event) {
        if (!client.isRunning()) return;
        int[] k = adapter.decodeKey(action, event);
        if (k == null) return;
        client.eventBus().post(new KeyEvent(k[0], k[1]));
        // World keys (no screen open): the GUI key opens the ClickGUI, module keybinds toggle
        // modules. Over the death screen, the survival inventory and the ESC menu only the GUI key
        // acts (opens the GUI over that screen). While the ClickGUI is open its own key callback
        // handles keys, so one physical press never acts twice.
        if (k[1] == KeyEvent.PRESS) {
            if (!adapter.isAnyScreenOpen()) gui.onWorldKey(adapter.toPortableKey(k[0]));
            else gui.onScreenKey(adapter.toPortableKey(k[0]));
        }
    }

    public void onRender2D(Object graphics) {
        if (!client.isRunning()) return;
        GuiRenderer r = adapter.renderer(graphics);
        client.eventBus().post(new Render2DEvent(graphics, r));
        gui.renderHud(r, System.nanoTime());
    }

    public void onRender3D() {
        if (!client.isRunning()) return;
        client.eventBus().post(new Render3DEvent());
    }

    public boolean onChatSend(String message) {
        if (!client.isRunning() || message == null) return false;
        return client.eventBus().post(new ChatSendEvent(message)).isCancelled();
    }

    public boolean onPacketSend(Object packet) {
        if (!client.isRunning() || packet == null) {
            return false;
        }
        return client.eventBus().post(new PacketEvent(PacketEvent.Type.SEND, packet)).isCancelled();
    }

    public void screenRender(Object screen, Object graphics, int mouseX, int mouseY, float partialTicks) {
        gui.renderBackdrop(graphics, partialTicks);
        GuiRenderer r = adapter.renderer(graphics);
        gui.gui().render(r, mouseX, mouseY, System.nanoTime());
    }

    public boolean screenMouseClicked(Object screen, double x, double y, int button) { return gui.gui().mouseClicked(x, y, button); }

    public boolean screenMouseReleased(Object screen, double x, double y, int button) { return gui.gui().mouseReleased(x, y, button); }

    public boolean screenMouseDragged(Object screen, double x, double y, int button) { return gui.gui().mouseDragged(x, y, button); }

    public boolean screenKey(Object screen, int keyCode, char typedChar) {
        boolean consumed = gui.gui().keyPressed(adapter.toPortableKey(keyCode));
        // 1.8.9 delivers the character together with the key; 1.21.11 passes 0 and uses screenChar
        if (typedChar >= 32 && typedChar != 127) consumed |= gui.gui().charTyped(typedChar);
        return consumed;
    }

    public boolean screenScrolled(Object screen, double x, double y, double amount) {
        return gui.gui().mouseScrolled(x, y, amount);
    }

    public boolean screenChar(Object screen, int codepoint) {
        return codepoint >= 32 && codepoint < 0xFFFF && gui.gui().charTyped((char) codepoint);
    }

    public void screenClosed(Object screen) { gui.onScreenClosed(); }

    public boolean screenPauses(Object screen) { return gui.pausesGame(); }

    public void onHookError(String hook, Throwable error, boolean disabled) {
        log.error("Hook '" + hook + "' threw" + (disabled ? " repeatedly and was disabled" : "") + " (game continues)", error);
    }
}
