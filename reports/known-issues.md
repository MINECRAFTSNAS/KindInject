# 已知问题 / Known Issues

| # | 问题 | 影响 | 状态 |
|---|---|---|---|
| 1 | 未在真实 Minecraft 中执行注入（无图形环境、无游戏资源） | 渲染/输入细节可能需要调整 | 待在 Windows 实测（清单见 injection-report.md） |
| 2 | 未生成原生 `MinecraftInjector.exe` | 需用 `.bat` 或在 Windows 运行 `scripts/build-exe.ps1` | 已提供脚本，未实测 |
| 3 | Injector 需要完整 JDK 21+（jdk.attach） | 只装 JRE 无法运行 | 启动时检测并提示；jpackage 版本可自带 |
| 4 | 只支持原版；Fabric/Forge/NeoForge/Quilt/OptiFine/LaunchWrapper 被拒绝 | 第三方启动器/整合包不可用 | 需要分别适配 intermediary / SRG / Mojang 运行时名 |
| 5 | Agent 无法从 JVM 卸载 | 客户端可 shutdown，但类与 Hook 保留到游戏退出 | JVM 限制，已在界面说明 |
| 6 | Java 21 目标会打印 “A Java agent has been loaded dynamically” 警告 | 仅警告 | 预期行为（JEP 451） |
| 7 | 目标用 `-XX:-EnableDynamicAgentLoading` 或 `-XX:+DisableAttachMechanism` 启动 | 无法注入 | 按设计如实报错，不绕过 |
| 8 | 若 Hook 已安装但后续阶段失败，同一进程内不会重新安装 Hook | 需重启游戏后重试 | 防止重复转换的安全设计 |
| 9 | 游戏仍在启动时注入，Agent 最多等待 60 秒（主类加载）+ 20 秒（首个 tick） | 超时则报告失败阶段 | 可在进入标题界面后注入 |
| 10 | Windows 上读取完整命令行依赖 PowerShell `Get-CimInstance` | 被策略禁用时只用 JVM 自报的命令行 | 有回退 |
| 11 | 1.8.9 版本确认依赖客户端 JAR 路径含 `1.8.9`，否则采用启动参数 `--version` | 改名的版本目录需要参数一致 | 结构校验（32 项映射）仍会把关 |

- Fixed in 0.1.1: false "Target JVM refused to load the agent: 0" on Windows when injecting a Java 8 (1.8.9) game. The agent stays loaded in a game where this happened; restart the game before injecting again for a clean run.
