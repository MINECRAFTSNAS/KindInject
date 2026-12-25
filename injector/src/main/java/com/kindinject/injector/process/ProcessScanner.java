package com.kindinject.injector.process;

import com.kindinject.injector.logging.InjectorLogger;
import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Lists the current user's JVMs (attach API / jvmstat), pre-filters them by their launch command,
 * then confirms each candidate by reading its real system properties through a short attach.
 * All JVMs are checked in parallel with a per-JVM timeout. No PowerShell (it was the slow part).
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

    /** Per-JVM limit for the confirmation attach; a hung JVM must not stall the whole scan. */
    private static final long ATTACH_TIMEOUT_MS = 6000;

    public List<MinecraftProcess> scan() {
        long t0 = System.nanoTime();
        long self = ProcessHandle.current().pid();
        List<VirtualMachineDescriptor> vms = VirtualMachine.list();
        log.info("Scanning Minecraft processes... " + vms.size() + " JVM(s) visible to this user");
        // Every JVM is checked in parallel: the old sequential PowerShell lookups took 5-30 s each on Windows.
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Math.min(8, vms.size())), r -> {
            Thread t = new Thread(r, "kindinject-scan");
            t.setDaemon(true);
            return t;
        });
        List<long[]> pids = new ArrayList<>();
        List<Future<MinecraftProcess>> futures = new ArrayList<>();
        try {
            for (VirtualMachineDescriptor d : vms) {
                long pid;
                try { pid = Long.parseLong(d.id()); } catch (NumberFormatException e) { continue; }
                if (pid == self) continue;
                pids.add(new long[] { pid });
                futures.add(pool.submit(() -> check(d, pid)));
            }
            List<MinecraftProcess> out = new ArrayList<>();
            for (int i = 0; i < futures.size(); i++) {
                long pid = pids.get(i)[0];
                try {
                    MinecraftProcess mp = futures.get(i).get(ATTACH_TIMEOUT_MS + 2000, TimeUnit.MILLISECONDS);
                    if (mp != null) out.add(mp);
                } catch (TimeoutException e) {
                    futures.get(i).cancel(true);
                    log.warn("PID " + pid + ": no answer within " + (ATTACH_TIMEOUT_MS / 1000) + " s, skipped (JVM busy or not attachable)");
                } catch (Exception e) {
                    log.warn("PID " + pid + ": check failed (" + e + ")");
                }
            }
            // javaw.exe first, then supported first
            out.sort((a, b) -> {
                if (a.minecraft() != b.minecraft()) return a.minecraft() ? -1 : 1;
                if (a.supported() != b.supported()) return a.supported() ? -1 : 1;
                boolean aw = a.processName().equalsIgnoreCase("javaw.exe"), bw = b.processName().equalsIgnoreCase("javaw.exe");
                return aw == bw ? Long.compare(a.pid(), b.pid()) : (aw ? -1 : 1);
            });
            log.debug("Scan finished in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
            return out;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Checks one JVM; returns null when it is clearly not Minecraft. */
    private MinecraftProcess check(VirtualMachineDescriptor d, long pid) {
        Optional<ProcessHandle> ph = ProcessHandle.of(pid);
        String exe = ph.flatMap(h -> h.info().command()).orElse("");
        String name = exe.isEmpty() ? "java" : exe.substring(Math.max(exe.lastIndexOf('/'), exe.lastIndexOf('\\')) + 1);
        String display = d.displayName() == null ? "" : d.displayName();
        // ProcessHandle gives the full command line on Linux/macOS; on Windows it is usually empty,
        // so a JVM with no display name is checked through its own system properties instead.
        String osCmd = windows ? null : ph.flatMap(h -> h.info().commandLine()).orElse(null);
        boolean candidate = hasHint(display + " " + (osCmd == null ? "" : osCmd));
        if (!candidate && !display.isBlank()) {
            log.debug("PID " + pid + " (" + name + ") skipped: no Minecraft hint in launch command");
            return null;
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
            if (candidate) log.warn("PID " + pid + ": could not read JVM properties for confirmation (" + e + ")");
            else log.debug("PID " + pid + " (" + name + ") skipped: no display name and attach failed (" + e + ")");
            if (!candidate) return null;
        }
        if (!candidate && !hasHint(props.getOrDefault("sun.java.command", "") + " " + props.getOrDefault("java.class.path", ""))) {
            log.debug("PID " + pid + " (" + name + ") skipped: no Minecraft hint in its system properties");
            return null;
        }
        MinecraftProcess mp = detector.analyze(new RuntimeDetector.JvmFacts(pid, name, exe, display, props, osCmd));
        if (mp.minecraft()) {
            log.info("Found Minecraft process. PID: " + pid + ", version " + mp.versionId() + ", Java " + mp.javaVersion() + ", loader " + mp.loader()
                    + (mp.supported() ? "" : " -> unsupported: " + String.join("; ", mp.problems())));
        } else {
            log.debug("PID " + pid + " rejected: " + String.join("; ", mp.problems()));
        }
        return mp;
    }

    private static boolean hasHint(String s) {
        if (s == null) return false;
        String l = s.toLowerCase(Locale.ROOT);
        for (String h : HINTS) if (l.contains(h)) return true;
        return false;
    }
}
