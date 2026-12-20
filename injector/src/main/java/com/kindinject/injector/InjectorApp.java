package com.kindinject.injector;

import com.kindinject.common.StageResult;
import com.kindinject.injector.attach.AttachManager;
import com.kindinject.injector.attach.InjectionManager;
import com.kindinject.injector.attach.InjectionStatus;
import com.kindinject.injector.logging.InjectorLogger;
import com.kindinject.injector.process.MinecraftProcess;
import com.kindinject.injector.process.ProcessScanner;
import com.kindinject.injector.process.RuntimeDetector;
import com.kindinject.injector.ui.MainWindow;

import java.io.File;
import java.net.URISyntaxException;
import java.util.List;

/**
 * Entry point. Without arguments the desktop UI starts. CLI modes (also used for automated tests):
 * <pre>
 *   --list                 scan and print Minecraft JVMs
 *   --inject &lt;pid&gt;         inject into a confirmed Minecraft JVM and wait for verification
 *   --agent &lt;path&gt;         agent jar (default: MinecraftClientAgent.jar next to the injector)
 *   --force-target         (testing only) skip the Minecraft confirmation for --inject
 * </pre>
 */
public final class InjectorApp {
    private InjectorApp() {}

    public static void main(String[] args) throws Exception {
        File agent = null;
        String mode = "ui";
        long pid = -1;
        boolean force = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--agent" -> agent = new File(args[++i]);
                case "--list" -> mode = "list";
                case "--inject" -> { mode = "inject"; pid = Long.parseLong(args[++i]); }
                case "--force-target" -> force = true;
                default -> { System.err.println("Unknown argument " + args[i]); System.exit(2); }
            }
        }
        if (agent == null) agent = defaultAgent();
        File logDir = new File(baseDir(), "logs");
        InjectorLogger log = new InjectorLogger(logDir, 2L * 1024 * 1024, 5);
        String api = AttachManager.attachApiProblem();

        if (mode.equals("ui")) {
            MainWindow.launch(log, agent, api);
            return;
        }
        log.addListener(e -> System.out.println(e.format()));
        if (api != null) { log.error(api); System.exit(3); }
        ProcessScanner scanner = new ProcessScanner(log, new RuntimeDetector());
        List<MinecraftProcess> found = scanner.scan();
        if (mode.equals("list")) {
            for (MinecraftProcess p : found) {
                System.out.println(p.pid() + "\t" + p.processName() + "\tMC=" + p.versionId() + "\tJava " + p.javaVersion() + "\t" + p.loader() + "\t" + p.status()
                        + "\tevidence=" + p.evidence() + "\tproblems=" + p.problems());
            }
            System.exit(0);
        }
        final long target = pid;
        MinecraftProcess p = found.stream().filter(x -> x.pid() == target).findFirst().orElse(null);
        if (p == null && force) p = forced(target);
        if (p == null) { log.error("PID " + target + " is not a visible Minecraft JVM"); System.exit(4); }
        if (force && !p.supported()) p = forced(target);
        InjectionManager im = new InjectionManager(log, agent);
        im.setListener(new InjectionManager.Listener() {
            public void onStatus(InjectionStatus s, int percent, boolean waiting, String detail) { System.out.println("STATUS " + s + " " + percent + "% " + (waiting ? "(waiting) " : "") + detail); }
            public void onStage(String key, String title, StageResult r, String msg) { System.out.println("STAGE " + key + " " + r + " " + msg); }
            public void onFinished(boolean success, String summary) { System.out.println((success ? "RESULT SUCCESS " : "RESULT FAILED ") + summary); }
        });
        im.select(p);
        boolean ok = im.inject(p).get();
        log.close();
        System.exit(ok ? 0 : 1);
    }

    private static MinecraftProcess forced(long pid) {
        return new MinecraftProcess(pid, "java", "", System.getProperty("java.version"), 0, null, null, "forced", "", System.getProperty("user.dir"),
                "forced", com.kindinject.common.GameVersion.UNKNOWN, "Test", true, true, List.of("--force-target"), List.of());
    }

    static File baseDir() {
        try {
            File f = new File(InjectorApp.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return f.isFile() ? f.getParentFile() : new File(System.getProperty("user.dir"));
        } catch (URISyntaxException | SecurityException e) {
            return new File(System.getProperty("user.dir"));
        }
    }

    static File defaultAgent() {
        File here = new File(baseDir(), "MinecraftClientAgent.jar");
        if (here.isFile()) return here;
        File sibling = new File(baseDir(), "../agent/MinecraftClientAgent.jar");
        return sibling.isFile() ? sibling : here;
    }
}
