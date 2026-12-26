# MV-0 原版选项对照

[调研记录](mv-0.md) · [1.21.5 规则依据](import-rules.md#原版字段) · [白名单](../common/src/main/java/org/profilehub/parser/OptionsCategory.java)

2026-12-26，以四份独立原版演示实例对比。每次以空目录启动，不安装加载器或模组。独立观察程序使用官方映射找到客户端，在渲染线程、初始画面已就绪且遮罩消失后，调用原版 `Options.save()`，留存第一次主动保存。只调用 `autoJump().set(true)`，保存两次并分别留存。未向选项文件注入任何预期键。这里的首次指程序主动采集的第一份，游戏初始化也可能自行落盘。

四次进程退出码均为 0。逐行只在首个冒号处分割，检查无重键，对比所有键值，四版均只改变 `autoJump:false` → `autoJump:true`。后两次文件各自逐字节相等。下表为整文件 SHA-256 前 12 位，便于区分样本。原文件留在隔离测试环境，不能把这些摘要当成其他机器的固定期望值。

| 版本 | 总键数 | 命中 71 键 | 首次 | 修改后及再次保存 |
| --- | ---: | ---: | --- | --- |
| 1.21.1 | 140 | 71 | `d1c2b39b31e9` | `ae6a450e48f8` |
| 1.21.5 | 143 | 71 | `715c29bbcc2b` | `a4bef1316ae4` |
| 1.21.11 | 185 | 70 | `7345d2c0102f` | `04b1a64356e3` |
| 26.3 | 194 | 68 | `ad612b65c914` | `a351f9f34fda` |

## 复测步骤

1. 按[依赖表](mv-0.md#27-组依赖核对)选用各版原版客户端和 JDK。每次使用新的游戏目录、HOME 和 JVM 主目录，不复制启动器资料。1.21.x 根据对应版本的官方 `client_mappings` 解析类与成员，26.3 直接用官方名称。观察程序用独立包名，从自己的主类调用原版 `net.minecraft.client.main.Main.main`，启动演示客户端。1.21.5 首轮在默认包触发类签名冲突，移到独立包并修正其他两版启动参数里旧的主类名后复测。未修改原版 JAR 或跳过签名验证。
2. 通过 `Minecraft.getInstance().execute` 在渲染线程读取选项。1.21.x 等待 `screen != null` 且 `getOverlay() == null`，26.3 查 `gui.screen()` 与 `gui.overlay()`。对照 `OptionInstance.get()` 和 `values()`。依次调用上述三次保存，每次完成立即复制本实例的 `options.txt` 到新文件，最后调用 `stop()`。
3. 使用 `sha256sum first.txt changed.txt again.txt` 和 `cmp changed.txt again.txt` 核对。同版本首两份按键比较后只允许自动跳跃变化。跨版本按 [OptionsCategory](../common/src/main/java/org/profilehub/parser/OptionsCategory.java) 的键名取交集并单列缺失项，不能用另一版本的默认值补齐。

## 读表与限制

- 下列各版本列为首次保存实值，保留编码和引号。破折号表示样本缺键。只展示白名单及下文关注的差异。七分类 JSON 中的原版选项仍以字符串保存。
- 类型和范围列沿用 **1.21.5 的保守筛选条件**，含义列用于对照。新版本仅记录下述实读范围，其余上下界、跨版本等价和实际效果均待 MV-2 验证。单点值相同不能证明值域或语义相同。
- 通过运行时 `OptionInstance.get()`、`values()` 和选项名称核对，四版均为视距 2–32、模拟距离 5–32、视野 30–110 度（70 度存 0.0）、生物群系混合 0–7、纹理层级 0–4。窗口和硬件能力须在目标端重新取值。区块优先级默认由 NONE 变为 PLAYER_AFFECTED，视距由 12 变为 16，均以本环境为限。
- 1.21.11 与 26.3 首次保存均出现 `graphicsPreset:"fancy"`，运行时枚举 FAST、FANCY、FABULOUS、CUSTOM，另有 `cloudRange:64`（2–128）、`soundCategory_ui:1.0` 等。26.3 还有 `preferredGraphicsBackend`。不将这些键加入白名单，不推断旧来源版本。新版缺失项、图形预设及语义待核对项保持本地，尤其不能用旧全量入口补键。

## 逐键采样

| 键 | 1.21.5 类型和限制 | 1.21.1 | 1.21.5 | 1.21.11 | 26.3 | 含义及待查项 |
| --- | --- | --- | --- | --- | --- | --- |
| `lang` | 当前客户端可用的语言标识 | `en_us` | `en_us` | `en_us` | `en_us` | 界面语言，须查目标语言表 |
| `fov` | 数值 −1–1 | `0.0` | `0.0` | `0.0` | `0.0` | 存储值为（角度 − 70）/ 40，不能直接写入角度 |
| `fovEffectScale` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 视野变化幅度 |
| `gamma` | 数值 0–1 | `0.5` | `0.5` | `0.5` | `0.5` | 亮度，跳过扩展模组的越界值 |
| `renderDistance` | 整数 2 至目标上限 | `12` | `12` | `16` | `16` | 原版上限可能为 16 或 32，保留整合包性能设置 |
| `simulationDistance` | 整数 5 至目标上限 | `12` | `12` | `12` | `12` | 受目标环境和运算负载影响 |
| `entityDistanceScaling` | 数值 0.5–5 | `1.0` | `1.0` | `1.0` | `1.0` | 实体渲染开销 |
| `graphicsMode` | 枚举整数 0–2 | `1` | `1` | — | — | 图形模式。新预设有 CUSTOM，禁止按序号换算 |
| `ao` | 布尔 | `true` | `true` | `true` | `true` | 平滑光照，拒绝旧数字编码 |
| `particles` | 枚举整数 0–2 | `0` | `0` | `0` | `0` | 粒子量 |
| `maxFps` | 整数 10–260，步长 10 | `120` | `120` | `120` | `120` | 帧率上限，需核对新版滑块步长及无限制档 |
| `enableVsync` | 布尔 | `true` | `true` | `true` | `true` | 依赖显示器刷新设置 |
| `fullscreen` | 布尔 | `false` | `false` | `false` | `false` | 全屏。26.3 另有独占全屏开关 |
| `guiScale` | 非负整数 | `0` | `0` | `0` | `0` | 界面缩放，0 为自动。新版调试界面另有缩放 |
| `entityShadows` | 布尔 | `true` | `true` | `true` | `true` | 实体阴影 |
| `renderClouds` | JSON 字符串枚举 | `"true"` | `"true"` | `"true"` | `"true"` | 云。三档为 OFF、FAST、FANCY，保留 JSON 引号 |
| `forceUnicodeFont` | 布尔 | `false` | `false` | `false` | `false` | 字体和可用缩放可能改变 |
| `bobView` | 布尔 | `true` | `true` | `true` | `true` | 行走视角晃动 |
| `biomeBlendRadius` | 整数 0–7 | `2` | `2` | `2` | `2` | 生物群系混合半径 |
| `mipmapLevels` | 整数 0–4 | `4` | `4` | `4` | `4` | 纹理和显存开销 |
| `screenEffectScale` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 屏幕扭曲强度 |
| `darknessEffectScale` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 黑暗效果强度 |
| `darkMojangStudiosBackground` | 布尔 | `false` | `false` | `false` | `false` | 深色加载画面 |
| `hideLightningFlashes` | 布尔 | `false` | `false` | `false` | `false` | 隐藏闪光。新版文案覆盖天空闪光，实际效果待复测 |
| `prioritizeChunkUpdates` | 枚举整数 0–2 | `0` | `0` | `1` | `1` | 区块构建优先级，0 NONE、1 PLAYER_AFFECTED、2 NEARBY |
| `showAutosaveIndicator` | 布尔 | `true` | `true` | `true` | `true` | 自动保存提示 |
| `soundDevice` | JSON 字符串或旧裸值 | `""` | `""` | `""` | `""` | 音频输出设备，空串代表默认值。未测实体硬件 |
| `soundCategory_master` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 主音量，预览显示百分比 |
| `soundCategory_music` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 音乐音量 |
| `soundCategory_record` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 唱片和音符盒 |
| `soundCategory_weather` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 天气 |
| `soundCategory_block` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 方块 |
| `soundCategory_hostile` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 敌对生物 |
| `soundCategory_neutral` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 友好生物 |
| `soundCategory_player` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 玩家 |
| `soundCategory_ambient` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 环境音效 |
| `soundCategory_voice` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 语音 |
| `showSubtitles` | 布尔 | `false` | `false` | `false` | `false` | 声音字幕。新版显示 Closed Captions |
| `directionalAudio` | 布尔 | `false` | `false` | `false` | `false` | 定向音频，需硬件验证 |
| `narrator` | 枚举整数 0–3 | `0` | `0` | `0` | `0` | 检查朗读能力，避免意外开关 |
| `autoJump` | 布尔 | `false` | `false` | `false` | `false` | 自动跳跃。四版均实改为 true 并重复保存 |
| `autoSuggestions` | 布尔 | `true` | `true` | `true` | `true` | 聊天自动建议 |
| `chatColors` | 布尔 | `true` | `true` | `true` | `true` | 聊天颜色 |
| `chatLinks` | 布尔 | `true` | `true` | `true` | `true` | 保留本地链接策略 |
| `chatLinksPrompt` | 布尔 | `true` | `true` | `true` | `true` | 打开链接前询问 |
| `chatVisibility` | 枚举整数 0–2 | `0` | `0` | `0` | `0` | 聊天可见性 |
| `chatOpacity` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 使用存储值，区分界面百分比 |
| `chatLineSpacing` | 数值 0–1 | `0.0` | `0.0` | `0.0` | `0.0` | 与字体和窗口相关 |
| `chatHeightFocused` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 聚焦聊天高度 |
| `chatHeightUnfocused` | 数值 0–1 | `0.4375` | `0.4375` | `0.4375` | `0.4375` | 非聚焦聊天高度 |
| `chatScale` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 聊天缩放 |
| `chatWidth` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 聊天宽度 |
| `chatDelay` | 数值 0–6 | `0.0` | `0.0` | `0.0` | `0.0` | 消息延迟，单位秒 |
| `textBackgroundOpacity` | 数值 0–1 | `0.5` | `0.5` | `0.5` | `0.5` | 文字背景可读性 |
| `backgroundForChatOnly` | 布尔 | `true` | `true` | `true` | `true` | 背景的适用范围 |
| `hideServerAddress` | 布尔 | `false` | `false` | `false` | `false` | 只涉及显示偏好，实际服务器信息禁止导入 |
| `reducedDebugInfo` | 布尔 | `false` | `false` | `false` | `false` | 调试信息可见性 |
| `mouseSensitivity` | 数值 0–1 | `0.5` | `0.5` | `0.5` | `0.5` | 鼠标灵敏度，保留存储精度 |
| `mouseWheelSensitivity` | 数值 0.01–10 | `1.0` | `1.0` | `1.0` | `1.0` | 对数滑块，按设备验证 |
| `discrete_mouse_scroll` | 布尔 | `false` | `false` | `false` | `false` | 离散滚动 |
| `rawMouseInput` | 布尔 | `true` | `true` | `true` | — | 原始鼠标输入，26.3 样本缺键 |
| `invertYMouse` | 布尔 | `false` | `false` | `false` | `false` | 改变视角操作方向 |
| `touchscreen` | 布尔 | `false` | `false` | `false` | — | 触屏，26.3 样本缺键 |
| `toggleCrouch` | 布尔 | `false` | `false` | `false` | `false` | 蹲下切换模式，保留按键绑定 |
| `toggleSprint` | 布尔 | `false` | `false` | `false` | `false` | 疾跑切换模式，保留按键绑定 |
| `highContrast` | 布尔 | `false` | `false` | `false` | `false` | 高对比度。涉及资源包，继续禁用 |
| `glintSpeed` | 数值 0–1 | `0.5` | `0.5` | `0.5` | `0.5` | 附魔光效速度 |
| `glintStrength` | 数值 0–1 | `0.75` | `0.75` | `0.75` | `0.75` | 附魔光效强度 |
| `damageTiltStrength` | 数值 0–1 | `1.0` | `1.0` | `1.0` | `1.0` | 受伤视角倾斜 |
| `notificationDisplayTime` | 数值 0.5–10 | `1.0` | `1.0` | `1.0` | `1.0` | 通知显示时长倍率 |
| `operatorItemsTab` | 布尔 | `false` | `false` | `false` | `false` | 管理员物品栏标签页显示，非权限 |
