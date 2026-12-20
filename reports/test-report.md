# 测试报告 / Test Report

`./gradlew test`：**33 个测试，全部通过，0 跳过**（真实客户端 JAR 位于 `../mc/`）。

| 模块 | 测试类 | 数量 | 覆盖 |
|---|---|---|---|
| common | HandshakeMessageTest | 4 | 握手行编码/解码、Token、非法行 |
| adapter-api | InsertCallHookTest | 3 | 精确描述符匹配、幂等、错误类/方法、非法定义 |
| adapter-api | MappingTableTest | 1 | 对照运行中类校验（含构造器）、重复与缺失映射 |
| client-core | EventBusTest | 1 | 按类型分发、监听器异常隔离、关闭后不再分发 |
| modules | ClickGuiFlowTest | 5 | 五分类、右 Shift 防抖与不抢占其他界面、分类切换、点击切换模块、拖动、点击穿透、事件只发给启用模块、配置保存读取 |
| injector | RuntimeDetectorTest | 6 | 1.8.9/1.21.11 识别、仅凭名称不认定、版本/Loader/Java 不符、Token 脱敏、Java 版本解析 |
| injector | InjectorCoreTest | 3 | 状态机只允许真实推进、握手只接受正确 Token、日志滚动与异常堆栈 |
| minecraft-1.8.9 | Minecraft189BytecodeTest | 5 | 映射在真实 JAR 中存在、与 MCP 一致、4 个 Hook 在真实类上转换且通过数据流校验、`Z()` 位于 `Keyboard.next()` 循环、生成的 GuiScreen 子类覆盖真实方法 |
| minecraft-1.21.11 | Minecraft12111BytecodeTest | 5 | 映射在真实 JAR 中存在、与 Mojang 映射一致、4 个 Hook 转换且类版本不变、keyPress 局部变量假设、生成的 Screen 子类覆盖真实 public 方法 |

另有端到端模拟测试 `tools/simulation/run-sim.sh`（结果见 injection-report.md）。

## 测试中发现并修复的问题

1. `InsertCallHook.validate()` 接受非法描述符（`Type.getMethodType` 不抛异常）→ 改为正则校验。
2. `MappingTable.verify()` 用 `getDeclaredMethods` 查找 `<init>`，构造器永远“缺失” → 改用构造器查找。若未修复，真实游戏中两个版本都会在映射校验阶段失败。
3. JDK 21 attach 客户端把 Java 8 目标的成功回复误报为失败 → 识别该回复并以握手为准。
4. `AgentState.allRequiredOk()` 把尚未上报的 COMPLETE 也计入 → 导致所有阶段通过仍显示失败，已修复。
