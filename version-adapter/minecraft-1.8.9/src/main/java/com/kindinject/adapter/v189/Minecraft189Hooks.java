package com.kindinject.adapter.v189;

import com.kindinject.adapter.CancellableHeadHook;
import com.kindinject.adapter.GameHook;
import com.kindinject.adapter.InsertCallHook;
import com.kindinject.adapter.MappingTable;
import com.kindinject.bridge.HookBridge;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/** The hooks used on 1.8.9. Each targets one exact runtime method (name + descriptor). */
public final class Minecraft189Hooks implements Opcodes {
    private Minecraft189Hooks() {}

    /** Hook ids left out of {@link #create} because their optional mapping failed the check. */
    public static java.util.Set<String> unavailable(MappingTable m) {
        java.util.Set<String> out = new java.util.LinkedHashSet<String>();
        if (!m.isUsable("net/minecraft/client/network/NetHandlerPlayClient#addToSendQueue")) out.add("packet.send");
        return out;
    }

    public static List<GameHook> create(MappingTable m) { return create(m, null); }

    /**
     * @param overlayOwner runtime class that really draws the HUD (Forge: GuiIngameForge, which
     *                     overrides renderGameOverlay without calling super); null = GuiIngame
     */
    public static List<GameHook> create(MappingTable m, String overlayOwner) {
        List<GameHook> hooks = new ArrayList<GameHook>();
        MappingTable.Entry tick = m.get(M_RUN_TICK);
        hooks.add(new InsertCallHook("tick", tick.owner, tick.name, tick.desc, InsertCallHook.Point.HEAD,
                InsertCallHook.bridgeCall("onTick", "()V")));

        // Minecraft.dispatchKeypresses() is called once per LWJGL keyboard event inside runTick's
        // "while (Keyboard.next())" loop, so the current event is readable from Keyboard statics.
        MappingTable.Entry key = m.get(M_DISPATCH_KEYPRESSES);
        hooks.add(new InsertCallHook("key", key.owner, key.name, key.desc, InsertCallHook.Point.HEAD,
                new InsertCallHook.CallBuilder() {
                    public InsnList build(MethodNode target) {
                        InsnList l = new InsnList();
                        l.add(new MethodInsnNode(INVOKESTATIC, "org/lwjgl/input/Keyboard", "getEventKeyState", "()Z", false));
                        l.add(new MethodInsnNode(INVOKESTATIC, "org/lwjgl/input/Keyboard", "getEventKey", "()I", false));
                        l.add(new MethodInsnNode(INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false));
                        l.add(new MethodInsnNode(INVOKESTATIC, HookBridge.INTERNAL_NAME, "onKey", "(ILjava/lang/Object;)V", false));
                        return l;
                    }
                }));

        MappingTable.Entry overlay = m.get(M_RENDER_OVERLAY);
        hooks.add(new InsertCallHook("render2d", overlayOwner != null ? overlayOwner : overlay.owner, overlay.name, overlay.desc, InsertCallHook.Point.TAIL,
                new InsertCallHook.CallBuilder() {
                    public InsnList build(MethodNode target) {
                        InsnList l = new InsnList();
                        l.add(new InsnNode(ACONST_NULL));
                        l.add(new MethodInsnNode(INVOKESTATIC, HookBridge.INTERNAL_NAME, "onRender2D", "(Ljava/lang/Object;)V", false));
                        return l;
                    }
                }));

        MappingTable.Entry sendPacket = m.get("net/minecraft/client/network/NetHandlerPlayClient#addToSendQueue");
        if (m.isUsable(sendPacket.named)) hooks.add(new CancellableHeadHook("packet.send", sendPacket.owner, sendPacket.name, sendPacket.desc, "onPacketSend", "(Ljava/lang/Object;)Z"));

        MappingTable.Entry world = m.get(M_RENDER_WORLD_PASS);
        hooks.add(new InsertCallHook("render3d", world.owner, world.name, world.desc, InsertCallHook.Point.TAIL,
                InsertCallHook.bridgeCall("onRender3D", "()V")));

        // EntityPlayerSP.sendChatMessage(String): "if (HookBridge.onChatSend(msg)) return;"
        MappingTable.Entry chat = m.get(M_SEND_CHAT);
        hooks.add(new CancellableHeadHook("chat", chat.owner, chat.name, chat.desc, "onChatSend"));
        return hooks;
    }
}
