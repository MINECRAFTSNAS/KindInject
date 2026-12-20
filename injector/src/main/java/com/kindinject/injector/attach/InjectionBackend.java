package com.kindinject.injector.attach;

import com.kindinject.injector.process.MinecraftProcess;

public interface InjectionBackend {

    boolean supports(MinecraftProcess process);

    /** Attaches and loads the agent. Blocking; call from a worker thread. */
    void attach(MinecraftProcess process) throws InjectionException;

    InjectionStatus getStatus();

    /** Releases the attach connection. The agent itself stays loaded in the game (JVM limitation). */
    void detach();
}
