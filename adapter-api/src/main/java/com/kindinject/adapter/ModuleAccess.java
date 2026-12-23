package com.kindinject.adapter;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Forge/NeoForge on Java 17+ load Minecraft into a named module. Code in a named module can only
 * link against classes of modules it reads, and reflection needs the package opened. This lets the
 * game module read the hook bridge (bootstrap class path) and our own class loaders, and opens its
 * packages to them, through {@link Instrumentation#redefineModule}: the JVM's supported way for an
 * agent. Vanilla and Java 8 games have no named game module and nothing happens.
 * Written with reflection so the class still compiles and loads on Java 8.
 */
public final class ModuleAccess {
    private ModuleAccess() {}

    /**
     * @param friends classes (their module) or class loaders (their unnamed module) that get access
     * @return a short description of what was done, or null when nothing was needed */
    public static String open(Instrumentation inst, Class<?> gameClass, Object... friends) {
        if (inst == null || gameClass == null) return null;
        try {
            Method getModule = Class.class.getMethod("getModule");
            Object game = getModule.invoke(gameClass);
            Class<?> moduleCls = Class.forName("java.lang.Module");
            if (!(Boolean) moduleCls.getMethod("isNamed").invoke(game)) return null;
            Set<Object> targets = new HashSet<Object>();
            for (Object f : friends) {
                if (f instanceof Class) targets.add(getModule.invoke(f));
                else if (f instanceof ClassLoader) targets.add(ClassLoader.class.getMethod("getUnnamedModule").invoke(f));
            }
            @SuppressWarnings("unchecked")
            Set<String> packages = (Set<String>) moduleCls.getMethod("getPackages").invoke(game);
            Map<String, Set<Object>> exports = new HashMap<String, Set<Object>>();
            for (String p : packages) exports.put(p, targets);
            Method redefine = Instrumentation.class.getMethod("redefineModule", moduleCls, Set.class, Map.class, Map.class, Set.class, Map.class);
            redefine.invoke(inst, game, targets, exports, exports, Collections.emptySet(), Collections.emptyMap());
            return "module " + moduleCls.getMethod("getName").invoke(game) + " reads/opens " + packages.size() + " packages to " + targets.size() + " KindInject module(s)";
        } catch (NoSuchMethodException e) {
            return null; // Java 8: no modules
        } catch (ClassNotFoundException e) {
            return null;
        } catch (Throwable t) {
            return "module access not changed: " + t;
        }
    }
}
