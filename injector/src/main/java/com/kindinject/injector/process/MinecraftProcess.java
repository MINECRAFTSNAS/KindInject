package com.kindinject.injector.process;

import com.kindinject.common.GameVersion;

import java.util.List;

/** A JVM that was confirmed (or rejected) as a Minecraft client, with the evidence. */
public record MinecraftProcess(
        long pid,
        String processName,
        String javaExecutable,
        String javaVersion,
        int javaMajor,
        String javaHome,
        String vmName,
        String mainClass,
        String commandLine,      // redacted
        String gameDir,
        String versionId,        // as reported by the launcher (--version), may be a custom profile name
        GameVersion version,     // resolved supported version, UNKNOWN when not supported
        String loader,           // Vanilla / Forge / Fabric / ...
        boolean minecraft,
        boolean supported,
        List<String> evidence,
        List<String> problems) {

    public String status() {
        if (!minecraft) return "Not Minecraft";
        return supported ? "Running" : "Unsupported";
    }

    public String label() {
        return processName + "  PID " + pid + "  " + (minecraft ? "Minecraft " + (versionId == null ? "?" : versionId) : mainClass);
    }
}
