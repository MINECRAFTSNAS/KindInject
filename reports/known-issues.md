# 已知问题 / Known Issues

| # | 问题 | 影响 | 状态 |
|---|---|---|---|
| 1 | 真实游戏渲染/交互测试在 Linux ARM64 + 软件 OpenGL 中完成；Windows 上已确认原版 1.21.11 注入成功（5 个模块、7/7 钩子，2026-12-26 用户实测） | 显卡驱动/DPI 相关细节可能不同 | 部分完成：Windows 注入已实测，ClickGUI 视觉/DPI 未记录（clickgui-report.md） |
| 2 | 未生成原生 `MinecraftInjector.exe` | 需用 `.bat` 或在 Windows 运行 `scripts/build-exe.ps1` | 已提供脚本，未实测 |
| 3 | Injector 需要完整 JDK 21+（jdk.attach） | 只装 JRE 无法运行 | 启动时检测并提示；jpackage 版本可自带 |
| 4 | Fabric / Quilt 被拒绝（OptiFine、Forge 自 0.4.0 支持） | Fabric 整合包不可用 | 需要 intermediary 名字表 |
| 5 | Agent 无法从 JVM 卸载 | 客户端可 shutdown，但类与 Hook 保留到游戏退出 | JVM 限制，已在界面说明 |
| 6 | Java 21 目标会打印 “A Java agent has been loaded dynamically” 警告 | 仅警告 | 预期行为（JEP 451） |
| 7 | 目标用 `-XX:-EnableDynamicAgentLoading` 或 `-XX:+DisableAttachMechanism` 启动 | 无法注入 | 按设计如实报错，不绕过 |
| 8 | 若 Hook 已安装但后续阶段失败，同一进程内不会重新安装 Hook | 需重启游戏后重试 | 防止重复转换的安全设计 |
| 9 | 游戏仍在启动时注入，Agent 最多等待 60 秒（主类加载）+ 20 秒（首个 tick） | 超时则报告失败阶段 | 可在进入标题界面后注入 |
| 10 | （已修复 2026-12-25）进程扫描曾逐个调用 PowerShell，Windows 上要 30 秒到 1 分钟 | 去掉 PowerShell，改为并行 attach 读取 JVM 自身属性，每个 JVM 限时 6 秒；Linux 上扫描约 0.2 秒；Windows 2026-12-26 实测游戏启动后约 0.1 秒完成扫描（首次扫描在游戏启动中会 6 秒超时跳过，属预期） | 已修复，Windows 已实测 |
| 11 | 1.8.9 版本确认依赖客户端 JAR 路径含 `1.8.9`，否则采用启动参数 `--version` | 改名的版本目录需要参数一致 | 结构校验（32 项映射）仍会把关 |

| 12 | 1.8.9 原版的成就/教程提示（如 “Press 'E'”）画在 ClickGUI 之上 | 遮挡右上角一小块 | 原版绘制顺序，暂不处理 |
| 13 | 窗口很小或 GUI Scale 很大时，以可用最小尺寸为准，GUI 占据大部分画面 | 仅小窗口 | 侧栏自动变为图标模式 |
| 14 | 背景未做模糊，只用半透明 + 描边 | 视觉 | 按要求降级，不引入 Shader |
| 15 | 1.8.9 中下拉框、按键绑定、Load/Reset 未在真实游戏截图验证（1.21.11 已验证，代码共享） | 低 | 单元测试覆盖 |
| 16 | `tools/simulation` 的 ESC 检查在淡出动画结束前读取，1.21.11 显示 screen 仍在 | 仅模拟脚本输出 | 关闭需 180ms 淡出，属预期 |
| 17 | Sprint 只按住疾跑键；Myau 的 fov-fix 未移植（需要 FOV 计算 Hook） | 疾跑时 FOV 会变宽 | 以后加 Hook |
| 18 | Sprint 的实际加速未在沙箱测出（软件渲染只有 2–6 fps，走路距离不可靠）；`.bind`、聊天拦截、按键开关已在两个真实版本验证 | 需 Windows 实测 | 用户测试 |
| 19 | `.bind` 暂不支持鼠标按键 | 只能绑定键盘键 | 以后单独实现 |
| 20 | 升级客户端版本后旧配置会被换成默认值（旧文件保留为 `*.outdated-<版本>`） | 需要重新绑定按键/开启模块 | 按要求，不信任其他版本的配置 |
| 21 | Agent 无法卸载：同一个游戏进程里再次注入新版本，仍运行旧代码 | 更新后测试必须重启游戏再注入 | JVM 限制 |
| 22 | `.config list` 的条目不能点击（Myau 用 ClickEvent） | 需手动输入 `.config load <名字>` | 1.21.11 的 RUN_COMMAND 不走聊天 Hook |
| 23 | NeoForge 1.21.11 未实测（Forge 1.21.11 + OptiFine 已于 2026-12-24 实测通过：Forge 61.0.8 + OptiFine HD U J9） | 理论上与 Forge 1.21.11 相同（Mojang 名） | 待用户测试 |
| 24 | OptiFine 1.21.11 在只有 2 个 CPU 的沙箱里卡在 “Waiting for model sprites”（注入前就卡，与 KindInject 无关）；加 `-XX:ActiveProcessorCount=6` 后正常 | 仅低核数机器 | OptiFine 自身问题 |

- Fixed in 0.2.0: 1.21.11 注入 VerifyError（HUD Hook 在返回处读局部变量）；退出时保存配置 `NoClassDefFoundError`。
- Fixed in 0.1.1: false "Target JVM refused to load the agent: 0" on Windows when injecting a Java 8 (1.8.9) game. The agent stays loaded in a game where this happened; restart the game before injecting again for a clean run.

- 2026-12-25: HUD hides while the F3 debug screen is open (`GameBridge.isDebugScreenOpen`: 1.8.9 `GameSettings.showDebugInfo`, 1.21.11 `Minecraft.getDebugOverlay().showDebugScreen()`). Names checked against the real client jars and official mappings; overlay lines added by hand because the mapping tests currently fail on entries outside this change. 2026-12-28 verified in real vanilla 1.8.9 and 1.21.11: HUD disappears while F3 is open and returns when it closes (`docs/screenshots/189-f3-hud-hidden.png`, `121-f3-hud-hidden.png`).

- 2026-12-25：用户报告原版 1.8.9 注入停在映射校验（`NetHandlerPlayClient#addToSendQueue`、`EntityPlayerSP#sendQueue` 在原版混淆环境下找不到类）。这两条来自用户的 Blink 提交 6c5beda，按约定不由我们修复；Forge 1.8.9 不受影响。

- 2026-12-26：ClickGUI 可在死亡界面、生存背包、ESC 菜单上打开（原界面对象保留并原样放回，不重新初始化，也不调用它的关闭回调，所以背包合成格/鼠标上的物品不会被退回）。已在真实 1.8.9 与 1.21.11 原版中验证：打开、点击不穿透（点 GUI 下方的 Respawn / Save and Quit 无效）、ESC 回到原界面、关闭后 Respawn 正常。已知限制：GUI 打开期间调整窗口大小，后面的原界面保持旧布局直到再次调整；创造模式背包不支持。

- 2026-12-26：Forge 1.21.11 注入卡在握手（Agent did not connect back within 150 s）。原因：Forge 启动参数 `-Djava.net.preferIPv6Addresses=system` 让游戏里的 `InetAddress.getLoopbackAddress()` 变成 `::1`，注入器只监听 `127.0.0.1`，回连被拒（游戏内其实已注入完成）。已修复：注入器固定绑定 `127.0.0.1`，Agent 先连 `127.0.0.1` 再试 JVM 自己的回环地址。已在沙箱 Forge 1.21.11 61.2.5 实测注入成功。已经注入过旧 Agent 的游戏需要重启。
