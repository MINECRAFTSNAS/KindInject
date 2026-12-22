package com.kindinject.adapter;

import com.kindinject.bridge.HookBridge;
import com.kindinject.bridge.HookListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CancellableHeadHookTest implements Opcodes {

    /** x/Chat: public static List sent; public void send(String s) { [optional loop at offset 0] sent.add(s); } */
    private static byte[] sample(int version, boolean loopAtStart) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | (version >= V1_7 ? ClassWriter.COMPUTE_FRAMES : 0));
        cw.visit(version, ACC_PUBLIC, "x/Chat", null, "java/lang/Object", null);
        cw.visitField(ACC_PUBLIC | ACC_STATIC, "sent", "Ljava/util/List;", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode(); mv.visitVarInsn(ALOAD, 0); mv.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        mv.visitInsn(RETURN); mv.visitMaxs(0, 0); mv.visitEnd();
        mv = cw.visitMethod(ACC_PUBLIC, "send", "(Ljava/lang/String;)V", null, null);
        mv.visitCode();
        if (loopAtStart) {
            // while (s.isEmpty()) s = "x";  -> branch target (frame) at offset 0
            Label top = new Label(), body = new Label();
            mv.visitLabel(top);
            mv.visitVarInsn(ALOAD, 1); mv.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "isEmpty", "()Z", false);
            mv.visitJumpInsn(IFEQ, body);
            mv.visitLdcInsn("x"); mv.visitVarInsn(ASTORE, 1); mv.visitJumpInsn(GOTO, top);
            mv.visitLabel(body);
        }
        mv.visitFieldInsn(GETSTATIC, "x/Chat", "sent", "Ljava/util/List;");
        mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(INVOKEINTERFACE, "java/util/List", "add", "(Ljava/lang/Object;)Z", true);
        mv.visitInsn(POP);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static final class Loader extends ClassLoader {
        Loader() { super(CancellableHeadHookTest.class.getClassLoader()); }
        Class<?> define(byte[] b) { return defineClass("x.Chat", b, 0, b.length); }
    }

    private static void installCancelling(final String prefix) {
        HookBridge.install((HookListener) Proxy.newProxyInstance(HookListener.class.getClassLoader(), new Class<?>[]{HookListener.class},
                (p, m, a) -> {
                    if (m.getName().equals("onChatSend")) return ((String) a[0]).startsWith(prefix);
                    Class<?> r = m.getReturnType();
                    return r == boolean.class ? Boolean.FALSE : null;
                }));
    }

    @AfterEach
    void uninstall() { HookBridge.uninstall(); }

    @SuppressWarnings("unchecked")
    private static List<String> run(byte[] cls, String... lines) throws Exception {
        Class<?> c = new Loader().define(cls);
        List<String> sent = new ArrayList<>();
        c.getField("sent").set(null, sent);
        Object o = c.getConstructor().newInstance();
        Method send = c.getMethod("send", String.class);
        for (String l : lines) send.invoke(o, l);
        return sent;
    }

    @Test
    void cancelledLinesNeverReachTheOriginalCode() throws Exception {
        installCancelling(".");
        for (int version : new int[]{V1_6, V1_8, V17}) {
            for (boolean loop : new boolean[]{false, true}) {
                CancellableHeadHook h = new CancellableHeadHook("chat", "x/Chat", "send", "(Ljava/lang/String;)V", "onChatSend");
                assertTrue(h.validate());
                byte[] out = h.transform(sample(version, loop));
                TestJars.verify(out);
                assertNull(h.transform(out), "idempotent");
                assertEquals(loop ? "[hello, x]" : "[hello, ]", run(out, "hello", ".bind a b", "").toString(), "version " + version + " loop " + loop);
            }
        }
    }

    @Test
    void noListenerMeansNothingIsCancelled() throws Exception {
        byte[] out = new CancellableHeadHook("chat", "x/Chat", "send", "(Ljava/lang/String;)V", "onChatSend").transform(sample(V1_8, false));
        assertEquals("[.bind a b]", run(out, ".bind a b").toString());
    }

    @Test
    void invalidDefinitionsRejected() {
        assertFalse(new CancellableHeadHook("c", "x/Chat", "send", "(I)V", "onChatSend").validate());
        assertFalse(new CancellableHeadHook("c", "x/Chat", "send", "(Ljava/lang/String;)Z", "onChatSend").validate());
        assertFalse(new CancellableHeadHook("c", "x.Chat", "send", "(Ljava/lang/String;)V", "onChatSend").validate());
    }
}
