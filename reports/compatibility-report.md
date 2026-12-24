# 兼容性报告 / Compatibility Report

## 运行时名称与映射

| 版本 | 运行时名称 | 映射来源 | 校验方式 |
|---|---|---|---|
| 1.8.9 | Notch（如 `ave` = Minecraft，`axu` = GuiScreen） | MCP stable_22（joined.srg + methods.csv + fields.csv） | 测试中逐项对照 MCP 与真实 JAR；注入时 `MappingTable.verify()` 对照运行中的类（32 项） |
| 1.21.11 | 官方混淆名（如 `gfj` = Minecraft，`gsb` = Screen） | Mojang `client_mappings.txt` | 测试中逐项对照 Mojang 映射与真实 JAR；注入时对照运行中的类（42 项） |

开发期名称（MCP / Mojang）从不直接当作运行时名称使用。

## Hook 点

| 版本 | Hook | 运行时目标 | 位置 |
|---|---|---|---|
| 1.8.9 | tick | `ave.s()V`（runTick） | HEAD |
| 1.8.9 | key | `ave.Z()V`（dispatchKeypresses，在 runTick 的 `Keyboard.next()` 循环内） | HEAD，读取 `Keyboard.getEventKey/State` |
| 1.8.9 | render2d | `avo.a(F)V`（GuiIngame.renderGameOverlay） | 每个 return 前 |
| 1.8.9 | render3d | `bfk.a(IFJ)V`（EntityRenderer.renderWorldPass） | 每个 return 前 |
| 1.21.11 | tick | `gfj.x()V`（Minecraft.tick） | HEAD |
| 1.21.11 | key | `gfi.a(JILgzb;)V`（KeyboardHandler.keyPress） | HEAD，传递 action 与 KeyEvent |
| 1.21.11 | render2d | `giq.a(Lgir;Lgez;)V`（Gui.render） | 每个 return 前，传递 GuiGraphics |
| 1.21.11 | render3d | `hob.b(Lgez;)V`（GameRenderer.renderLevel） | 每个 return 前 |

插入的代码只调用静态桥方法、不新增字段/方法、不改继承关系、不改类文件版本，符合 retransform 限制。

## ClickGUI 实现

| 版本 | 方式 |
|---|---|
| 1.8.9 | ASM 生成 `GuiScreen`（`axu`）子类（class version 50，无需 frame 计算），覆盖 drawScreen / mouseClicked / mouseReleased / mouseClickMove / keyTyped / onGuiClosed / doesGuiPauseGame；绘制用 `Gui.drawRect` + `FontRenderer`，坐标为 ScaledResolution |
| 1.21.11 | ASM 生成 `Screen`（`gsb`）子类（class version 52，手写 stack map frame），覆盖 render / renderBackground（禁用模糊）/ mouseClicked(MouseButtonEvent,boolean) / mouseReleased / mouseDragged / keyPressed(KeyEvent) / removed / isPauseScreen；绘制用 `GuiGraphics.fill` + `drawString` |

## Java / Attach

| 组合 | 结果 |
|---|---|
| Injector JDK 21 → 目标 Java 8 | ✅ 实测可加载。JDK 9+ 的 attach 客户端会把 Java 8 返回的 `"0"` 误报为 `AgentLoadException: Failed to load agent library: 0`；已识别该情况并交给握手判定 |
| Injector JDK 21 → 目标 Java 21 | ✅ 实测可加载；目标 JVM 打印 JEP 451 动态加载警告（属预期） |
| 目标使用 `-XX:-EnableDynamicAgentLoading` | 会被拒绝，Injector 明确报错，不做绕过 |
| Injector 运行在 JRE（无 jdk.attach） | 启动时检测并报错 |

## Loader

0.4.0 起支持 OptiFine 与 Forge（真实游戏验证见 injection-report.md）：

| 环境 | 运行时类名 | 识别依据 | 名字表 |
|---|---|---|---|
| 原版 / OptiFine（LaunchWrapper） | 混淆名（`ave`、`gfj`） | 混淆主类的静态 getter；1.21.11 读 version.json，1.8.9 看 JAR 路径 | 内置表 |
| Forge 1.8.9（含 OptiFine 作为 Mod） | MCP 类名 + SRG 成员名 | `net.minecraft.client.Minecraft.func_71410_x()`；`ForgeVersion.mcVersion` | `1.8.9-srg.tsv`（由 MCP joined.srg 生成） |
| Forge / NeoForge 1.21.11 | Mojang 官方名 | `Minecraft.getInstance()`；`SharedConstants.getCurrentVersion()` | `1.21.11-mojang.tsv`（由 client_mappings.txt 生成） |
| Fabric / Quilt | intermediary | 加载器标记类 | 不支持，VERSION_DETECTED 失败 |

注意：Forge 1.21.11 的类路径上还有一份没启动的原版 Minecraft 类（应用类加载器），检测优先选命名模块 / 非系统类加载器里的那份。注入器端的 RuntimeDetector 也放行 Forge / NeoForge / OptiFine（`--fml.mcVersion`、`neoforge-21.11.x` 版本号会被识别）。

2026-12-24：Forge 1.21.11 61.0.8 + OptiFine HD U J9（OptiFine 放 mods）实测通过，运行时名仍是 Mojang 名，render2d 落在 `net/minecraft/client/gui/Gui`；OptiFine 官网标注 J9 对应 Forge 61.0.8（不是 0.4.0 首测的 61.2.5）。
