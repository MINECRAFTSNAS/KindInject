package com.kindinject.adapter;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import static org.junit.jupiter.api.Assertions.*;

class InsertCallHookTest implements Opcodes {

    private static byte[] sample() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        cw.visit(V1_8, ACC_PUBLIC, "x/Game", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, "tick", "()V", null, null);
        mv.visitCode(); mv.visitInsn(RETURN); mv.visitMaxs(0, 0); mv.visitEnd();
        mv = cw.visitMethod(ACC_PUBLIC, "tick", "(I)V", null, null);
        mv.visitCode(); mv.visitInsn(RETURN); mv.visitMaxs(0, 0); mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static int bridgeCalls(MethodNode m) {
        int n = 0;
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext())
            if (i instanceof MethodInsnNode && ((MethodInsnNode) i).owner.equals("com/kindinject/bridge/HookBridge")) n++;
        return n;
    }

    @Test
    void insertsOnlyIntoExactDescriptorAndIsIdempotent() throws Exception {
        InsertCallHook h = new InsertCallHook("tick", "x/Game", "tick", "()V", InsertCallHook.Point.HEAD, InsertCallHook.bridgeCall("onTick", "()V"));
        assertTrue(h.validate());
        byte[] out = h.transform(sample());
        TestJars.verify(out);
        assertEquals(1, bridgeCalls(TestJars.method(TestJars.node(out), "tick", "()V")));
        assertEquals(0, bridgeCalls(TestJars.method(TestJars.node(out), "tick", "(I)V")));
        assertNull(h.transform(out), "second transform must be a no-op");
    }

    @Test
    void missingMethodOrWrongClassFails() {
        InsertCallHook wrongDesc = new InsertCallHook("t", "x/Game", "tick", "(J)V", InsertCallHook.Point.HEAD, InsertCallHook.bridgeCall("onTick", "()V"));
        assertThrows(HookException.class, () -> wrongDesc.transform(sample()));
        InsertCallHook wrongClass = new InsertCallHook("t", "x/Other", "tick", "()V", InsertCallHook.Point.HEAD, InsertCallHook.bridgeCall("onTick", "()V"));
        assertThrows(HookException.class, () -> wrongClass.transform(sample()));
    }

    @Test
    void invalidDefinitionsRejected() {
        assertFalse(new InsertCallHook("t", "x.Game", "tick", "()V", InsertCallHook.Point.HEAD, InsertCallHook.bridgeCall("a", "()V")).validate());
        assertFalse(new InsertCallHook("t", "x/Game", "tick", "notadesc", InsertCallHook.Point.HEAD, InsertCallHook.bridgeCall("a", "()V")).validate());
    }
}
