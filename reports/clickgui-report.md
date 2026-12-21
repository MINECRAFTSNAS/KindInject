# ClickGUI 0.2.0 报告 / ClickGUI Report

**结论**：新 ClickGUI 在**真实原版** Minecraft 1.8.9（Java 8）与 1.21.11（Java 21）中注入后运行，全部交互项实测通过。截图均来自真实游戏画面（`docs/screenshots/`），不是设计图。

测试环境：Debian 13 ARM64 沙箱，Xvfb 1280×800，Mesa llvmpipe（OpenGL 4.5，软件渲染）。1.8.9 使用社区编译的 linux-arm64 LWJGL2 本地库（Mojang 只提供 x86）。**尚未在 Windows 实测。** 测试方法见 `tools/realgame/README.md`。

## 1. 结构（共享逻辑 + 独立后端）

| 层 | 共享（`clickgui/`、`client-core/`） | 1.8.9（`version-adapter/minecraft-1.8.9`） | 1.21.11（`version-adapter/minecraft-1.21.11`） |
|---|---|---|---|
| 模型 | `Category`（名称/描述/图标）、`Module`（图标、Demo 标记、键位）、`Setting` 及子类 | — | — |
| GUI | `ClickGUI`（布局、绘制、命中区域、滚动、拖动、设置编辑器）、`ClickGUIManager` | — | — |
| 绘制 | `Canvas`（透明度、软件裁剪、圆角、渐变、描边、阴影、发光、像素图标）、`Icons` | `Minecraft189Renderer`：`Gui.drawRect` / `drawGradientRect`、`FontRenderer`、`GlStateManager` 矩阵栈，保存/恢复 blend 与颜色 | `Minecraft12111Renderer`：`GuiGraphics.fill` / `fillGradient` / `drawString`、`pose()`（Matrix3x2fStack）、`nextStratum()` |
| 输入 | 统一 GLFW 键码 `Keys` | `GuiScreen` 子类（ASM 生成）：`mouseClicked/Released/ClickMove`、`keyTyped`、`handleMouseInput`（滚轮）；LWJGL2→GLFW 键码表 | `Screen` 子类（ASM 生成）：`MouseButtonEvent`、`KeyEvent`、`mouseScrolled`、`charTyped(CharacterEvent)` |
| 主题/动画 | `Theme`（规格色值）、`Tween`（按真实帧时间） | — | — |
| 配置 | `ConfigManager` + `Json`（无第三方库） | — | — |
| 通知 | `Toasts` | — | — |

模块仍由原有 `ModuleManager` 注册与管理，GUI 每帧读取它，没有第二套模块系统。Injector 与 Attach 逻辑未修改。

## 2. 实现内容对照

| 要求 | 实现 |
|---|---|
| 尺寸 | 屏幕 78% × 65%，限制 760–1100 × 480–720 **真实像素**（按 GUI Scale 换算）；窗口过小时以可用最小尺寸为准；拖动右下角可调整大小 |
| Sidebar | 品牌图标 + CLIENT + 版本；五分类（矢量像素图标、悬停、选中渐变 + 左侧指示条 + 发光，选中块滑动）；窄窗口自动变为纯图标侧栏 |
| Center | 分类横幅（大图标、放大标题、一句话描述、蓝紫渐变 + 装饰环、模块数）；模块卡片（图标、名称、描述、开关、齿轮），可滚动，平滑滚动 + 滚动条 |
| Right | Module Info（Name / Status / Category / Description / Keybind，可直接改键位）；无选择时 Client Information（Client Version / Minecraft Version / Injection Status / Loaded Modules / GUI Key）；Config 卡片 Save / Load / Reset 直接调用 ConfigManager |
| 设置面板 | Boolean、Slider、Integer Input、Decimal Input（含 ± 步进、越界自动夹紧并提示）、Dropdown、Mode Selector、Color Picker（HSV + 透明度）、Keybind Selector；面板可滚动；Reset 恢复默认；无设置的模块不显示齿轮 |
| 动画 | Hover 120ms、Toggle 160ms、Category 180ms、Open 220ms（淡入 + 0.95→1 缩放）、Close 180ms（淡出后才移除 Screen）、设置面板 180ms 滑入 |
| 输入 | 右 Shift 开关（可改键）；ESC 逐层返回（输入框 → 下拉/取色 → 设置面板 → 关闭）；左键选择；右键打开设置；滚轮；拖动顶部移动；点击窗口内不穿透；模块快捷键在世界中切换模块；200ms 防抖；其他界面（聊天/背包/暂停）打开时不抢占 |
| 配置 | `kindinject/config/default.json` 与 `custom/*.json`；保存模块开关、设置、键位、主题、GUI 位置与尺寸、最后分类、GUI 键；原子写入 + `.bak`；损坏文件改名为 `.corrupt-时间` 并用备份恢复；从不抛到游戏；首次运行自动导入 0.1.0 的 `modules.properties` |
| 通知 | 右下角 Toast（状态图标、标题、描述、滑入、2.6s 自动消失、最多 3 条），自动避开快捷栏；GUI 打开/关闭、配置保存/读取/重置时显示 |
| Demo | 每个分类的 Demo Module + Other 分类 “Settings Showcase”（每种控件一个），均无游戏效果并在信息栏标明 Demo；没有实现任何作弊功能 |

## 3. 真实游戏中发现并修复的问题

1. **1.21.11 注入失败（VerifyError）**：0.1.0 的 HUD Hook 在 `Gui.render` 的返回处 `ALOAD 1`，而 javac 生成的栈映射帧在那里已不含该局部变量。ASM 的数据流分析器会重新计算帧，所以单元测试没发现。修复：方法开头保存 GuiGraphics（`render2d.capture`），结尾 Hook 不读局部变量；`InsertCallHook` 现在拒绝任何读局部变量的 TAIL 代码；新增用 **JVM 自身校验器**加载转换后真实类的测试（`TestJars.jvmVerify`），并用当时的错误类做回归测试。
2. **退出时保存配置 `NoClassDefFoundError: Json`**：JVM 关闭钩子运行时才首次加载类。修复：创建 ConfigManager 时预加载。
3. 窄窗口/大 GUI Scale 下侧栏文字和信息栏挤压 → 图标侧栏、信息栏短标签与换行、信息栏可滚动。
4. 整数设置在 JSON 里写成 `8.0` → 整数写成 `8`。

## 4. 交互测试结果（真实游戏）

| 测试 | 1.8.9 | 1.21.11 |
|---|---|---|
| 注入后正常进入游戏、INJECTION SUCCESS | ✅ | ✅ |
| 右 Shift 打开 GUI（淡入 + Toast “ClickGUI opened successfully.”） | ✅ | ✅ |
| 切换五个分类 | ✅ | ✅ |
| 启用 / 禁用 Demo Module | ✅ | ✅ |
| 打开设置面板（齿轮 / 右键） | ✅ | ✅ |
| 滑块拖动、整数键盘输入、下拉框、模式选择、取色器、按键绑定 | ✅（滑块、输入、取色） | ✅（全部） |
| 滚动设置列表（鼠标滚轮） | ✅ | ✅ |
| 拖动调整 GUI 位置 | ✅ | ✅ |
| Save / Reset / Load Config（JSON 文件内容已核对） | ✅ Save | ✅ 全部 |
| ESC 逐层返回并关闭 | ✅ | ✅ |
| 关闭后游戏正常运行、HUD Toast | ✅ | ✅ |
| 暂停菜单打开时按右 Shift 不抢占 | ✅ | ✅ |
| 0.12s 间隔连按 10 次 / 1.2s 间隔反复开关 | ✅ 无重复触发 | ✅ |
| 不同窗口尺寸（1240×760、760×460）与 GUI Scale（2、3） | ✅ | ✅ |
| 窗口尺寸改变后的渲染状态 | ✅ | ✅ |
| 游戏/Agent 日志中的错误 | 0 | 0（修复 2 后） |

自动化：`./gradlew test` **45 个测试全部通过**（ClickGuiFlowTest 12 项覆盖六种分辨率 × GUI Scale、每种控件、键位、滚动、拖动、动画时序、Toast、配置保存/读取/重置/损坏恢复）。`tools/simulation` 两个版本均 INJECTION SUCCESS。

## 5. 截图（真实游戏）

| 1.21.11 | 1.8.9 |
|---|---|
| ![](../docs/screenshots/1.21.11-01-open-combat.png) | ![](../docs/screenshots/1.8.9-01-open-compact.png) |
| ![](../docs/screenshots/1.21.11-03-settings-panel.png) | ![](../docs/screenshots/1.8.9-02-settings-panel.png) |
| ![](../docs/screenshots/1.21.11-05-color-picker.png) | ![](../docs/screenshots/1.8.9-04-color-picker.png) |
| ![](../docs/screenshots/1.21.11-08-config-saved.png) | ![](../docs/screenshots/1.8.9-06-saved-closed-toasts.png) |

全部 23 张见 `docs/screenshots/`（文件名即测试步骤）。

## 6. 修改文件清单

新增：`clickgui/…/Canvas.java`、`Hit.java`、`Icons.java`、`Toasts.java`、`Tween.java`；`client-core/…/config/ConfigManager.java`、`config/Json.java`、`input/Keys.java`、`settings/ColorSetting.java`、`settings/KeybindSetting.java`；`modules/…/other/SettingsShowcaseModule.java`；`tools/simulation` 新桩类（`fyk`、`gyy`、`org/joml/Matrix3x2fStack`、`bfl`、`GL11`、`Mouse`）；`tools/realgame/`；`docs/screenshots/`；本报告。

删除（被新实现替代）：`clickgui/…/Animation.java`、`CategoryPanel.java`、`ModuleButton.java`、`SettingComponent.java`。

修改：`ClickGUI`、`ClickGUIManager`、`GuiRenderer`、`Theme`、`themes/dark.properties`；`Client`、`ClientContext`、`Category`、`Module`、`Setting`、`BooleanSetting`、`ModeSetting`、`NumberSetting`；`DemoModule`、`OtherModules`、`WatermarkModule`；`MinecraftAdapter`、`HookBridge`、`HookListener`、`InsertCallHook`；`AgentBootstrap`、`ClientHookListener`；两个版本的 `Adapter`、`ClickGUI`（生成的 Screen）、`Hooks`（仅 1.21.11）、`Input`（仅 1.8.9）、`Mappings`、`Renderer`；测试 `TestJars`、`ClickGuiFlowTest`、两个 `BytecodeTest`；`build.gradle`（0.2.0）；README、reports。

未修改：`injector/` 全部、`AgentMain`、`HandshakeManager`、`TransformerManager`、`ClassTransformer`。

## 7. 已知问题

见 [known-issues.md](known-issues.md) 第 12–16 项。
