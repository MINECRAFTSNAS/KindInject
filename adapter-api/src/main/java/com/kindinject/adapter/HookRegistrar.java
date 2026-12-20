package com.kindinject.adapter;

public interface HookRegistrar {
    /** @throws IllegalStateException when the hook is already registered or invalid */
    void register(GameHook hook);
}
