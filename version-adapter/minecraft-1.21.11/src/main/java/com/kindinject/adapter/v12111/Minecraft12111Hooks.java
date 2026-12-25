package com.kindinject.adapter.v12111;

import com.kindinject.adapter.CancellableHeadHook;
import com.kindinject.adapter.GameHook;
import com.kindinject.adapter.InsertCallHook;
import com.kindinject.adapter.MappingTable;
import com.kindinject.bridge.HookBridge;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/** Hooks for 1.21.11: client tick, GLFW key callback, HUD render (GuiGraphics), level render. */
public final class Minecraft12111Hooks implements Opcodes {
    private Minecraft12111Hooks() {}

    /** Hook ids left out of {@link #create} because their optional mapping failed the check. */
    public static java.util.Set<String> unavailable(MappingTable m) {
        java.util.Set<String> out = new java.util.LinkedHashSet<String>();
        if (!m.isUsable("net/minecraft/client/multiplayer/ClientPacketListener#send")) out.add("packet.send");
        return out;
    }

    public static List<GameHook> create(MappingTable m) { return create(m, null); }

    /** @param guiOwner runtime class whose render(GuiGraphics, DeltaTracker) draws the HUD; null = Gui */
    public static List<GameHook> create(MappingTable m, String guiOwner) {
        List<GameHook> hooks = new ArrayList<GameHook>();
        MappingTable.Entry tick = m.get(M_TICK);
        hooks.add(new InsertCallHook("tick", tick.owner, tick.name, tick.desc, InsertCallHook.Point.HEAD,
                InsertCallHook.bridgeCall("onTick", "()V")));

        // private void keyPress(long window, int action, KeyEvent event): locals 1-2 window, 3 action, 4 event
        MappingTable.Entry key = m.get(M_KEY_PRESS);
        hooks.add(new InsertCallHook("key", key.owner, key.name, key.desc, InsertCallHook.Point.HEAD,
                new InsertCallHook.CallBuilder() {
                    public InsnList build(MethodNode target) {
                        InsnList l = new InsnList();
                        l.add(new VarInsnNode(ILOAD, 3));
                        l.add(new VarInsnNode(ALOAD, 4));
                        l.add(new MethodInsnNode(INVOKESTATIC, HookBridge.INTERNAL_NAME, "onKey", "(ILjava/lang/Object;)V", false));
                        return l;
                    }
                }));

        // Gui.render(GuiGraphics, DeltaTracker): the HEAD hook keeps GuiGraphics (local 1), the TAIL
        // hook draws after the HUD. The TAIL code cannot load local 1 itself: javac's stack map
        // frames no longer contain it at the returns (VerifyError found in the real game).
        MappingTable.Entry gui = m.get(M_GUI_RENDER);
        final String guiClass = guiOwner != null ? guiOwner : gui.owner;
        hooks.add(new InsertCallHook("render2d.capture", guiClass, gui.name, gui.desc, InsertCallHook.Point.HEAD,
                new InsertCallHook.CallBuilder() {
                    public InsnList build(MethodNode target) {
                        InsnList l = new InsnList();
                        l.add(new VarInsnNode(ALOAD, 1));
                        l.add(new MethodInsnNode(INVOKESTATIC, HookBridge.INTERNAL_NAME, "onRender2DBegin", "(Ljava/lang/Object;)V", false));
                        return l;
                    }
                }));
        hooks.add(new InsertCallHook("render2d", guiClass, gui.name, gui.desc, InsertCallHook.Point.TAIL,
                InsertCallHook.bridgeCall("onRender2DEnd", "()V")));

        MappingTable.Entry level = m.get(M_RENDER_LEVEL);
        hooks.add(new InsertCallHook("render3d", level.owner, level.name, level.desc, InsertCallHook.Point.TAIL,
                InsertCallHook.bridgeCall("onRender3D", "()V")));

        MappingTable.Entry sendPacket = m.get("net/minecraft/client/multiplayer/ClientPacketListener#send");
        if (m.isUsable(sendPacket.named)) hooks.add(new CancellableHeadHook("packet.send", sendPacket.owner, sendPacket.name, sendPacket.desc, "onPacketSend", "(Ljava/lang/Object;)Z"));

        // ClientPacketListener.sendChat(String): "if (HookBridge.onChatSend(msg)) return;"
        // ChatScreen sends every non-"/" line through here, so ".bind ..." never leaves the client.
        MappingTable.Entry chat = m.get(M_SEND_CHAT);
        hooks.add(new CancellableHeadHook("chat", chat.owner, chat.name, chat.desc, "onChatSend"));
        return hooks;
    }
}
