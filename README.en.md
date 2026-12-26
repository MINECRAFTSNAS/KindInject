# KindInject — Minecraft Runtime Injection Client Framework (1.8.9 / 1.21.11)

[中文](README.md) | **English**

KindInject is a Minecraft Java Edition runtime client framework that is **independent of Forge/Fabric**. It is not a mod itself. A desktop injector uses the Java Attach API to load a Java agent into a Minecraft process **that you started yourself** (vanilla, OptiFine or Forge); the agent hooks game methods at runtime with ASM, initializes the client core and draws a ClickGUI inside the game.

> This phase contains the injection framework, client core, ClickGUI and injection verification. The Combat / Movement / Player / Render / Other categories only hold **demo modules with no gameplay effect**; real features are left for future, properly licensed modules.

![ClickGUI 1.21.11](docs/screenshots/1.21.11-03-settings-panel.png)

## Features

| Part | What it does |
|---|---|
| Injector | Java 21 + Swing + FlatLaf dark UI; automatic Minecraft JVM discovery; process / version / Java / loader detection; honest progress bar (indeterminate while waiting on the target JVM); stage checklist; live colored log (clear / copy / save / auto-scroll); rolling log file `logs/injector.log` |
| Handshake | One-shot callback port bound to `127.0.0.1` + random token; distinguishes JVM attach, agent load, client core, version adapter, hook registration, hook fired on the game thread, ClickGUI registration; shows **INJECTION SUCCESS** only when every required stage passed, otherwise **PARTIAL INITIALIZATION** naming the failing stage |
| Agent | `agentmain` + `premain`; Java 8 bytecode (runs on Java 8 and Java 21); hook bridge on the bootstrap class path so any class loader can reach it; ASM relocated to `com.kindinject.shaded.asm` |
| Version adapters | Separate implementations for 1.8.9 (Notch names / MCP stable_22, LWJGL 2, GuiScreen) and 1.21.11 (Mojang official mappings, GLFW, Screen / GuiGraphics); every mapping is checked against the live classes before hooking |
| Loader compatibility (0.4.0) | Detects which names the game classes carry at runtime: vanilla / OptiFine use obfuscated names, Forge 1.8.9 SRG names (`func_71410_x`), Forge 1.21.11 Mojang names (`Minecraft.tick`). The two extra name tables are generated from the official mapping files and bundled with the agent (`kindinject/mappings/*.tsv`, checked entry by entry in tests). HUD classes Forge replaces (e.g. `GuiIngameForge`) get the render hook instead of the vanilla class; Forge 1.21.11's named `minecraft` module is opened to KindInject with `Instrumentation.redefineModule` |
| ASM | HookRegistry rejects duplicates; exact class + method name + descriptor match; only the game class loader's targets are touched; original bytes kept (`kindinject/dumps/`); idempotent; on failure the class stays unmodified and the failure is reported |
| Client core | EventBus (Tick / Render2D / Render3D / Key / World / Player / Input events, all from real hooks), Module / Category / Settings, ModuleManager (registration, lookup, toggling, lifecycle, config save/load, event subscription) |
| ClickGUI 0.2.0 | Dark purple translucent style: sidebar with five categories, category banner, module cards, Module Info / Client Information (the Config card was removed in 0.3.0; use the `.config` command); 8 setting controls (toggle, slider, integer/decimal input, dropdown, mode selector, color picker, keybind); frame-time animations for toggle, hover, category, open and close; RIGHT SHIFT (rebindable), layered ESC, right-click settings, mouse wheel, drag, resize, module hotkeys; JSON configs (`kindinject/config/<name>.json`, the last one used is remembered, corrupt files recovered; each file records the client version, and a config written by another version is no longer trusted: it is kept as `*.outdated-<version>` and replaced by defaults); toast notifications; GUI-scale aware. Verified in real 1.8.9 / 1.21.11, screenshots in [docs/screenshots](docs/screenshots) |
| Commands | Chat commands with the `.` prefix (structure follows Myau, used with permission): `.bind <module> <key>` / `.bind <module> none` / `.bind list`; `.config load|save <name>`, `.config list`, `.config folder`, `.config reset` (aliases `.cfg`, `.c`); `.toggle <module> [on|off]` (`.t`), `.hide <module|*>` (`.h`), `.show <module|*>` (`.s`, `.unhide`), `.help`; `.<module> [setting] [value]` to list or change settings (setting names without spaces, any case, e.g. `.hud positionx right`; hide/show state is saved with the config). A `chat` hook on the game's send-chat method (1.8.9 `EntityPlayerSP.sendChatMessage`, 1.21.11 `ClientPacketListener.sendChat`) posts a cancellable `ChatSendEvent`, so command lines never reach the server. Client code reaches the game only through the `GameBridge` interface (chat output, sending chat, sprint key) |
| Modules | Movement: `Sprint` (holds the sprint key; Myau's fov-fix not ported yet) |
| Logging | In-game records go through the game's own Log4j (reflectively) into `logs/latest.log` as `[Client] ...`; on failure it falls back to game stdout + `kindinject/logs/agent.log` and reports that to the injector |

## Support matrix

| Environment | Status |
|---|---|
| Vanilla 1.8.9 + Java 8 (HotSpot) | ✅ supported (Notch runtime names) |
| Vanilla 1.21.11 + Java 21 (HotSpot) | ✅ supported (official obfuscated runtime names) |
| OptiFine 1.8.9 (HD U M5, standalone install) | ✅ supported, verified in the real game |
| Forge 1.8.9 (11.15.1.2318) | ✅ supported (SRG runtime names), verified in the real game |
| Forge 1.8.9 + OptiFine (OptiFine in mods) | ✅ supported, verified in the real game |
| OptiFine 1.21.11 (HD U J9, standalone install) | ✅ supported, verified in the real game |
| Forge 1.21.11 (61.2.5) | ✅ supported (Mojang runtime names), verified in the real game |
| Forge 1.21.11 + OptiFine (Forge 61.0.8 + OptiFine HD U J9, OptiFine in mods) | ✅ supported, verified in the real game |
| NeoForge 1.21.11 | ⚠️ should work (same Mojang names), not tested |
| Fabric / Quilt | ⛔ detected and refused (intermediary runtime names, not adapted) |
| Other versions | ⛔ refused with a message |
| OpenJ9 | ⚠️ untested |

OptiFine / Forge real-game screenshots: [Forge 1.8.9](docs/screenshots/forge-1.8.9-hud-command.png) · [Forge + OptiFine 1.8.9](docs/screenshots/forge-optifine-1.8.9-hud.png) · [OptiFine 1.8.9](docs/screenshots/optifine-1.8.9-hud-command.png) · [Forge 1.21.11](docs/screenshots/forge-1.21.11-clickgui.png) · [OptiFine 1.21.11](docs/screenshots/optifine-1.21.11-hud-command.png) · [Forge + OptiFine 1.21.11](docs/screenshots/forge-optifine-1.21.11-clickgui.png)

> Important: read [reports/injection-report.md](reports/injection-report.md) to see what was verified against a real game and what was verified in simulation.

## Quick start

Requires **JDK 21+** (the injector needs the `jdk.attach` module; a JRE is not enough).

```bash
./gradlew dist          # Windows: gradlew.bat dist
```

Output:

```text
build/
├── injector/
│   ├── MinecraftInjector.jar
│   ├── MinecraftInjector.bat     # Windows launcher
│   └── MinecraftInjector.sh
├── agent/
│   └── MinecraftClientAgent.jar
└── libs/
    └── DEPENDENCIES.txt          # dependencies are shaded into the two jars
```

1. Start **1.8.9** or **1.21.11** (vanilla, OptiFine or Forge) from your launcher (same Windows user as the injector; don't mix elevated and normal).
2. Run `build/injector/MinecraftInjector.bat`, press **Refresh**, select the process, press **Inject**.
3. After **INJECTION SUCCESS**, go back to the game and press **RIGHT SHIFT** to open the ClickGUI; RIGHT SHIFT, ESC or the `x` button close it. RIGHT SHIFT also opens it over the death screen, the survival inventory and the ESC game menu: that screen stays visible behind it (no interaction; clicks only reach the GUI) and comes back when the GUI closes; over the ESC menu singleplayer stays paused. Not over the creative inventory (typing in its search box would clash with RIGHT SHIFT).

CLI mode (also used by automated tests):

```bash
java -jar MinecraftInjector.jar --list
java -jar MinecraftInjector.jar --inject <pid> [--agent path/to/MinecraftClientAgent.jar]
```

About the EXE: a native Windows EXE cannot be produced in the Linux build environment, so no "looks-runnable" fake EXE is shipped. On Windows, `scripts/build-exe.ps1` uses jpackage to build `MinecraftInjector.exe` with a bundled runtime that includes jdk.attach (the script has not been run on Windows yet).

## Layout

```text
common/                    handshake protocol, stages, version constants (Java 8)
adapter-api/               MinecraftAdapter, MappingTable, GameHook/InsertCallHook/CancellableHeadHook, HookBridge (Java 8)
client-core/               Client, EventBus, Module/Category/Settings, ModuleManager, CommandManager, GameBridge, ChatUtil (Java 8)
clickgui/                  version independent ClickGUI layout/animation/theme (Java 8)
modules/                   module slots for the five categories + demo modules (Java 8)
version-adapter/
  minecraft-1.8.9/         Minecraft189Adapter / Mappings / Hooks / Input / Renderer / ClickGUI / GameBridge
  minecraft-1.21.11/       Minecraft12111Adapter / Mappings / Hooks / Input / Renderer / ClickGUI / GameBridge
agent/                     AgentMain, AgentBootstrap, HandshakeManager, AgentLogger, instrumentation/*
injector/                  ui/*, process/*, attach/*, logging/* (Java 21)
tools/simulation/          simulated runtimes (stub classes, not real Minecraft) + run-sim.sh
reports/                   build, compatibility, injection, test reports and known issues
scripts/                   launchers and EXE packaging script
```

## Adding modules

Extend `com.kindinject.client.module.Module`, implement `onEnable/onDisable`, override `onUpdate/onRender2D/onRender3D` as needed, and register it in the matching category's `create(...)` under `modules/`. Only integrate code you are allowed to use; never depend on other clients' private code or unlicensed binaries.

## Tests

```bash
./gradlew test                                              # 55 unit / bytecode tests
tools/simulation/run-sim.sh 1.21.11 <JDK21> <JDK21>         # end-to-end on a simulated runtime
tools/simulation/run-sim.sh 1.8.9   <JDK8>  <JDK21>
```

Bytecode tests read the real client jars and official mappings from `../mc/` (override with `-Dkindinject.mc.dir=`) and are skipped when absent. Client jars are not distributed with the repository.

## Safety and scope

- Only operates on Minecraft processes started by the current user; attach refusals are reported, never worked around.
- No hidden processes or agents, no anti-cheat bypass, privilege escalation, persistence or system-wide injection, no native DLL injection.
- Session secrets such as `--accessToken` are redacted from the UI and logs.
- Respect server rules and the Minecraft EULA.

## Reports

[Build](reports/build-report.md) · [Compatibility](reports/compatibility-report.md) · [Injection](reports/injection-report.md) · [Tests](reports/test-report.md) · [ClickGUI](reports/clickgui-report.md) · [Known issues](reports/known-issues.md)
