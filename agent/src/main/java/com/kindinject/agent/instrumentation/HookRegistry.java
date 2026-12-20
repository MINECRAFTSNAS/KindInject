package com.kindinject.agent.instrumentation;

import com.kindinject.adapter.GameHook;
import com.kindinject.adapter.HookRegistrar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All hooks of the active adapter, indexed by runtime class. Rejects duplicates. */
public final class HookRegistry implements HookRegistrar {
    private final Map<String, List<GameHook>> byClass = new LinkedHashMap<String, List<GameHook>>();
    private final Set<String> ids = new LinkedHashSet<String>();
    private final Set<String> signatures = new LinkedHashSet<String>();

    public synchronized void register(GameHook hook) {
        if (!hook.validate()) throw new IllegalStateException("Invalid hook definition: " + hook);
        String sig = hook.getTargetClass() + "." + hook.getTargetMethod() + hook.getTargetDescriptor() + "#" + hook.id();
        if (!ids.add(hook.id())) throw new IllegalStateException("Hook id already registered: " + hook.id());
        if (!signatures.add(sig)) throw new IllegalStateException("Hook already registered: " + sig);
        List<GameHook> l = byClass.get(hook.getTargetClass());
        if (l == null) { l = new ArrayList<GameHook>(); byClass.put(hook.getTargetClass(), l); }
        l.add(hook);
    }

    public synchronized List<GameHook> forClass(String internalName) {
        List<GameHook> l = byClass.get(internalName);
        return l == null ? Collections.<GameHook>emptyList() : new ArrayList<GameHook>(l);
    }

    public synchronized Set<String> targetClasses() { return new LinkedHashSet<String>(byClass.keySet()); }

    public synchronized int size() { return ids.size(); }
}
