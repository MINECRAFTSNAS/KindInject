package com.kindinject.adapter;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Inserts at the head of a void instance method taking one object argument:
 * <pre>
 *   if (HookBridge.bridgeMethod(arg1)) return;
 * </pre>
 * The bridge method must be static, take that argument type and return boolean. The jump target
 * gets an F_SAME stack map frame (its state equals the method entry state), unless the original
 * code already starts with a frame or the class has no frames at all (old class files).
 */
public final class CancellableHeadHook implements GameHook, Opcodes {

    private final String id, owner, name, desc, bridgeMethod, bridgeDescOverride;

    public CancellableHeadHook(String id, String owner, String name, String desc, String bridgeMethod) {
        this(id, owner, name, desc, bridgeMethod, null);
    }

    public CancellableHeadHook(String id, String owner, String name, String desc, String bridgeMethod, String bridgeDescOverride) {
        this.id = id;
        this.owner = owner;
        this.name = name;
        this.desc = desc;
        this.bridgeMethod = bridgeMethod;
        this.bridgeDescOverride = bridgeDescOverride;
    }

    public String id() { return id; }
    public String getTargetClass() { return owner; }
    public String getTargetMethod() { return name; }
    public String getTargetDescriptor() { return desc; }

    public boolean validate() {
        if (owner == null || owner.isEmpty() || owner.indexOf('.') >= 0 || name == null || name.isEmpty()) return false;
        if (desc == null || bridgeMethod == null || bridgeMethod.isEmpty()) return false;
        try {
            Type[] args = Type.getArgumentTypes(desc);
            return Type.getReturnType(desc) == Type.VOID_TYPE && args.length == 1 && args[0].getSort() == Type.OBJECT;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private String bridgeDesc() {
        if (bridgeDescOverride != null){
            return bridgeDescOverride;
        }
        return "(" + Type.getArgumentTypes(desc)[0].getDescriptor() + ")Z";
    }

    public byte[] transform(byte[] originalBytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(originalBytes).accept(cn, 0);
        if (!cn.name.equals(owner)) throw new HookException("Class mismatch: expected " + owner + " got " + cn.name);
        MethodNode target = null;
        int matches = 0;
        boolean classHasFrames = false;
        for (MethodNode m : cn.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) { target = m; matches++; }
            for (AbstractInsnNode n = m.instructions.getFirst(); n != null && !classHasFrames; n = n.getNext()) {
                if (n instanceof FrameNode) classHasFrames = true;
            }
        }
        if (matches == 0) throw new HookException("Method not found: " + owner + "." + name + desc);
        if (matches > 1) throw new HookException("Ambiguous method: " + owner + "." + name + desc);
        if ((target.access & (ACC_ABSTRACT | ACC_NATIVE | ACC_STATIC)) != 0) {
            throw new HookException("Not a concrete instance method: " + owner + "." + name + desc);
        }
        for (AbstractInsnNode n = target.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof MethodInsnNode && ((MethodInsnNode) n).owner.equals(com.kindinject.bridge.HookBridge.INTERNAL_NAME)
                    && ((MethodInsnNode) n).name.equals(bridgeMethod)) return null; // already hooked
        }
        boolean needFrame = (classHasFrames || (cn.version & 0xFFFF) > V1_6) && !startsWithFrame(target);

        LabelNode go = new LabelNode();
        InsnList l = new InsnList();
        l.add(new VarInsnNode(ALOAD, 1));
        l.add(new MethodInsnNode(INVOKESTATIC, com.kindinject.bridge.HookBridge.INTERNAL_NAME, bridgeMethod, bridgeDesc(), false));
        l.add(new JumpInsnNode(IFEQ, go));
        l.add(new InsnNode(RETURN));
        l.add(go);
        if (needFrame) l.add(new FrameNode(F_SAME, 0, null, 0, null));
        target.instructions.insert(l);

        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    private static boolean startsWithFrame(MethodNode m) {
        for (AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof FrameNode) return true;
            if (n.getOpcode() >= 0) return false; // first real instruction
        }
        return false;
    }

    @Override
    public String toString() {
        return id + " -> " + owner + "." + name + desc + " @HEAD (cancellable)";
    }
}
