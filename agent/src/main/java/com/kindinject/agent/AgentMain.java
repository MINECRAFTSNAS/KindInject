package com.kindinject.agent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.instrument.Instrumentation;
import java.util.jar.JarFile;

/**
 * Agent entry points. Loaded by the JVM attach mechanism (agentmain) or -javaagent (premain).
 * <p>
 * The only work done on the attach thread is putting the tiny hook bridge on the bootstrap class
 * path (so transformed game classes can reach it from any class loader) and starting the bootstrap
 * thread. Nothing here blocks the Minecraft main thread.
 */
public final class AgentMain {
    private AgentMain() {}

    public static void premain(String args, Instrumentation inst) { start(args, inst, "premain"); }

    public static void agentmain(String args, Instrumentation inst) { start(args, inst, "agentmain"); }

    private static void start(final String args, final Instrumentation inst, final String mode) {
        try {
            installBridge(inst);
        } catch (Throwable t) {
            System.err.println("[Client] Could not install hook bridge on bootstrap class path: " + t);
            t.printStackTrace();
            // continue: AgentBootstrap reports the failure over the handshake
        }
        Thread t = new Thread(new Runnable() {
            public void run() { AgentBootstrap.run(args, inst, mode); }
        }, "KindInject-Bootstrap");
        t.setDaemon(true);
        t.start();
    }

    static synchronized void installBridge(Instrumentation inst) throws Exception {
        try {
            Class<?> c = Class.forName("com.kindinject.bridge.HookBridge", false, null);
            if (c != null) return; // already on the bootstrap path (re-attach)
        } catch (ClassNotFoundException expected) {
            // first attach
        }
        InputStream in = AgentMain.class.getResourceAsStream("/kindinject-bridge.bin");
        if (in == null) throw new IllegalStateException("kindinject-bridge.bin missing from agent jar");
        File f = File.createTempFile("kindinject-bridge", ".jar");
        f.deleteOnExit();
        OutputStream out = new FileOutputStream(f);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            out.close();
            in.close();
        }
        inst.appendToBootstrapClassLoaderSearch(new JarFile(f));
        Class<?> c = Class.forName("com.kindinject.bridge.HookBridge", false, null);
        if (c.getClassLoader() != null) throw new IllegalStateException("HookBridge did not resolve from bootstrap loader");
    }
}
