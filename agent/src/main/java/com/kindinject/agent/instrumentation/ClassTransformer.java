package com.kindinject.agent.instrumentation;

import com.kindinject.adapter.GameHook;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Transforms only the classes named by the registry, and only when they come from the game class
 * loader. Every other class is returned untouched (null). Original bytes are kept (memory + dump
 * folder) for diagnostics; failures are recorded per hook and never thrown into class loading.
 */
public final class ClassTransformer implements ClassFileTransformer {

    public interface Listener {
        void transformed(GameHook hook, String className);
        void failed(GameHook hook, String className, Throwable error);
    }

    private final HookRegistry registry;
    private final ClassLoader gameLoader;
    private final File dumpDir;
    private final Listener listener;
    private final Map<String, byte[]> originals = new ConcurrentHashMap<String, byte[]>();

    public ClassTransformer(HookRegistry registry, ClassLoader gameLoader, File dumpDir, Listener listener) {
        this.registry = registry;
        this.gameLoader = gameLoader;
        this.dumpDir = dumpDir;
        this.listener = listener;
    }

    public byte[] original(String className) { return originals.get(className); }

    public byte[] transform(ClassLoader loader, String className, Class<?> redefined, ProtectionDomain pd, byte[] bytes) {
        if (className == null) return null;
        List<GameHook> hooks = registry.forClass(className);
        if (hooks.isEmpty()) return null;
        if (loader != gameLoader) return null; // same name in another loader: not the game's class
        if (!originals.containsKey(className)) {
            originals.put(className, bytes.clone());
            dump(className, "original", bytes);
        }
        byte[] current = bytes;
        boolean changed = false;
        for (GameHook h : hooks) {
            try {
                byte[] out = h.transform(current);
                if (out != null) { current = out; changed = true; }
                listener.transformed(h, className);
            } catch (Throwable t) {
                listener.failed(h, className, t);
                return null; // keep the class exactly as it was
            }
        }
        if (changed) dump(className, "transformed", current);
        return changed ? current : null;
    }

    private void dump(String className, String kind, byte[] bytes) {
        if (dumpDir == null) return;
        try {
            File f = new File(dumpDir, kind + "/" + className + ".class");
            f.getParentFile().mkdirs();
            FileOutputStream o = new FileOutputStream(f);
            try { o.write(bytes); } finally { o.close(); }
        } catch (Exception ignored) {
            // diagnostics only
        }
    }
}
