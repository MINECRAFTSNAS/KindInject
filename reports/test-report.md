# 测试报告 / Test Report

`./gradlew test`：**58 个测试（0.4.0），全部通过，0 跳过**（真实客户端 JAR 位于 `../mc/`）。

| 模块 | 测试类 | 数量 | 覆盖 |
|---|---|---|---|
| common | HandshakeMessageTest | 4 | 握手行编码/解码、Token、非法行 |
| adapter-api | InsertCallHookTest | 3 | 精确描述符匹配、幂等、错误类/方法、非法定义 |
| adapter-api | CancellableHeadHookTest | 3 | 可取消的方法头 Hook（`if (onChatSend(msg)) return;`）：Java 6/8/17 类文件、方法开头即有循环（栈帧）、幂等、无监听器时不拦截、非法定义 |
| adapter-api | MappingTableTest | 1 | 对照运行中类校验（含构造器）、重复与缺失映射 |
| client-core | EventBusTest | 1 | 按类型分发、监听器异常隔离、关闭后不再分发 |
| client-core | CommandManagerTest | 6 | 按 Myau 结构：ChatSendEvent 拦截 `.`+字母/数字开头的行、名称/别名忽略大小写、args[0] 为命令名、`...`/`. hi` 不拦截、未知命令带前缀本地提示、`&` 颜色码（假 GameBridge） |
| modules | ClickGuiFlowTest | 13 | 分类元数据、开关动画时序与防抖、6 种分辨率 × GUI Scale 布局、分类/卡片/开关/信息栏/拖动、滚轮滚动与裁剪、全部 8 种设置控件、GUI 键与模块键位、JSON 保存/读取/重置/损坏恢复/自定义配置、HUD Toast、事件只发给启用模块、旧配置导入 |；0.3.0：命名配置、记住上次配置、旧版本配置被替换并保留、0.2.0 custom/ 目录迁移；`.config` 命令
| injector | RuntimeDetectorTest | 6 | 1.8.9/1.21.11 识别、仅凭名称不认定、版本/Loader/Java 不符、Token 脱敏、Java 版本解析 |
| injector | LegacyReplyTest | 3 | Java 8 目标的 “0” 回复识别 |
| injector | InjectorCoreTest | 3 | 状态机只允许真实推进、握手只接受正确 Token、日志滚动与异常堆栈 |
| minecraft-1.8.9 | Minecraft189BytecodeTest | 5 | 映射在真实 JAR 中存在、与 MCP 一致、4 个 Hook 在真实类上转换且通过数据流校验、`Z()` 位于 `Keyboard.next()` 循环、生成的 GuiScreen 子类覆盖真实方法 |
| minecraft-1.21.11 | Minecraft12111BytecodeTest | 7 | 映射存在且与 Mojang 映射一致、5 个 Hook 转换并经 **JVM 自身校验器**验证、TAIL Hook 读局部变量被拒绝、0.1.0 错误类回归、keyPress 局部变量、生成的 Screen 子类覆盖真实方法 |

另有端到端模拟测试 `tools/simulation/run-sim.sh`（结果见 injection-report.md）。

## 测试中发现并修复的问题

1. `InsertCallHook.validate()` 接受非法描述符（`Type.getMethodType` 不抛异常）→ 改为正则校验。
2. `MappingTable.verify()` 用 `getDeclaredMethods` 查找 `<init>`，构造器永远“缺失” → 改用构造器查找。若未修复，真实游戏中两个版本都会在映射校验阶段失败。
3. JDK 21 attach 客户端把 Java 8 目标的成功回复误报为失败 → 识别该回复并以握手为准。
4. `AgentState.allRequiredOk()` 把尚未上报的 COMPLETE 也计入 → 导致所有阶段通过仍显示失败，已修复。
5. 1.21.11 真实游戏中 HUD Hook 触发 VerifyError（ASM 分析器会重算帧，看不出问题）→ 改为 HEAD 保存参数，并加入 JVM 校验测试。
6. 关闭钩子中首次加载 Json 类失败 → 预加载。

真实游戏测试（0.2.0 ClickGUI）见 [clickgui-report.md](clickgui-report.md)。

## 0.4.0 (2026-12-23): 58 tests, all passing

New: `Minecraft189RuntimeNamesTest` (bundled Forge 1.8.9 SRG overlay equals MCP joined.srg for every entry), `Minecraft12111RuntimeNamesTest` (bundled Forge/NeoForge 1.21.11 Mojang-name overlay agrees with client_mappings.txt), `RuntimeDetectorTest.forgeAndOptiFineAreSupported`. Regenerate the overlays with `./gradlew test -Dkindinject.regen=true` (run twice) after changing a mapping table. Simulation (vanilla stubs) still INJECTION SUCCESS on both versions.
