# 构建报告 / Build Report

日期：2026-12-20 · 版本 0.1.0 · 构建环境：Linux，Temurin JDK 21.0.13 + Temurin JDK 8u514，Gradle 8.10.2（已提交 wrapper）

| 项目 | 结果 |
|---|---|
| `./gradlew build` | ✅ 成功，无编译错误 |
| `./gradlew test` | ✅ 33/33 通过（见 test-report.md） |
| `./gradlew dist` | ✅ 生成 `build/injector/MinecraftInjector.jar`、`build/agent/MinecraftClientAgent.jar`、启动脚本 |
| Agent 字节码目标 | Java 8（`--release 8`），可在 Java 8 与 Java 21 中加载 |
| Injector 字节码目标 | Java 21 |
| Agent Manifest | `Agent-Class` / `Premain-Class: com.kindinject.agent.AgentMain`，`Can-Redefine-Classes: true`，`Can-Retransform-Classes: true` |
| 依赖隔离 | ASM 9.7.1 重定位到 `com.kindinject.shaded.asm`；Hook Bridge 以内嵌 `kindinject-bridge.bin` 形式在运行时加入 bootstrap class path；FlatLaf 3.5.4 打包进 Injector |
| 原生 EXE | ❌ 未生成（Linux 环境无法 jpackage 出 Windows EXE）。提供 `MinecraftInjector.bat` 与 `scripts/build-exe.ps1`（未在 Windows 实测） |

## 各阶段记录

| Phase | 内容 | 验证 |
|---|---|---|
| 1 | 模块化 Gradle（common / adapter-api / client-core / clickgui / modules / 2 个 version-adapter / agent / injector） | 编译 |
| 2 | Injector、ProcessScanner、RuntimeDetector、AttachManager | 单元测试 + 对模拟进程 `--list` |
| 3 | Agent、Instrumentation、HookRegistry、TransformerManager、握手 | 单元测试 + Java 21→8 / 21→21 真实 Attach |
| 4 | 1.8.9 Adapter | 对真实 1.8.9 客户端 JAR 的字节码测试 + MCP 映射交叉校验 + 模拟运行时端到端 |
| 5 | 1.21.11 Adapter | 对真实 1.21.11 客户端 JAR 的字节码测试 + Mojang 映射交叉校验 + 模拟运行时端到端 |
| 6 | Client Core、EventBus、ModuleManager | 单元测试 |
| 7 | 两套 ClickGUI | 共享逻辑单元测试 + 生成的 Screen 子类在真实 JAR 上校验 + 模拟运行时中打开/点击/关闭 |
| 8 | Injector 日志、游戏日志、状态机 | 单元测试 + 模拟运行时 `logs/latest.log` |
| 9 | 真实游戏注入测试 | ⚠️ 未在真实 Minecraft 中执行（见 injection-report.md） |
| 10 | 修复问题、最终构建 | 修复了 4 个由测试/模拟发现的问题（见 known-issues.md “已修复”） |
