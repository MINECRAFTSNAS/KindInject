package com.kindinject.adapter;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Inserts a static call to {@link com.kindinject.bridge.HookBridge} at the head of a method or
 * before each of its return instructions. The inserted code leaves the operand stack empty and adds
 * no locals, so existing stack map frames stay valid and only COMPUTE_MAXS is needed (no class
 * loading during transformation).
 */
public class InsertCallHook implements GameHook, Opcodes {

    public enum Point { HEAD, TAIL }

    private static final java.util.regex.Pattern METHOD_DESC = java.util.regex.Pattern.compile(
            "\\((\\[*([ZBCSIFJD]|L[^;\\[.]+;))*\\)(V|\\[*([ZBCSIFJD]|L[^;\\[.]+;))");

    /** Builds the call arguments + invocation. Must leave the stack empty afterwards. */
    public interface CallBuilder {
        InsnList build(MethodNode target);
    }

    private final String id;
    private final String owner;
    private final String name;
    private final String desc;
    private final Point point;
    private final CallBuilder call;

    public InsertCallHook(String id, String owner, String name, String desc, Point point, CallBuilder call) {
        this.id = id;
        this.owner = owner;
        this.name = name;
        this.desc = desc;
        this.point = point;
        this.call = call;
    }

    /** Convenience: insert a no-arg static bridge call. */
    public static CallBuilder bridgeCall(final String method, final String descriptor) {
        return new CallBuilder() {
            public InsnList build(MethodNode target) {
                InsnList l = new InsnList();
                l.add(new MethodInsnNode(INVOKESTATIC, com.kindinject.bridge.HookBridge.INTERNAL_NAME, method, descriptor, false));
                return l;
            }
        };
    }

    public String id() { return id; }
    public String getTargetClass() { return owner; }
    public String getTargetMethod() { return name; }
    public String getTargetDescriptor() { return desc; }
    public Point point() { return point; }

    public boolean validate() {
        if (owner == null || owner.isEmpty() || owner.indexOf('.') >= 0) return false;
        if (name == null || name.isEmpty() || call == null) return false;
        return desc != null && METHOD_DESC.matcher(desc).matches();
    }

    public byte[] transform(byte[] originalBytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(originalBytes).accept(cn, 0);
        if (!cn.name.equals(owner)) {
            throw new HookException("Class mismatch: expected " + owner + " got " + cn.name);
        }
        MethodNode target = null;
        int matches = 0;
        for (MethodNode m : cn.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) { target = m; matches++; }
        }
        if (matches == 0) throw new HookException("Method not found: " + owner + "." + name + desc);
        if (matches > 1) throw new HookException("Ambiguous method: " + owner + "." + name + desc);
        if ((target.access & (ACC_ABSTRACT | ACC_NATIVE)) != 0) {
            throw new HookException("Method has no body: " + owner + "." + name + desc);
        }
        if (alreadyHooked(target)) {
            return null; // idempotent: already contains this bridge call
        }
        if (point == Point.HEAD) {
            target.instructions.insert(call.build(target));
        } else {
            List<AbstractInsnNode> returns = new ArrayList<AbstractInsnNode>();
            for (AbstractInsnNode n = target.instructions.getFirst(); n != null; n = n.getNext()) {
                int op = n.getOpcode();
                if (op >= IRETURN && op <= RETURN) returns.add(n);
            }
            if (returns.isEmpty()) throw new HookException("No return instruction in " + owner + "." + name + desc);
            for (AbstractInsnNode r : returns) {
                InsnList l = call.build(target);
                requireNoLocalReads(l);
                target.instructions.insertBefore(r, l);
            }
        }
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    /**
     * javac drops dead locals from the stack map frames, so near a return a parameter can already
     * be "top" for the verifier (real case: Gui.render in 1.21.11, VerifyError on retransform).
     * TAIL code therefore must never read locals; capture them at HEAD instead.
     */
    static void requireNoLocalReads(InsnList l) {
        for (AbstractInsnNode n = l.getFirst(); n != null; n = n.getNext()) {
            int op = n.getOpcode();
            if (op >= ILOAD && op <= ALOAD) throw new HookException("TAIL hook code must not read locals (stack map frames may not contain them)");
        }
    }

    private boolean alreadyHooked(MethodNode m) {
        InsnList probe = call.build(m);
        String bridgeMethod = null;
        for (AbstractInsnNode n = probe.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof MethodInsnNode && ((MethodInsnNode) n).owner.equals(com.kindinject.bridge.HookBridge.INTERNAL_NAME)) {
                bridgeMethod = ((MethodInsnNode) n).name;
            }
        }
        for (AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof MethodInsnNode) {
                MethodInsnNode mi = (MethodInsnNode) n;
                if (mi.owner.equals(com.kindinject.bridge.HookBridge.INTERNAL_NAME) && mi.name.equals(bridgeMethod)) return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return id + " -> " + owner + "." + name + desc + " @" + point;
    }
}
