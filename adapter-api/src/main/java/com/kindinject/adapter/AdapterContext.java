package com.kindinject.adapter;

import java.lang.instrument.Instrumentation;

/** What an adapter receives from the agent. */
public final class AdapterContext {
    private final Instrumentation instrumentation;
    private final HookRegistrar hooks;
    private final GameLog log;
    private final Class<?> minecraftClass;

    public AdapterContext(Instrumentation instrumentation, HookRegistrar hooks, GameLog log, Class<?> minecraftClass) {
        this.instrumentation = instrumentation;
        this.hooks = hooks;
        this.log = log;
        this.minecraftClass = minecraftClass;
    }

    public Instrumentation instrumentation() { return instrumentation; }
    public HookRegistrar hooks() { return hooks; }
    public GameLog log() { return log; }
    public Class<?> minecraftClass() { return minecraftClass; }
    public ClassLoader gameClassLoader() { return minecraftClass.getClassLoader(); }
}
