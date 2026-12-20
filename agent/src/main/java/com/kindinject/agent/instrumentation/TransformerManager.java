package com.kindinject.agent.instrumentation;

import com.kindinject.adapter.GameHook;

import java.io.File;
import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Installs the single {@link ClassTransformer} and retransforms the already loaded target classes.
 * Retransformation may only change method bodies; the hooks only insert static calls, they never
 * add members or change the class hierarchy.
 */
public final class TransformerManager {

    public static final class Result {
        public final Map<String, String> applied = new LinkedHashMap<String, String>();   // hook id -> class
        public final Map<String, String> failed = new LinkedHashMap<String, String>();    // hook id -> reason
        public final List<String> notLoaded = new ArrayList<String>();
        public boolean ok() { return failed.isEmpty() && notLoaded.isEmpty(); }
    }

    private static volatile boolean installed;

    private final Instrumentation inst;

    public TransformerManager(Instrumentation inst) { this.inst = inst; }

    /** Capability checks; returns problems (empty when retransformation is possible). */
    public List<String> checkCapabilities() {
        List<String> p = new ArrayList<String>();
        if (!inst.isRetransformClassesSupported()) p.add("JVM does not support class retransformation (agent manifest Can-Retransform-Classes or JVM limitation)");
        if (!inst.isRedefineClassesSupported()) p.add("JVM does not support class redefinition");
        return p;
    }

    public synchronized Result install(HookRegistry registry, ClassLoader gameLoader, File dumpDir) {
        final Result result = new Result();
        if (installed) throw new IllegalStateException("Transformer already installed in this JVM");
        Map<String, Class<?>> targets = new LinkedHashMap<String, Class<?>>();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            String n = c.getName().replace('.', '/');
            if (c.getClassLoader() == gameLoader && registry.targetClasses().contains(n)) targets.put(n, c);
        }
        for (String n : registry.targetClasses()) {
            if (!targets.containsKey(n)) {
                // not yet loaded: the transformer will process it at load time
                result.notLoaded.add(n);
            } else if (!inst.isModifiableClass(targets.get(n))) {
                for (GameHook h : registry.forClass(n)) result.failed.put(h.id(), "class " + n + " is not modifiable");
            }
        }
        if (!result.failed.isEmpty()) return result;

        ClassTransformer t = new ClassTransformer(registry, gameLoader, dumpDir, new ClassTransformer.Listener() {
            public void transformed(GameHook hook, String className) { synchronized (result) { result.applied.put(hook.id(), className); } }
            public void failed(GameHook hook, String className, Throwable error) { synchronized (result) { result.failed.put(hook.id(), className + ": " + error); } }
        });
        inst.addTransformer(t, true);
        installed = true;
        List<Class<?>> toRetransform = new ArrayList<Class<?>>(targets.values());
        if (!toRetransform.isEmpty()) {
            try {
                inst.retransformClasses(toRetransform.toArray(new Class<?>[0]));
            } catch (Throwable e) {
                for (Class<?> c : toRetransform) {
                    for (GameHook h : registry.forClass(c.getName().replace('.', '/'))) {
                        if (!result.applied.containsKey(h.id())) result.failed.put(h.id(), "retransformClasses failed: " + e);
                    }
                }
            }
        }
        // hooks on loaded classes that the transformer never saw
        for (String n : targets.keySet()) {
            for (GameHook h : registry.forClass(n)) {
                if (!result.applied.containsKey(h.id()) && !result.failed.containsKey(h.id())) {
                    result.failed.put(h.id(), "transformer was not invoked for " + n);
                }
            }
        }
        return result;
    }

    public static boolean isInstalled() { return installed; }

    public static List<String> sorted(java.util.Collection<String> c) {
        List<String> l = new ArrayList<String>(c);
        Collections.sort(l);
        return l;
    }
}
