package com.kindinject.injector.process;

import com.kindinject.injector.logging.InjectorLogger;
import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/**
 * Lists the current user's JVMs (attach API / jvmstat), pre-filters them by their launch command,
 * then confirms each candidate by reading its real system properties through a short attach.
 * Must be called off the UI thread.
 */
public final class ProcessScanner {

    private static final String[] HINTS = { "net.minecraft", "launchwrapper", "knotclient", "modlauncher", "bootstraplauncher", "--assetindex", "minecraft" };

    private final InjectorLogger log;
    private final RuntimeDetector detector;
    private final boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

    public ProcessScanner(InjectorLogger log, RuntimeDetector detector) {
        this.log = log;
        this.detector = detector;
    }

    public List<MinecraftProcess> scan() {
        List<MinecraftProcess> out = new ArrayList<>();
        long self = ProcessHandle.current().pid();
        List<VirtualMachineDescriptor> vms = VirtualMachine.list();
        log.info("Scanning Minecraft processes... " + vms.size() + " JVM(s) visible to this user");
        for (VirtualMachineDescriptor d : vms) {
            long pid;
            try { pid = Long.parseLong(d.id()); } catch (NumberFormatException e) { continue; }
            if (pid == self) continue;
            Optional<ProcessHandle> ph = ProcessHandle.of(pid);
            String exe = ph.flatMap(h -> h.info().command()).orElse("");
            String name = exe.isEmpty() ? "java" : exe.substring(Math.max(exe.lastIndexOf('/'), exe.lastIndexOf('\\')) + 1);
            String display = d.displayName() == null ? "" : d.displayName();
            String osCmd = windows ? null : ph.flatMap(h -> h.info().commandLine()).orElse(null);
            boolean candidate = hasHint(display + " " + (osCmd == null ? "" : osCmd));
            if (windows && (candidate || display.isBlank())) {
                osCmd = windowsCommandLine(pid); // only for candidates: PowerShell is slow
                candidate = candidate || hasHint(osCmd);
            }
            if (!candidate) {
                log.debug("PID " + pid + " (" + name + ") skipped: no Minecraft hint in launch command");
                continue;
            }
            Map<String, String> props = new HashMap<>();
            try {
                VirtualMachine vm = VirtualMachine.attach(d);
                try {
                    Properties sp = vm.getSystemProperties();
                    for (String k : sp.stringPropertyNames()) props.put(k, sp.getProperty(k));
                } finally {
                    vm.detach();
                }
            } catch (Exception e) {
                log.warn("PID " + pid + ": could not read JVM properties for confirmation (" + e + ")");
            }
            MinecraftProcess mp = detector.analyze(new RuntimeDetector.JvmFacts(pid, name, exe, display, props, osCmd));
            if (mp.minecraft()) {
                log.info("Found Minecraft process. PID: " + pid + ", version " + mp.versionId() + ", Java " + mp.javaVersion() + ", loader " + mp.loader()
                        + (mp.supported() ? "" : " -> unsupported: " + String.join("; ", mp.problems())));
            } else {
                log.debug("PID " + pid + " rejected: " + String.join("; ", mp.problems()));
            }
            out.add(mp);
        }
        // javaw.exe first, then supported first
        out.sort((a, b) -> {
            if (a.minecraft() != b.minecraft()) return a.minecraft() ? -1 : 1;
            if (a.supported() != b.supported()) return a.supported() ? -1 : 1;
            boolean aw = a.processName().equalsIgnoreCase("javaw.exe"), bw = b.processName().equalsIgnoreCase("javaw.exe");
            return aw == bw ? Long.compare(a.pid(), b.pid()) : (aw ? -1 : 1);
        });
        return out;
    }

    private static boolean hasHint(String s) {
        if (s == null) return false;
        String l = s.toLowerCase(Locale.ROOT);
        for (String h : HINTS) if (l.contains(h)) return true;
        return false;
    }

    /** Full command line of a Windows process (Win32_Process.CommandLine). */
    private String windowsCommandLine(long pid) {
        try {
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                    "(Get-CimInstance Win32_Process -Filter \"ProcessId=" + pid + "\").CommandLine")
                    .redirectErrorStream(true).start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            if (!p.waitFor(10, TimeUnit.SECONDS)) { p.destroyForcibly(); return null; }
            String s = sb.toString().trim();
            return s.isEmpty() ? null : s;
        } catch (Exception e) {
            return null;
        }
    }
}
