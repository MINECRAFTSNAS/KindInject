# 注入验证报告 / Injection Report

## 验证等级说明

| 等级 | 含义 |
|---|---|
| **编译验证** | 代码编译通过 |
| **字节码验证** | 用 ASM 对**真实** 1.8.9 / 1.21.11 客户端 JAR 中的类执行 Hook 转换、生成 Screen 子类，并做数据流校验；映射表与官方映射逐项比对 |
| **模拟验证** | 真实 Injector + 真实 Agent + 真实 JVM Attach（Java 8 与 Java 21），目标是 `tools/simulation` 中的**桩类**运行时：类名、方法名、描述符与真实客户端一致，但没有真实渲染/LWJGL/GLFW/游戏逻辑 |
| **实际注入验证** | 在真实启动的 Minecraft 中注入 |

**本次环境没有图形显示，也没有游戏资源和库，因此未执行“实际注入验证”。** 以下结论只到“模拟验证”为止。

## 模拟验证结果（2026-12-20）

| 步骤 | 1.8.9 桩（Java 8u514） | 1.21.11 桩（Java 21.0.13） |
|---|---|---|
| 扫描识别（主类 + 客户端 JAR + 参数 + 游戏目录） | ✅ | ✅ |
| JVM Attach | ✅ | ✅ |
| Agent 加载 | ✅（legacy “0” 回复已正确处理） | ✅ |
| 版本检测 | ✅ 代码来源 `versions/1.8.9/1.8.9.jar` | ✅ `version.json` id=1.21.11 |
| 游戏 Log4j 桥接 | ✅ log4j 2.0-beta9 | ✅ log4j 2.25.2 |
| 映射校验 | ✅ 32 项 | ✅ 42 项 |
| Hook 注册（retransform 已加载类） | ✅ 4/4 | ✅ 4/4 |
| Tick Hook 在游戏主线程触发 | ✅ thread `main` | ✅ thread `main` |
| ClickGUI 注册 | ✅ `kindinject_gen.ClickGuiScreen189` 继承 `axu` | ✅ `kindinject_gen.ClickGuiScreen12111` 继承 `gsb` |
| Injector 显示 | ✅ INJECTION SUCCESS，100% | ✅ INJECTION SUCCESS，100% |
| 右 Shift 打开 | ✅ | ✅ |
| 绘制五个分类、Demo Module、版本号、RIGHT SHIFT 提示 | ✅ | ✅ |
| 点击 Demo Module 切换为 ON（日志 `Module Demo Module [Combat] enabled`） | ✅ | ✅ |
| GUI 打开时右 Shift 关闭 | ✅ | ✅ |
| ESC 关闭 | ✅ | ✅ |
| 不暂停游戏 | ✅ | ✅ |
| `logs/latest.log` 中的 `[Client]` 记录 | ✅ 17 行 | ✅ 17 行 |
| 失败路径：映射不符时报告 PARTIAL INITIALIZATION 并列出失败项 | ✅ | ✅ |
| 二次注入：已成功则重发状态，失败后可从头重试 | ✅ | ✅ |

模拟游戏中记录到的日志（1.21.11）：

```text
[KindInject-Bootstrap/INFO]: [Client] Injector attached successfully.
[KindInject-Bootstrap/INFO]: [Client] Detected Minecraft Version: 1.21.11
[KindInject-Bootstrap/INFO]: [Client] Detected Java Runtime: 21 (21.0.13.1)
[KindInject-Bootstrap/INFO]: [Client] Client Core initialized.
[KindInject-Bootstrap/INFO]: [Client] Minecraft Adapter loaded.
[KindInject-Bootstrap/INFO]: [Client] EventBus initialized.
[KindInject-Bootstrap/INFO]: [Client] ModuleManager initialized.
[KindInject-Bootstrap/INFO]: [Client] Game Hooks registered.
[KindInject-Bootstrap/INFO]: [Client] ClickGUI registered.
[KindInject-Bootstrap/INFO]: [Client] Press RIGHT SHIFT to open ClickGUI.
[KindInject-Bootstrap/INFO]: [Client] Injection completed successfully.
```

复现：`./gradlew dist && tools/simulation/run-sim.sh 1.21.11 <JDK21> <JDK21>`（1.8.9 用 JDK 8 作为目标）。

## 尚需在真实游戏中确认

1. 1.8.9：`Gui.drawRect` / `FontRenderer` 在 GuiIngame 尾部与 GuiScreen 中的 GL 状态（颜色、混合）是否完全正确。
2. 1.21.11：通过 `GuiGraphics.fill/drawString` 延迟提交的绘制在 HUD 与 Screen 中的层级与透明度。
3. 真实 LWJGL2 / GLFW 输入下右 Shift 的按下、重复与焦点行为。
4. Windows：进程扫描与 `javaw.exe` 识别已于 2026-12-26 用户实测（游戏启动后约 0.1 秒完成；首次扫描在游戏仍在启动时会超时跳过，属预期）；Swing 界面实际观感仍未记录。
5. 官方启动器自带 Java 运行时下的 Attach 行为。

建议测试清单：启动原版 → `--list` 确认识别 → Inject → 标题界面与进入世界后分别按右 Shift → 切换五个分类 → 点击 Demo Module → 拖动窗口 → 改变窗口大小/GUI 缩放 → 检查 `.minecraft/logs/latest.log`。

## Real-game test 1 (2026-12-21, user, Windows)

- Target: vanilla Minecraft 1.8.9, Java 1.8.0_513 (Oracle HotSpot), injector on JDK 21.
- Result: FAILED at "Loading agent" with `AgentLoadException: 0`, although the agent's own "Agent loaded" stage arrived OK right after.
- Cause: on Windows, the JDK 21 attach client reports a Java 8 target's success reply as the bare message `0` (Linux/macOS report `Failed to load agent library: 0`). Only the second form was recognised.
- Fix (0.1.1): both forms are treated as the legacy success reply; the agent handshake still decides the result. Unit tests added (LegacyReplyTest).

## Real-game test 2 (sandbox, 2026-12-21, ClickGUI 0.2.0)

真实原版客户端，Linux ARM64 + Xvfb：1.21.11（Java 21.0.13）与 1.8.9（Java 1.8.0_514）均 **INJECTION SUCCESS**，全部阶段 OK，Hook 在 `Render thread` / `Client thread` 触发。1.8.9 的 Java 8 回复按 0.1.1 修复识别为成功。0.1.0 在 1.21.11 上的 render2d VerifyError 已修复。详见 [clickgui-report.md](clickgui-report.md)。


## 2026-12-22 命令系统 + Sprint（真实游戏，Linux ARM64，Xvfb）

| 版本 | Hook | `.bind Sprint R` | `.nope` | 普通聊天 `hello` | 按 R 开关 Sprint |
|---|---|---|---|---|---|
| 1.8.9（Java 8） | `chat` → `bew.e(String)`（EntityPlayerSP.sendChatMessage） | 本地提示 Bound Sprint to [R]，未发往服务器 | 本地提示 Unknown command | 正常发出 `<KindTest> hello` | 启用 + Toast |
| 1.21.11（Java 21） | `chat` → `hig.c(String)`（ClientPacketListener.sendChat） | 同上 | 同上 | 同上 | 启用 + Toast |


## 2026-12-23 OptiFine / Forge（0.4.0，真实游戏，Linux ARM64，Xvfb）

| 环境 | 运行时名 | 结果 | Hook（render2d 落点） | 验证 |
|---|---|---|---|---|
| Forge 1.8.9 11.15.1.2318（Java 8，LaunchClassLoader） | SRG | INJECTION SUCCESS，57 项映射校验通过 | `GuiIngameForge`（Forge 覆盖了 renderGameOverlay） | ClickGUI、HUD、`.config list` |
| Forge 1.8.9 + OptiFine HD U M5（mods） | SRG | INJECTION SUCCESS | `GuiIngameForge` | ClickGUI、HUD + Watermark、`.config list` |
| OptiFine 1.8.9 HD U M5 独立版（LaunchWrapper） | 混淆名 | INJECTION SUCCESS | `avo` | ClickGUI、HUD、`.bind` |
| Forge 1.21.11 61.2.5（Java 21，TransformingClassLoader，命名模块 `minecraft`） | Mojang | INJECTION SUCCESS，64 项映射校验通过；模块开放 515 个包 | `net/minecraft/client/gui/Gui` | ClickGUI、HUD、Sprint、`.config list` |
| Forge 1.21.11 61.0.8 + OptiFine HD U J9（OptiFine 放 mods） | Mojang | INJECTION SUCCESS，64 项映射校验通过 | `net/minecraft/client/gui/Gui` | ClickGUI、HUD + Watermark |
| OptiFine 1.21.11 HD U J9 独立版（LaunchWrapper） | 混淆名 | INJECTION SUCCESS | `giq` | ClickGUI、HUD、`.bind list` |

第一次 Forge 1.21.11 注入失败：选中了应用类加载器里一份未启动的 Minecraft 类（`getInstance()` 为 null）。已修复（优先命名模块里的类）。截图：`docs/screenshots/forge-*.png`、`optifine-*.png`。

2026-12-24 补测 Forge 1.21.11 + OptiFine：OptiFine 官网标注 HD U J9 对应 Forge 61.0.8（0.4.0 当时测的是 61.2.5），按 61.0.8 重搭一套后注入成功，OptiFine 以 Forge mod 方式加载（日志 `[OptiFine] Disable Forge light pipeline`），6 个 Hook 全部落在 `net/minecraft/client/gui/Gui` 等 Mojang 名类上。截图：`docs/screenshots/forge-optifine-1.21.11-clickgui.png`、`forge-optifine-1.21.11-hud.png`。

## 2026-12-28 F3 隐藏 + 命令系统（真实游戏，Linux ARM64，Xvfb）

原版 1.8.9（Java 8）与 1.21.11（Java 21）各注入一次（`INJECTION SUCCESS`），在游戏内逐条执行：

| 验证项 | 1.8.9 | 1.21.11 | 结果 |
|---|---|---|---|
| HUD 显示 | `.toggle hud` → `HUD: ON`，左上角出现 `Sprint` 行 | 同左 | 通过 |
| F3 隐藏 | F3 打开调试屏时 HUD 行消失，再按 F3 恢复 | 同左 | 通过（截图 `189-f3-hud-hidden.png`、`121-f3-hud-hidden.png`） |
| `.help` | 列出 bind / config / toggle / hide / show / help / `<module>` | 同左 | 通过（截图 `189-commands-help.png`、`121-commands-help.png`） |
| `.toggle <模块>` | `.toggle sprint` → `Sprint: ON`，`.toggle sprint off` → `OFF` | 同左 | 通过 |
| `.hide` / `.show` | `.hide sprint` → `Sprint has been hidden in HUD`，HUD 行消失；`.show sprint` 恢复 | 同左 | 通过 |
| 命令不发往服务器 | 聊天栏只出现本地 `[KindInject]` 提示 | 同左 | 通过 |

测试后已把两个客户端恢复为测试前状态（Sprint、HUD 关闭，Sprint 未隐藏）。截图见 `docs/screenshots/`。

同轮补测 Demo Module 删除后的空分类界面：1.8.9 与 1.21.11 打开 ClickGUI 都显示 “No modules registered in Combat / Modules are added through the Module API.”，Client Info 显示 `Modules 5 (0 on)`（截图 `189-gui-empty-category.png`、`121-gui-empty-category.png`）。

## 2026-12-26 Windows 实测（用户）

- 环境：Windows，原版 1.21.11，Java 21.0.12.1，注入器 JDK 21。
- 进程扫描：游戏启动后约 0.1 秒完成；首次扫描在游戏仍在启动时 6 秒超时并跳过（预期行为）。
- 注入：INJECTION SUCCESS，5 个模块注册（Sprint、Blink、Settings Showcase、Watermark、HUD），7/7 钩子应用。
- 备注：同日修复 Forge 1.21.11 握手回连（`9f86639`，IPv6 回环）；已注入旧 Agent 的游戏需重启后再测。
