# KindInject — Minecraft 运行时注入客户端框架（1.8.9 / 1.21.11）

**中文** | [English](README.en.md)

KindInject 是一个**独立于 Forge/Fabric** 的 Minecraft Java 版运行时客户端框架（自身不是 Mod）：桌面注入器（Injector）通过 Java Attach API 把 Java Agent 加载进**你自己启动的** Minecraft 进程（原版、OptiFine 或 Forge），Agent 用 ASM 在运行时挂钩游戏方法，初始化客户端核心，并在游戏内绘制 ClickGUI。

> 当前阶段只包含注入框架、客户端核心、ClickGUI 和注入状态验证。Combat / Movement / Player / Render / Other 五个分类：Demo 模块已于 2026-12-26 移除（只保留在测试里），目前 Combat、Player 为空分类。

![ClickGUI 1.21.11](docs/screenshots/1.21.11-03-settings-panel.png)

## 功能一览

| 部分 | 内容 |
|---|---|
| Injector | Java 21 + Swing + FlatLaf 深色界面；自动扫描 Minecraft JVM；进程/版本/Java/Loader 识别；真实进度条（等待外部 JVM 时显示不确定进度）；阶段清单；实时彩色日志（清空 / 复制 / 保存 / 自动滚动）；滚动日志文件 `logs/injector.log` |
| 握手 | 仅绑定 `127.0.0.1` 的一次性回调端口 + 随机 Token；区分 JVM Attach、Agent 加载、Client Core、版本适配、Hook 注册、Hook 在游戏线程触发、ClickGUI 注册；全部必需阶段通过才显示 **INJECTION SUCCESS**，否则显示 **PARTIAL INITIALIZATION** 并指出失败阶段 |
| Agent | `agentmain` + `premain`；Java 8 字节码（同时运行于 Java 8 与 Java 21）；Hook Bridge 放到 bootstrap class path，任何 ClassLoader 都可调用；ASM 已重定位到 `com.kindinject.shaded.asm` |
| 版本适配 | 1.8.9（Notch 名 / MCP stable_22，LWJGL2，GuiScreen）与 1.21.11（Mojang 官方映射，GLFW，Screen / GuiGraphics）各自独立实现；映射表注入前逐项对照运行中的类校验 |
| 加载器兼容（0.4.0） | 自动识别游戏运行时用的类名：原版 / OptiFine 用混淆名，Forge 1.8.9 用 SRG 名（`func_71410_x`），Forge 1.21.11 用 Mojang 名（`Minecraft.tick`）。另两套名字表由官方映射文件生成并随 Agent 打包（`kindinject/mappings/*.tsv`，测试逐项核对）。Forge 替换的 HUD 类（如 `GuiIngameForge`）自动改挂到真正绘制的类；Forge 1.21.11 的 `minecraft` 命名模块通过 `Instrumentation.redefineModule` 对 KindInject 开放 |
| ASM | HookRegistry 防重复；按类名 + 方法名 + 描述符精确匹配；仅处理游戏 ClassLoader 的目标类；保存原始字节码（`kindinject/dumps/`）；幂等；失败时类保持原样并报告 |
| Client Core | EventBus（Tick / Render2D / Render3D / Key / World / Player / Input 事件均来自真实 Hook）、Module / Category / Settings、ModuleManager（注册、查询、开关、生命周期、配置保存读取、事件订阅） |
| ClickGUI 0.2.0 | 紫黑半透明风格：侧栏五分类 + 分类横幅 + 模块卡片 + Module Info / Client Information（0.3.0 起 Config 卡片移除，改用 `.config` 命令）；8 种设置控件（开关、滑块、整数/小数输入、下拉、模式、取色器、按键）；按真实帧时间的开关/悬停/分类/打开关闭动画；右 Shift（可改）、ESC 逐层返回、右键设置、滚轮、拖动、改大小、模块快捷键；JSON 配置（`kindinject/config/<名字>.json`，记住上次使用的配置，损坏自动恢复；配置里记录客户端版本，**其他版本写的配置不再信任**，改名为 `*.outdated-<版本>` 保留并换成默认值）；Toast 通知；按 GUI Scale 自适应。已在真实 1.8.9 / 1.21.11 中验证，截图见 [docs/screenshots](docs/screenshots) |
| 命令 | `.` 前缀聊天命令（结构参照 Myau，已获授权）：`.bind <模块> <按键>` / `.bind <模块> none` / `.bind list`；`.config load|save <名字>`、`.config list`、`.config folder`、`.config reset`（别名 `.cfg`、`.c`）；`.toggle <模块> [on|off]`（`.t`）、`.hide <模块|*>`（`.h`）、`.show <模块|*>`（`.s`、`.unhide`）、`.help`；`.<模块> [设置] [值]` 查看/修改设置（设置名去空格、不分大小写，如 `.hud positionx right`；hide/show 状态随配置保存）。在游戏发送聊天的方法上加 `chat` Hook（1.8.9 `EntityPlayerSP.sendChatMessage`，1.21.11 `ClientPacketListener.sendChat`），发出可取消的 `ChatSendEvent`，命令不会发到服务器。客户端代码只通过 `GameBridge` 接口访问游戏（本地聊天提示、发送聊天、疾跑键） |
| 模块 | Movement：`Sprint`（按住疾跑键；Myau 的 fov-fix 暂未移植） |
| 日志 | 游戏内日志通过游戏自己的 Log4j（反射）写入 `logs/latest.log`，格式 `[Client] ...`；失败时回退到游戏 stdout + `kindinject/logs/agent.log` 并在 Injector 中报告 |

## 支持矩阵

| 环境 | 状态 |
|---|---|
| 原版 1.8.9 + Java 8（HotSpot） | ✅ 支持（Notch 运行时名） |
| 原版 1.21.11 + Java 21（HotSpot） | ✅ 支持（官方混淆运行时名） |
| OptiFine 1.8.9（HD U M5，独立安装） | ✅ 支持，真实游戏已验证 |
| Forge 1.8.9（11.15.1.2318） | ✅ 支持（SRG 运行时名），真实游戏已验证 |
| Forge 1.8.9 + OptiFine（OptiFine 放 mods） | ✅ 支持，真实游戏已验证 |
| OptiFine 1.21.11（HD U J9，独立安装） | ✅ 支持，真实游戏已验证 |
| Forge 1.21.11（61.2.5） | ✅ 支持（Mojang 运行时名），真实游戏已验证 |
| Forge 1.21.11 + OptiFine（Forge 61.0.8 + OptiFine HD U J9，OptiFine 放 mods） | ✅ 支持，真实游戏已验证 |
| NeoForge 1.21.11 | ⚠️ 应可用（同一套 Mojang 名），未实测 |
| Fabric / Quilt | ⛔ 识别并拒绝（intermediary 运行时名，未适配） |
| 其他版本 | ⛔ 拒绝并提示 |
| OpenJ9 | ⚠️ 未测试 |

OptiFine / Forge 实机截图：[Forge 1.8.9](docs/screenshots/forge-1.8.9-hud-command.png) · [Forge + OptiFine 1.8.9](docs/screenshots/forge-optifine-1.8.9-hud.png) · [OptiFine 1.8.9](docs/screenshots/optifine-1.8.9-hud-command.png) · [Forge 1.21.11](docs/screenshots/forge-1.21.11-clickgui.png) · [OptiFine 1.21.11](docs/screenshots/optifine-1.21.11-hud-command.png) · [Forge + OptiFine 1.21.11](docs/screenshots/forge-optifine-1.21.11-clickgui.png)

> 重要：请先阅读 [reports/injection-report.md](reports/injection-report.md) 了解哪些验证在真实游戏中完成、哪些是模拟验证。

## 快速开始

需要：**JDK 21+**（注入器需要 `jdk.attach` 模块，JRE 不行）。

```bash
./gradlew dist          # Windows: gradlew.bat dist
```

产物：

```text
build/
├── injector/
│   ├── MinecraftInjector.jar
│   ├── MinecraftInjector.bat     # Windows 启动脚本
│   └── MinecraftInjector.sh
├── agent/
│   └── MinecraftClientAgent.jar
└── libs/
    └── DEPENDENCIES.txt          # 依赖已打包进两个 JAR
```

1. 用启动器启动 **1.8.9** 或 **1.21.11**（原版、OptiFine 或 Forge 均可）（与注入器同一个 Windows 用户，不要一个管理员一个普通用户）。
2. 双击 `build/injector/MinecraftInjector.bat`，点 **Refresh**，选中进程，点 **Inject**。
3. 看到 **INJECTION SUCCESS** 后回到游戏，按 **右 Shift** 打开 ClickGUI；再按右 Shift、ESC 或右上角 `x` 关闭。在死亡界面、生存背包、ESC 游戏菜单上也能按右 Shift 打开：原界面保留在后面（不可交互，点击只作用于 GUI），关闭后回到原界面；在 ESC 菜单上打开时单人游戏保持暂停。创造模式背包不支持（搜索框打字会和右 Shift 冲突）。

命令行模式（也用于自动化测试）：

```bash
java -jar MinecraftInjector.jar --list
java -jar MinecraftInjector.jar --inject <pid> [--agent path/to/MinecraftClientAgent.jar]
```

关于 EXE：Linux 构建环境无法生成 Windows 原生 EXE，因此没有提交一个“看起来能用”的假 EXE。在 Windows 上运行 `scripts/build-exe.ps1` 可用 jpackage 生成自带运行时（含 jdk.attach）的 `MinecraftInjector.exe`（该脚本尚未在 Windows 上实测）。

## 项目结构

```text
common/                    握手协议、阶段、版本常量（Java 8）
adapter-api/               MinecraftAdapter、MappingTable、GameHook/InsertCallHook/CancellableHeadHook、HookBridge（Java 8）
client-core/               Client、EventBus、Module/Category/Settings、ModuleManager、CommandManager、GameBridge、ChatUtil（Java 8）
clickgui/                  与版本无关的 ClickGUI 布局/动画/主题（Java 8）
modules/                   五个分类的模块槽（Java 8）
version-adapter/
  minecraft-1.8.9/         Minecraft189Adapter / Mappings / Hooks / Input / Renderer / ClickGUI / GameBridge
  minecraft-1.21.11/       Minecraft12111Adapter / Mappings / Hooks / Input / Renderer / ClickGUI / GameBridge
agent/                     AgentMain、AgentBootstrap、HandshakeManager、AgentLogger、instrumentation/*
injector/                  ui/*、process/*、attach/*、logging/*（Java 21）
tools/simulation/          模拟运行时（桩类，非真实 Minecraft）+ run-sim.sh
reports/                   构建、兼容性、注入、测试报告与已知问题
scripts/                   启动脚本与 EXE 打包脚本
```

## 如何接入新模块

继承 `com.kindinject.client.module.Module`，实现 `onEnable/onDisable`，按需覆盖 `onUpdate/onRender2D/onRender3D`，在 `modules/` 对应分类的 `create(...)` 中注册即可。只接入你有权使用的代码，不要把其他客户端的私有代码或未授权二进制当依赖。

## 测试

```bash
./gradlew test                                              # 55 个单元/字节码测试
tools/simulation/run-sim.sh 1.21.11 <JDK21> <JDK21>         # 模拟运行时端到端
tools/simulation/run-sim.sh 1.8.9   <JDK8>  <JDK21>
```

字节码测试会读取 `../mc/` 下的真实客户端 JAR 与官方映射（可用 `-Dkindinject.mc.dir=` 指定）；缺失时自动跳过。客户端 JAR 不随仓库分发。

## 安全与边界

- 只操作当前用户自己启动的 Minecraft 进程；Attach 被拒绝时如实报错，不绕过 JVM 限制。
- 不隐藏进程或 Agent，不做反作弊绕过、提权、持久化或系统级注入，不使用 Native DLL 注入。
- 命令行中的 `--accessToken` 等会话凭据在界面和日志中自动脱敏。
- 请遵守服务器规则与 Minecraft EULA。

## 报告

[构建](reports/build-report.md) · [兼容性](reports/compatibility-report.md) · [注入](reports/injection-report.md) · [测试](reports/test-report.md) · [ClickGUI](reports/clickgui-report.md) · [已知问题](reports/known-issues.md)
