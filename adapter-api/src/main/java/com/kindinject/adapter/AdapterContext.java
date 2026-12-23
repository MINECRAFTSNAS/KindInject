package com.kindinject.adapter;

import java.lang.instrument.Instrumentation;

/** What an adapter receives from the agent. */
public final class AdapterContext {
    private final Instrumentation instrumentation;
    private final HookRegistrar hooks;
    private final GameLog log;
    private final Class<?> minecraftClass;
    private final RuntimeNames runtimeNames;
    private final String loader;

    public AdapterContext(Instrumentation instrumentation, HookRegistrar hooks, GameLog log, Class<?> minecraftClass) {
        this(instrumentation, hooks, log, minecraftClass, RuntimeNames.OBFUSCATED, "Vanilla");
    }

    public AdapterContext(Instrumentation instrumentation, HookRegistrar hooks, GameLog log, Class<?> minecraftClass,
                          RuntimeNames runtimeNames, String loader) {
        this.runtimeNames = runtimeNames == null ? RuntimeNames.OBFUSCATED : runtimeNames;
        this.loader = loader == null ? "Vanilla" : loader;
        this.instrumentation = instrumentation;
        this.hooks = hooks;
        this.log = log;
        this.minecraftClass = minecraftClass;
    }

    public Instrumentation instrumentation() { return instrumentation; }
    public HookRegistrar hooks() { return hooks; }
    public GameLog log() { return log; }
    public Class<?> minecraftClass() { return minecraftClass; }
    /** Names the game classes carry at runtime (obfuscated, Forge SRG, Mojang). */
    public RuntimeNames runtimeNames() { return runtimeNames; }
    /** Loader label from detection, e.g. "Vanilla", "Forge (FML 1.8.9), LaunchWrapper", "OptiFine". */
    public String loader() { return loader; }
    public ClassLoader gameClassLoader() { return minecraftClass.getClassLoader(); }
}
