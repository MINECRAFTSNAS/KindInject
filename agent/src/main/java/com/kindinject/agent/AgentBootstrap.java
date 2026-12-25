package com.kindinject.agent;

import com.kindinject.adapter.AdapterContext;
import com.kindinject.adapter.ModuleAccess;
import com.kindinject.adapter.MinecraftAdapter;
import com.kindinject.adapter.v12111.Minecraft12111Adapter;
import com.kindinject.adapter.v189.Minecraft189Adapter;
import com.kindinject.agent.instrumentation.HookRegistry;
import com.kindinject.agent.instrumentation.TransformerManager;
import com.kindinject.bridge.HookBridge;
import com.kindinject.clickgui.ClickGUIManager;
import com.kindinject.clickgui.Theme;
import com.kindinject.client.Client;
import com.kindinject.client.ClientContext;
import com.kindinject.client.config.ConfigManager;
import com.kindinject.client.input.Keys;
import com.kindinject.common.AgentArgs;
import com.kindinject.common.GameVersion;
import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;
import com.kindinject.modules.DefaultModules;

import java.io.File;
import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Runs the whole in-game initialization on the "KindInject-Bootstrap" thread and reports every
 * stage to the injector. Work that touches game objects is deferred to the first game tick
 * (ClientHookListener), so the Minecraft thread is never blocked or raced.
 */
public final class AgentBootstrap {
    private AgentBootstrap() {}

    static final AgentState STATE = new AgentState();
    private static final long WAIT_GAME_MS = 60000, WAIT_TICK_MS = 20000;

    private static HandshakeManager hs;
    private static AgentLogger log;

    static synchronized void run(String rawArgs, Instrumentation inst, String mode) {
        AgentArgs args = AgentArgs.parse(rawArgs);
        hs = new HandshakeManager(args.getInt("port", -1), args.get("token"));
        hs.connect();
        String gd = args.get("gamedir");
        File gameDir = new File(gd == null || gd.isEmpty() ? System.getProperty("user.dir") : gd);
        File dataDir = new File(gameDir, "kindinject");
        log = new AgentLogger(hs, new File(dataDir, "logs/agent.log"));
        try {
            AgentState.Record done = STATE.get(Stage.COMPLETE);
            if ((done != null && done.result == StageResult.OK) || TransformerManager.isInstalled()) {
                // already running, or hooks are in the game classes: never install twice
                resendState();
                return;
            }
            if (Client.get() != null) {
                log.warn("Previous injection attempt in this JVM did not complete; retrying from scratch.");
                Client.release();
            }
            STATE.clear();
            bootstrap(args, inst, mode, gameDir, dataDir);
        } catch (Throwable t) {
            log.error("Agent bootstrap aborted: " + t, t);
            report(Stage.COMPLETE, StageResult.FAIL, "Unexpected agent failure: " + t);
        } finally {
            hs.close();
        }
    }

    private static void bootstrap(AgentArgs args, Instrumentation inst, String mode, File gameDir, File dataDir) throws Exception {
        String java = System.getProperty("java.version");
        String pid = ManagementFactory.getRuntimeMXBean().getName();
        report(Stage.AGENT_LOADED, StageResult.OK, "Agent loaded via " + mode + " in JVM " + pid + ", Java " + java
                + " (" + System.getProperty("java.vendor") + ")");

        if (HookBridge.class.getClassLoader() != null) {
            report(Stage.HOOKS_REGISTERED, StageResult.FAIL, "Hook bridge is not on the bootstrap class path; transformed game classes could not reach it");
            report(Stage.COMPLETE, StageResult.FAIL, "Hook bridge installation failed");
            return;
        }

        // ---- version detection (waits while the game is still starting) --------------------------
        VersionDetector.Detection d = null;
        long until = System.currentTimeMillis() + WAIT_GAME_MS;
        while (true) {
            d = VersionDetector.detect(inst, args.get("version"));
            boolean classMissing = d.minecraftClass == null;
            if (!classMissing || System.currentTimeMillis() > until) break;
            Thread.sleep(1000);
        }
        if (d.problem != null || !d.version.supported()) {
            report(Stage.VERSION_DETECTED, StageResult.FAIL, (d.problem != null ? d.problem : "Unsupported version")
                    + " [loader: " + d.loader + "; evidence: " + d.evidence + "]");
            report(Stage.COMPLETE, StageResult.FAIL, "Stopped at version detection");
            return;
        }
        ClassLoader gameLoader = d.minecraftClass.getClassLoader();
        report(Stage.VERSION_DETECTED, StageResult.OK, "Minecraft " + d.version.id() + " (" + d.loader + ", " + d.names.label() + " names), "
                + d.evidence + ", game class loader " + (gameLoader == null ? "bootstrap" : gameLoader.getClass().getName()));

        // ---- game log bridge --------------------------------------------------------------------
        String logErr = log.bindGameLogger(gameLoader);
        if (logErr == null) {
            report(Stage.GAME_LOG, StageResult.OK, "Writing to Minecraft Log4j logger 'KindInject' (appears in logs/latest.log)");
        } else {
            report(Stage.GAME_LOG, StageResult.WARN, "Game Log4j not reachable (" + logErr + "); fallback: game stdout + " + new File(dataDir, "logs/agent.log"));
        }
        log.info("Injector attached successfully.");
        log.info("Detected Minecraft Version: " + d.version.id());
        log.info("Detected Java Runtime: " + javaMajor(System.getProperty("java.version")) + " (" + System.getProperty("java.version") + ")");

        // ---- client core ------------------------------------------------------------------------
        Client client = Client.create(new ClientContext(d.version, System.getProperty("java.version"), gameDir, log));
        report(Stage.CLIENT_CORE, StageResult.OK, "Client Core created, data dir " + client.context().dataDir());
        log.info("Client Core initialized.");

        // ---- adapter ----------------------------------------------------------------------------
        HookRegistry registry = new HookRegistry();
        AdapterContext actx = new AdapterContext(inst, registry, log, d.minecraftClass, d.names, d.loader);
        String moduleNote = ModuleAccess.open(inst, d.minecraftClass, HookBridge.class, AgentBootstrap.class);
        if (moduleNote != null) log.info("Game module: " + moduleNote);
        MinecraftAdapter adapter = d.version == GameVersion.V1_8_9 ? new Minecraft189Adapter(actx) : new Minecraft12111Adapter(actx);
        if (!adapter.detect()) {
            List<String> problems = adapter.mappings().requiredProblems(gameLoader, null);
            report(Stage.ADAPTER_INITIALIZED, StageResult.FAIL, "Mapping verification failed (" + problems.size() + " entries): " + head(problems));
            report(Stage.COMPLETE, StageResult.FAIL, "Stopped at mapping resolution");
            return;
        }
        Throwable initError = null;
        until = System.currentTimeMillis() + WAIT_GAME_MS;
        while (true) {
            try {
                adapter.initialize();
                initError = null;
                break;
            } catch (Throwable t) {
                initError = t;
                if (System.currentTimeMillis() > until) break;
                Thread.sleep(1000);
            }
        }
        if (initError != null) {
            log.error("Adapter initialization failed", initError);
            report(Stage.ADAPTER_INITIALIZED, StageResult.FAIL, "Adapter initialization failed: " + initError);
            report(Stage.COMPLETE, StageResult.FAIL, "Stopped at adapter initialization");
            return;
        }
        client.setGameBridge(adapter.gameBridge());
        report(Stage.ADAPTER_INITIALIZED, StageResult.OK, adapter.describeEnvironment() + "; " + adapter.mappings().all().size() + " mappings verified");
        log.info("Minecraft Adapter loaded.");

        // ---- event bus + modules ----------------------------------------------------------------
        report(Stage.EVENTBUS, client.eventBus().isActive() ? StageResult.OK : StageResult.FAIL, "EventBus active");
        log.info("EventBus initialized.");
        int count = DefaultModules.registerAll(client.modules(), log, d.version.id());
        ClickGUIManager gui = new ClickGUIManager(client.modules(), Theme.load(), d.version.id());
        gui.setInjectionStatus("Initializing");
        gui.attachConfig(client.config());
        java.util.Set<String> missingHooks = adapter.unavailableHooks();
        if (!missingHooks.isEmpty()) {
            for (com.kindinject.client.module.Module m : client.modules().all()) {
                for (String h : m.requiredHooks()) {
                    if (!missingHooks.contains(h)) continue;
                    client.modules().markUnavailable(m, "Needs the '" + h + "' hook, which this game (" + adapter.describeEnvironment() + ") does not provide");
                    log.warn("Module " + m.getName() + " is unavailable: hook '" + h + "' is not available in this game");
                    break;
                }
            }
        }
        ConfigManager.Result legacy = client.config().migrateLegacy(client.context().configFile());
        if (legacy != null) log.info("Config: " + legacy);
        ConfigManager.Result loaded = client.config().startup();
        if (!loaded.ok || !loaded.problems.isEmpty()) {
            log.warn("Config: " + loaded);
            gui.toasts().post(com.kindinject.clickgui.Toasts.Kind.INFO, "CLIENT", loaded.message);
        }
        else log.info("Config: " + loaded.message + " (" + client.config().file(client.config().active()) + ")");
        report(Stage.MODULES, StageResult.OK, count + " modules registered in 5 categories; " + loaded.message);
        log.info("ModuleManager initialized.");

        // ---- hooks ------------------------------------------------------------------------------
        ClientHookListener listener = new ClientHookListener(client, adapter, gui, log);
        HookBridge.install(listener);
        TransformerManager tm = new TransformerManager(inst);
        List<String> caps = tm.checkCapabilities();
        if (!inst.isRetransformClassesSupported()) {
            report(Stage.HOOKS_REGISTERED, StageResult.FAIL, "Instrumentation capability missing: " + caps);
            report(Stage.COMPLETE, StageResult.FAIL, "Stopped at hook registration");
            return;
        }
        if (!caps.isEmpty()) log.warn("Instrumentation note: " + caps);
        try {
            adapter.registerHooks();
        } catch (Throwable t) {
            log.error("Hook definitions rejected", t);
            report(Stage.HOOKS_REGISTERED, StageResult.FAIL, "Hook definitions rejected: " + t);
            report(Stage.COMPLETE, StageResult.FAIL, "Stopped at hook registration");
            return;
        }
        TransformerManager.Result tr = tm.install(registry, gameLoader, new File(dataDir, "dumps"));
        for (Map.Entry<String, String> e : tr.applied.entrySet()) log.info("Hook '" + e.getKey() + "' applied to " + e.getValue());
        for (Map.Entry<String, String> e : tr.failed.entrySet()) log.error("Hook '" + e.getKey() + "' failed: " + e.getValue(), null);
        if (!tr.failed.isEmpty()) {
            HookBridge.uninstall();
            report(Stage.HOOKS_REGISTERED, StageResult.FAIL, "Failed hooks: " + tr.failed);
            report(Stage.COMPLETE, StageResult.FAIL, "Stopped at hook registration; affected classes left unmodified");
            return;
        }
        report(Stage.HOOKS_REGISTERED, StageResult.OK, tr.applied.size() + "/" + registry.size() + " hooks applied " + tr.applied
                + (tr.notLoaded.isEmpty() ? "" : "; pending class load: " + tr.notLoaded));
        log.info("Game Hooks registered.");

        // ---- wait for the game thread to call us -------------------------------------------------
        boolean ticked = listener.firstTickLatch().await(WAIT_TICK_MS, TimeUnit.MILLISECONDS);
        if (!ticked) {
            report(Stage.HOOK_VERIFIED, StageResult.FAIL, "Tick hook did not fire within " + WAIT_TICK_MS / 1000 + " s (game frozen or tick method not executed)");
            report(Stage.CLICKGUI_REGISTERED, StageResult.FAIL, "ClickGUI is created on the first game tick, which never arrived");
            report(Stage.COMPLETE, StageResult.FAIL, "Partial initialization: hooks installed but never called");
            return;
        }
        report(Stage.HOOK_VERIFIED, StageResult.OK, "Tick hook fired on thread '" + listener.gameThreadName() + "' (" + HookBridge.callCount("tick") + " calls)");

        Throwable guiErr = listener.firstTickError();
        if (guiErr != null || !gui.isRegistered()) {
            log.error("ClickGUI initialization failed", guiErr);
            report(Stage.CLICKGUI_REGISTERED, StageResult.FAIL, "ClickGUI screen could not be built: " + guiErr);
            report(Stage.COMPLETE, StageResult.FAIL, "Partial initialization: client running without ClickGUI");
            return;
        }
        report(Stage.CLICKGUI_REGISTERED, StageResult.OK, "Generated screen class registered; toggle key " + Keys.name(gui.guiKey())
                + " (native RIGHT SHIFT code " + adapter.rightShiftKeyCode() + ")");
        log.info("ClickGUI registered.");
        log.info("Press " + Keys.name(gui.guiKey()) + " to open ClickGUI.");

        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            public void run() { Client c = Client.get(); if (c != null) c.shutdown(); }
        }, "KindInject-Shutdown"));

        if (STATE.allRequiredOk()) {
            gui.setInjectionStatus("Injected");
            report(Stage.COMPLETE, StageResult.OK, "All required stages verified");
            log.info("Injection completed successfully.");
        } else {
            report(Stage.COMPLETE, StageResult.FAIL, "Not all required stages passed");
        }
    }

    private static void report(Stage s, StageResult r, String msg) {
        STATE.set(s, r, msg);
        hs.stage(s, r, msg);
        String line = s.title() + ": " + r + " - " + msg;
        if (r == StageResult.FAIL) log.error(line, null); else log.debug(line);
    }

    private static void resendState() {
        log.info("Agent already active in this JVM; reporting existing state (agents cannot be unloaded).");
        hs.log(StageResult.WARN, "Agent was already injected into this JVM; re-sending recorded stages");
        for (Map.Entry<Stage, AgentState.Record> e : STATE.snapshot().entrySet()) {
            hs.stage(e.getKey(), e.getValue().result, e.getValue().message + " (recorded earlier)");
        }
    }

    static int javaMajor(String v) {
        if (v == null) return 0;
        if (v.startsWith("1.")) v = v.substring(2);
        int i = 0;
        while (i < v.length() && Character.isDigit(v.charAt(i))) i++;
        try { return Integer.parseInt(v.substring(0, i)); } catch (NumberFormatException e) { return 0; }
    }

    private static String head(List<String> l) {
        return l.size() <= 5 ? l.toString() : l.subList(0, 5) + " ...";
    }
}
