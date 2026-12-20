package com.kindinject.injector.attach;

import com.kindinject.common.AgentArgs;
import com.kindinject.common.HandshakeMessage;
import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;
import com.kindinject.injector.logging.InjectorLogger;
import com.kindinject.injector.process.MinecraftProcess;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs one injection end to end on a worker thread and reports real progress:
 * local steps (validate, attach, load) plus every required stage the agent confirms over the
 * handshake. "INJECTION SUCCESS" is only reported when the agent's COMPLETE stage arrives OK and
 * every required stage passed.
 */
public final class InjectionManager {

    public interface Listener {
        void onStatus(InjectionStatus status, int percent, boolean waiting, String detail);
        void onStage(String key, String title, StageResult result, String message);
        void onFinished(boolean success, String summary);
    }

    /** Local, injector-side checkpoints shown next to the agent stages. */
    public static final String LOCAL_VALIDATE = "VALIDATE", LOCAL_ATTACH = "ATTACH", LOCAL_LOAD = "LOAD";

    public static final int AGENT_WAIT_SECONDS = 150;

    private final InjectorLogger log;
    private final File agentJar;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "injection-worker");
        t.setDaemon(true);
        return t;
    });
    private final InjectionStateMachine sm = new InjectionStateMachine();
    private volatile Listener listener;
    private int done;
    private final int total;
    private final Map<Stage, StageResult> results = new EnumMap<>(Stage.class);

    public InjectionManager(InjectorLogger log, File agentJar) {
        this.log = log;
        this.agentJar = agentJar;
        int required = 0;
        for (Stage s : Stage.values()) if (s.required()) required++;
        this.total = 3 + required;
    }

    public void setListener(Listener l) { this.listener = l; }

    public InjectionStatus status() { return sm.status(); }

    public InjectionStateMachine stateMachine() { return sm; }

    public boolean busy() {
        InjectionStatus s = sm.status();
        return !(s == InjectionStatus.IDLE || s == InjectionStatus.TARGET_SELECTED || s.terminal() || s == InjectionStatus.SCANNING);
    }

    public void select(MinecraftProcess p) {
        if (busy()) return;
        if (sm.status() == InjectionStatus.SCANNING) sm.moveTo(InjectionStatus.TARGET_SELECTED);
        else if (sm.status() != InjectionStatus.TARGET_SELECTED) sm.moveTo(InjectionStatus.TARGET_SELECTED);
        status(p == null ? "No target" : "Target PID " + p.pid(), false);
    }

    public void scanning(boolean on) {
        if (busy()) return;
        if (on) sm.moveTo(InjectionStatus.SCANNING);
        else if (sm.status() == InjectionStatus.SCANNING) sm.moveTo(InjectionStatus.IDLE);
        status(on ? "Scanning..." : "Idle", on);
    }

    public CompletableFuture<Boolean> inject(MinecraftProcess p) {
        if (busy()) throw new IllegalStateException("Injection already running");
        if (sm.status() != InjectionStatus.TARGET_SELECTED) sm.moveTo(InjectionStatus.TARGET_SELECTED);
        return CompletableFuture.supplyAsync(() -> run(p), worker);
    }

    private boolean run(MinecraftProcess p) {
        done = 0;
        results.clear();
        HandshakeServer hs = null;
        JavaAgentBackend backend = null;
        try {
            // ---- 1. validate ------------------------------------------------------------------
            move(InjectionStatus.VALIDATING, "Validating target", false);
            validate(p);
            step(LOCAL_VALIDATE, "Target validated", "PID " + p.pid() + ", Minecraft " + p.versionId() + ", Java " + p.javaVersion());
            log.info("Java Runtime validated (" + p.javaVersion() + ", " + p.vmName() + ").");

            // ---- 2. callback listener + attach -----------------------------------------------
            hs = new HandshakeServer();
            log.debug("Handshake listener on 127.0.0.1:" + hs.port() + " (one-time token generated)");
            AgentArgs args = new AgentArgs().put("port", hs.port()).put("token", hs.token())
                    .put("version", p.versionId()).put("gamedir", p.gameDir() == null ? "" : p.gameDir());
            backend = new JavaAgentBackend(agentJar, s -> {
                if (s == InjectionStatus.ATTACHING) { move(s, "Attaching to target JVM...", true); log.info("Attaching to target JVM..."); }
                if (s == InjectionStatus.LOADING_AGENT) { step(LOCAL_ATTACH, "JVM attach", "Attached to PID " + p.pid()); move(s, "Loading agent...", true); log.info("Loading agent " + agentJar.getName() + "..."); }
            });
            backend.setAgentArgs(args);

            CompletableFuture<Boolean> completed = new CompletableFuture<>();
            final HandshakeServer server = hs;
            Thread serveThread = new Thread(() -> {
                try {
                    server.serve(AGENT_WAIT_SECONDS * 1000, new HandshakeServer.Handler() {
                        public void onMessage(HandshakeMessage m) { handle(m, completed); }
                        public void onRejected(String reason) { log.warn("Handshake: " + reason); }
                        public void onClosed() { completed.complete(false); }
                    });
                } catch (IOException e) {
                    completed.completeExceptionally(e);
                }
            }, "handshake-server");
            serveThread.setDaemon(true);
            serveThread.start();

            backend.attach(p);
            if (backend.legacyReply()) {
                log.warn("Target JVM (Java 8) answered loadAgent with the legacy status '0', which JDK 21 reports as an error. "
                        + "Treating it as loaded; the agent handshake below decides.");
            }
            step(LOCAL_LOAD, "Agent load", backend.legacyReply() ? "agentmain returned (legacy Java 8 reply)" : "agentmain returned");
            log.success("Agent successfully loaded.");
            move(InjectionStatus.INITIALIZING, "Waiting for agent handshake...", true);
            log.info("Waiting for agent handshake...");

            // ---- 3. wait for the agent's own verification --------------------------------------
            long deadline = System.currentTimeMillis() + AGENT_WAIT_SECONDS * 1000L;
            Boolean ok = null;
            while (ok == null) {
                try {
                    ok = completed.get(1, TimeUnit.SECONDS);
                } catch (TimeoutException e) {
                    if (!ProcessHandle.of(p.pid()).map(ProcessHandle::isAlive).orElse(false)) {
                        throw new InjectionException(sm.status(), "Minecraft process " + p.pid() + " exited during injection", "Check the game's crash report / latest.log.", null);
                    }
                    if (System.currentTimeMillis() > deadline) {
                        throw new InjectionException(sm.status(), "No completion from the agent within " + AGENT_WAIT_SECONDS + " s", "The game may be frozen or still loading; see kindinject/logs/agent.log in the game directory.", null);
                    }
                }
            }
            return finish(p);
        } catch (InjectionException e) {
            fail(e.stage(), e.getMessage(), e.hint(), e.getCause());
            return false;
        } catch (java.util.concurrent.ExecutionException e) {
            fail(sm.status(), "Handshake failed: " + e.getCause().getMessage(), "The agent never connected back. It may be blocked or crashed before reporting; check the game's log.", e.getCause());
            return false;
        } catch (Throwable t) {
            fail(sm.status(), "Unexpected injector error: " + t, null, t);
            return false;
        } finally {
            if (backend != null) backend.detach();
            if (hs != null) hs.close();
        }
    }

    private void validate(MinecraftProcess p) throws InjectionException {
        String api = AttachManager.attachApiProblem();
        if (api != null) throw new InjectionException(InjectionStatus.VALIDATING, api, null, null);
        if (!ProcessHandle.of(p.pid()).map(ProcessHandle::isAlive).orElse(false)) {
            throw new InjectionException(InjectionStatus.VALIDATING, "Minecraft process " + p.pid() + " is no longer running", "Refresh the process list.", null);
        }
        if (!p.minecraft()) throw new InjectionException(InjectionStatus.VALIDATING, "PID " + p.pid() + " was not confirmed as Minecraft", String.join("; ", p.problems()), null);
        if (!p.supported()) throw new InjectionException(InjectionStatus.VALIDATING, "Target not supported: " + String.join("; ", p.problems()), "Supported: vanilla 1.8.9 (Java 8) and vanilla 1.21.11 (Java 21).", null);
        if (!agentJar.isFile()) throw new InjectionException(InjectionStatus.VALIDATING, "Agent JAR not found: " + agentJar.getAbsolutePath(), "Keep MinecraftClientAgent.jar next to the injector.", null);
    }

    private synchronized void handle(HandshakeMessage m, CompletableFuture<Boolean> completed) {
        if (m.isLog()) {
            InjectorLogger.Level lv = switch (m.result()) {
                case FAIL -> InjectorLogger.Level.ERROR;
                case WARN -> InjectorLogger.Level.WARN;
                default -> InjectorLogger.Level.INFO;
            };
            log.log(lv, "agent", m.message());
            return;
        }
        Stage s = m.stage();
        results.put(s, m.result());
        InjectorLogger.Level lv = m.result() == StageResult.OK ? InjectorLogger.Level.INFO
                : m.result() == StageResult.FAIL ? InjectorLogger.Level.ERROR : InjectorLogger.Level.WARN;
        log.log(lv, "stage", s.title() + " -> " + m.result() + ": " + m.message());
        if (m.result() == StageResult.OK && s.required() && s != Stage.COMPLETE) done++;
        Listener l = listener;
        if (l != null) l.onStage(s.name(), s.title(), m.result(), m.message());
        InjectionStatus st = switch (s) {
            case AGENT_LOADED, CLIENT_CORE, GAME_LOG -> InjectionStatus.INITIALIZING;
            case VERSION_DETECTED, ADAPTER_INITIALIZED -> InjectionStatus.DETECTING_MINECRAFT;
            case HOOKS_REGISTERED, EVENTBUS, MODULES -> InjectionStatus.REGISTERING_HOOKS;
            case HOOK_VERIFIED -> InjectionStatus.VERIFYING;
            case CLICKGUI_REGISTERED -> InjectionStatus.INITIALIZING_CLICKGUI;
            case COMPLETE -> null;
        };
        if (st != null && sm.advance(st)) status(st.title(), true);
        else if (st != null) status(sm.status().title(), true);
        if (s == Stage.COMPLETE) {
            if (m.result() == StageResult.OK) done++;
            completed.complete(m.result() == StageResult.OK);
        }
    }

    private boolean finish(MinecraftProcess p) {
        StringBuilder missing = new StringBuilder();
        for (Stage s : Stage.values()) {
            if (!s.required()) continue;
            StageResult r = results.get(s);
            if (r != StageResult.OK) missing.append(missing.length() == 0 ? "" : ", ").append(s.title()).append(r == null ? " (not reported)" : " (" + r + ")");
        }
        if (missing.length() == 0) {
            sm.advance(InjectionStatus.READY);
            status("INJECTION SUCCESS", false);
            log.success("Injection verified. Press RIGHT SHIFT in game to open the ClickGUI.");
            Listener l = listener;
            if (l != null) l.onFinished(true, "INJECTION SUCCESS - Minecraft " + p.versionId() + " (PID " + p.pid() + ")");
            return true;
        }
        boolean agentUp = results.get(Stage.AGENT_LOADED) == StageResult.OK;
        String summary = (agentUp ? "PARTIAL INITIALIZATION - agent loaded but not verified: " : "INJECTION FAILED - ") + missing;
        fail(sm.status(), summary, "See the stage list and the log for the failing step.", null);
        return false;
    }

    private void fail(InjectionStatus stage, String message, String hint, Throwable cause) {
        if (cause != null) log.error("[" + stage + "] " + message, cause); else log.error("[" + stage + "] " + message);
        if (hint != null && !hint.isBlank()) log.warn("Hint: " + hint);
        if (!sm.advance(InjectionStatus.FAILED) && sm.status() != InjectionStatus.FAILED) {
            log.debug("State " + sm.status() + " cannot move to FAILED directly");
        }
        Listener l = listener;
        status("Failed at " + stage.title(), false);
        if (l != null) l.onFinished(false, message);
    }

    private void step(String key, String title, String msg) {
        done++;
        Listener l = listener;
        if (l != null) l.onStage(key, title, StageResult.OK, msg);
        status(sm.status().title(), false);
    }

    private void move(InjectionStatus s, String detail, boolean waiting) {
        sm.moveTo(s);
        status(detail, waiting);
    }

    private void status(String detail, boolean waiting) {
        Listener l = listener;
        if (l != null) l.onStatus(sm.status(), Math.min(100, done * 100 / total), waiting, detail);
    }

    public int totalSteps() { return total; }

    public void shutdown() { worker.shutdownNow(); }
}
