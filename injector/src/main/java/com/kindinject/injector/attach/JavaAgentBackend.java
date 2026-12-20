package com.kindinject.injector.attach;

import com.kindinject.common.AgentArgs;
import com.kindinject.injector.process.MinecraftProcess;

import java.io.File;
import java.util.function.Consumer;

/** Attach API + java.lang.instrument agent backend. */
public final class JavaAgentBackend implements InjectionBackend {
    private final File agentJar;
    private final AttachManager attach = new AttachManager();
    private final Consumer<InjectionStatus> statusSink;
    private AgentArgs args;
    private volatile InjectionStatus status = InjectionStatus.IDLE;

    public JavaAgentBackend(File agentJar, Consumer<InjectionStatus> statusSink) {
        this.agentJar = agentJar;
        this.statusSink = statusSink;
    }

    public void setAgentArgs(AgentArgs args) { this.args = args; }

    public boolean supports(MinecraftProcess p) {
        return p.minecraft() && p.supported() && AttachManager.attachApiProblem() == null;
    }

    public void attach(MinecraftProcess p) throws InjectionException {
        set(InjectionStatus.ATTACHING);
        attach.attach(p.pid());
        set(InjectionStatus.LOADING_AGENT);
        attach.loadAgent(agentJar, args == null ? "" : args.encode());
    }

    public boolean legacyReply() { return attach.legacyReply(); }

    private void set(InjectionStatus s) { status = s; statusSink.accept(s); }

    public InjectionStatus getStatus() { return status; }

    public void detach() { attach.detach(); }
}
