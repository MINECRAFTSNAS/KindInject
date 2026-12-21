package com.kindinject.injector.attach;

import com.sun.tools.attach.AgentInitializationException;
import com.sun.tools.attach.AgentLoadException;
import com.sun.tools.attach.AttachNotSupportedException;
import com.sun.tools.attach.VirtualMachine;

import java.io.File;
import java.io.IOException;

/**
 * Thin wrapper over the JDK Attach API that turns its exceptions into classified
 * {@link InjectionException}s. It never tries to work around a refusal by the target JVM.
 */
public final class AttachManager {

    private VirtualMachine vm;
    private boolean legacyReply;

    /** True when the last loadAgent got the JDK 8 style "0" reply (see {@link #isLegacySuccess}). */
    public boolean legacyReply() { return legacyReply; }

    static boolean isLegacySuccess(AgentLoadException e) {
        return isLegacySuccessMessage(e.getMessage());
    }

    /**
     * A JDK 8 target answers a successful load with the bare return code "0"; JDK 9+ clients
     * expect a different reply and throw. Depending on the client platform the message is
     * "0" (Windows) or "Failed to load agent library: 0" (Linux/macOS).
     */
    static boolean isLegacySuccessMessage(String m) {
        if (m == null) return false;
        String t = m.trim();
        return t.equals("0") || t.matches("Failed to load agent library:\\s*0");
    }

    public static String attachApiProblem() {
        if (ModuleLayer.boot().findModule("jdk.attach").isEmpty()) {
            return "The jdk.attach module is missing: run the injector with a full JDK 21 (not a JRE).";
        }
        return null;
    }

    public void attach(long pid) throws InjectionException {
        try {
            vm = VirtualMachine.attach(Long.toString(pid));
        } catch (AttachNotSupportedException e) {
            throw new InjectionException(InjectionStatus.ATTACHING, "Target JVM does not accept attach: " + e.getMessage(),
                    "The game must run as the same Windows user as the injector, on a HotSpot JVM with the attach listener enabled "
                            + "(not started with -XX:+DisableAttachMechanism).", e);
        } catch (IOException e) {
            throw new InjectionException(InjectionStatus.ATTACHING, "I/O error while attaching: " + e.getMessage(),
                    "Permission denied usually means the game runs as another user or elevated (Run as administrator) while the injector does not.", e);
        } catch (SecurityException e) {
            throw new InjectionException(InjectionStatus.ATTACHING, "Attach blocked by a security manager: " + e.getMessage(), null, e);
        }
    }

    public String targetJavaVersion() {
        try {
            return vm == null ? null : vm.getSystemProperties().getProperty("java.version");
        } catch (IOException e) {
            return null;
        }
    }

    public void loadAgent(File agentJar, String args) throws InjectionException {
        if (vm == null) throw new IllegalStateException("not attached");
        if (!agentJar.isFile()) {
            throw new InjectionException(InjectionStatus.LOADING_AGENT, "Agent JAR not found: " + agentJar.getAbsolutePath(),
                    "Keep MinecraftClientAgent.jar next to the injector or pass --agent <path>.", null);
        }
        try {
            vm.loadAgent(agentJar.getAbsolutePath(), args);
        } catch (AgentLoadException e) {
            if (isLegacySuccess(e)) {
                // JDK 9+ attach clients misread the reply of a JDK 8 target ("0" = success) as an
                // error. The agent did load; the handshake is what verifies it from here on.
                legacyReply = true;
                return;
            }
            throw new InjectionException(InjectionStatus.LOADING_AGENT, "Target JVM refused to load the agent: " + e.getMessage(),
                    "Dynamic agent loading may be disabled (-XX:-EnableDynamicAgentLoading on Java 21+), or the agent manifest is wrong.", e);
        } catch (AgentInitializationException e) {
            throw new InjectionException(InjectionStatus.INITIALIZING, "agentmain threw during initialization (return code " + e.returnValue() + "): " + e.getMessage(),
                    "See the game log / kindinject/logs/agent.log for the stack trace.", e);
        } catch (IOException e) {
            throw new InjectionException(InjectionStatus.LOADING_AGENT, "I/O error while loading the agent: " + e.getMessage(),
                    "The game may have exited during attach.", e);
        }
    }

    public void detach() {
        if (vm == null) return;
        try { vm.detach(); } catch (IOException ignored) { /* already gone */ }
        vm = null;
    }
}
