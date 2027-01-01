# 智能导入字段与适配规则

[智能导入设计](smart-import.md) · [测试与验收](smart-import-testing.md) · [临时文档处理](README.md#合并后的文档处理)

**SI-1 只读规则**　[ProfileValidator](../common/src/main/java/org/profilehub/importer/ProfileValidator.java) 实现 Minecraft 1.21.5 的字段限制，[OptionsCategory](../common/src/main/java/org/profilehub/parser/OptionsCategory.java) 决定分类。独立的 [VanillaRulesTest](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java) 逐项核对 71 个键及推荐策略。SI-2 由 [ClientCapabilities](../common/src/main/java/org/profilehub/client/gui/ClientCapabilities.java) 在预览时采集环境，文件测试继续注入固定能力。SI-5 的模组规则见[下表](#模组适配候选)。

## 如何判断一项能否导入

1. **认键**　按来源分类与完整键名匹配，键名区分大小写。先检查重复键、跨分类冲突和目标中出现次数。目标已有且只出现一次才能写。无来源值的本地项原样保留。
2. **验值**　1.0 的原版值是字符串，表中类型指字符串内的存储值。先检查 JSON 原始类型，再解析内容。拒绝 `null`、容器、原生数字或布尔冒充字符串，以及换行、非法数字、越界或不认识的枚举。布尔仅接受 `true` 和 `false`。数值须有限，范围含端点，不自动截断到边界。
3. **看环境**　设备、可用语言、窗口缩放和视距上限等取决于当前客户端。需要动态校验时由外层传入已知能力，单测注入固定值。无法验证就跳过。旧配置缺来源版本时显示“未知”，逐项依据当前环境判断。
4. **比较**　两侧均有效才比较。数字按数值比较，`0.50` 和 `0.5` 相同。字符串按实际内容比较，枚举按有效标识比较。保留原始文本供显示和精确写回。相同项不重排、不重写。
5. **选项**　“推荐”仅在状态为 `CHANGED` 时默认选中。“手动”默认保留，仍须通过全部校验才允许选择。“全部选择”不得越过任何禁用条件。

例如 `{"video":{"lang":"zh_cn"}}` 分类错误，`{"audio":{"soundCategory_music":0.1}}` 缺少 1.0 外层字符串，`{"audio":{"soundCategory_music":"1.5"}}` 超出范围。三者均应解释具体原因。仅有无效项时不允许应用。

每种跳过原因应可区分，例如未知字段、受保护字段、分类不符、重复键、目标缺键、类型不符、值越界、环境信息不足、模组未安装、版本未验证、文件缺失或结构不匹配。损坏整个来源时按[文件级错误](smart-import.md#4-配置格式与读取)处理。

## MV-2 双版本规则

- 七分类仍不携带游戏版本。导出的 71 键和 68 键分别是 1.21.5 与 26.3 样本的读取结果，不能用键数猜测来源。26.3 导出排除残留的 `graphicsMode`、`rawMouseInput` 和 `touchscreen`。不把 `graphicsMode` 和 `graphicsPreset` 互转，不导入 `soundCategory_ui`、图形后端或独占全屏。
- 预览及最终确认从游戏重新读取运行版本、平台、模组和设备能力。MV-2 首批目标为精确的 1.21.5 与 26.3 及三个既有加载器。若 `options.txt` 存在 `version`，须唯一且分别为 4325、5023。数据版本不能替代运行版本。保留 1.21.5 的 71 键独立测试和 SI-5 模组组合。
- 26.3 试验包只为下表 **20 个键** 启用比较与选择。类型、范围和推荐策略沿用下文对应条目。来源和当前值都要合法。即使点「全部选择」，其他项也保持本地。字幕、天空闪光等含义待查，模组适配均未开放。字段规则通过测试不代表每项均做过客户端实测。

| 26.3 目标字段 | 策略和额外限制 |
| --- | --- |
| 十个旧音量键 `soundCategory_*`（见下表）、`autoJump`、`mouseSensitivity`、`chatOpacity`、`lang` | 推荐。音量、灵敏度与聊天不透明度为 0–1，语言须在可用列表中 |
| `gamma`、`maxFps`、`guiScale`、`soundDevice` | 手动。亮度 0–1，帧率 10–260 且步长为 10，非自动缩放和音频设备须可用 |
| `renderDistance`、`simulationDistance` | 手动。分别从 2、5 起，受目标上限限制。运行时与磁盘上唯一的图形预设均须为自定义，磁盘值为 `"custom"`。其他预设可能在启动时覆盖距离，保持预设本身不变 |

[逐键反例](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java) · [双向与恢复测试](../common/src/test/java/org/profilehub/importer/MultiVersionTest.java) · [代表实例记录](compatibility.md#mv-2-版本识别与配置规则)

## MV-3 早期目标

| 运行版本 | 可用加载器 | 数据版本 | 严格 JSON |
| --- | --- | --- | --- |
| 1.21 | Fabric | 3953 | 私有 Gson 2.11.0 |
| 1.21.1 | Fabric、Forge、NeoForge | 3955 | 私有 Gson 2.11.0 |
| 1.21.2 | Fabric | 4080 | 私有 Gson 2.11.0 |
| 1.21.3 | Fabric | 4082 | 私有 Gson 2.11.0 |
| 1.21.4 | Fabric、Forge、NeoForge | 4189 | 游戏自带 Gson 2.11.0 |

- 以实际运行版本及加载器的精确组合为准。存在磁盘 `version` 时只接受唯一且匹配的值。运行版本未知、预发布版、平台不符、数据版本冲突均不得据此生成可写差异。保持七分类来源版本未知。
- [五份原版样本](../common/src/test/resources/early)各含数据版本和 71 键。[逐键测试](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java)按下文 1.21.5 的分类、类型、范围和推荐规则逐版验证两侧的合法值及反例。目标须已有该键，能力未知继续跳过，`highContrast` 仍受保护。客户端实测项见 [MV-3 记录](mv-3.md)。
- 早期版本只开放原版选择性导入，隐藏旧版全量加载入口，保留底层拒绝。所有模组叶子均不可写。事务只在原运行版本和原实例恢复，旧清单可核对，缺版本禁止恢复。参见[目标与隔离测试](../common/src/test/java/org/profilehub/importer/EarlyVersionTest.java)。

## MV-4 较新目标

- 1.21.8 三端的选项数据版本为 4440，宿主 Gson 2.11.0。以[原版保存样本](../common/src/test/resources/recent/1.21.8.txt)的 71 键为基准，沿用 1.21.5 的逐键校验、能力限制和保护规则。新增的 `cloudRange`、`musicFrequency`、`showNowPlayingToast` 和按键 `key_key.quickActions` 均不导出、不导入。
- 1.21.11 三端的选项数据版本为 4671，宿主 Gson 2.13.2。[原版保存样本](../common/src/test/resources/recent/1.21.11.txt)对应 70 个导出键。旧版残留的 `graphicsMode` 不导出，不尝试转换成 `graphicsPreset`。`rawMouseInput`、`touchscreen` 仍可读，禁用写入。新出现的 `soundCategory_ui`、图形预设和云距离仍留在本地。
- 1.21.11 只开放上方 [MV-2 的 20 键](#mv-2-双版本规则)，对来源值与当前值分别验证类型、范围和本机能力。两种距离都必须满足磁盘唯一 `graphicsPreset:"custom"`、运行时预设为 `custom` 且未超出相应上限。确认时重新采集。缺失、重复、非法、内存与磁盘不符，均跳过距离。禁止为导入距离更改预设。
- 保持旧七分类，来源版本未知。磁盘版本冲突或重复、运行平台或版本未经验证时拒绝写入。禁用旧版全量加载和模组写入，即使模组 ID、完整版本和 JSON 叶子与 1.21.5 白名单一致。参见[隔离测试](../common/src/test/java/org/profilehub/importer/RecentVersionTest.java)。

## MV-5 26.3 目标

- Fabric、Forge、NeoForge 的原版保存数据版本均为 5023，宿主 Gson 2.14.0。以[实测样本](../common/src/test/resources/recent/26.3.txt)的 68 个导出键逐项核对。与 1.21.11 相比少了 `rawMouseInput`、`touchscreen`。即使旧文件残留这些字段，也不随新配置导出。旧七分类不携带游戏版本。
- 选择性导入仍限于 [MV-2 的 20 键](#mv-2-双版本规则)。保持对两种距离的双重预设检查和上限检查，不迁移预设。保留实例按键、资源包、`graphicsMode`、`soundCategory_ui`、`preferredGraphicsBackend`、`exclusiveFullscreen` 和模组文件。没有旧版全量加载入口。参见[三端实测](mv-5.md)和[不扩展写入范围的测试](../common/src/test/java/org/profilehub/importer/RecentVersionTest.java)。
- 删除共享配置与导入分开确认。只传递预览时取得的来源摘要。无法读取摘要时禁用删除，同名内容已变化时保留文件，返回列表重新预览后才能按新内容确认。可读但损坏的配置不能应用。

## MV-6 目标规则

[26.1.2 样本](../common/src/test/resources/modern/26.1.2.txt)的数据版本为 4790，识别 70 键。[26.2 样本](../common/src/test/resources/modern/26.2.txt)为 4903，识别 69 键。两版均不导出残留的 `graphicsMode`。26.2 还排除 `touchscreen`，保留 `rawMouseInput`。26.3 继续排除这三项。读取历史七分类文件不改动原始值，也不推断来源。

两版只允许 [已核验的 20 键](#mv-2-双版本规则)，沿用相同的选择、能力及值域限制。导入距离前，内存与磁盘都须为自定义预设，且磁盘只出现一次合法的 `graphicsPreset:"custom"`。不补键，不修改预设，不写入模组文件。版本号以客户端报告为准，实例数据版本冲突、重复或异常时拒绝。撤销要求版本相同且已知，冲突覆盖不能绕过版本检查。

删除沿用 [MV-5 的独立确认](#mv-5-263-目标)。同名内容替换后，原预览再次发起删除仍需被拒绝。返回列表重新预览后才可确认新文件。

## SI-1 实现边界

- `ImportEnvironment` 在 SI-1 的目标游戏版本为 `1.21.5`。两个距离上限分别传入，0 表示未知，原版最高 32。平台名用 `fabric`、`forge`、`neoforge`，模组集合使用实际安装 ID。
- `availableValues` 使用原键名和可用值集合。提供 `lang`、解码后的 `soundDevice`、`graphicsMode`、`narrator`、非零 `guiScale` 档位以及 `directionalAudio`、`rawMouseInput`、`touchscreen` 的可用布尔值。缺少集合为 `UNKNOWN_CAPABILITY`，值不在集合为 `UNAVAILABLE`。默认设备可用时明确加入空串。两侧都须通过，不能用配置自身推断环境能力。
- SI-2 从客户端查询语言表、实际的视距与模拟距离范围、窗口支持的缩放、显卡警告、朗读者和原始鼠标输入。仅当枚举到音频设备时加入默认设备。触屏与定向音频的设置值无法证明硬件支持，保留未知。打开预览不切换设备，不修改原版选项。SI-3 在最终确认时重新采集，能力变化则作废原计划。
- 对 Loom 的 1.21.5 Mojang 映射合并包执行 `javap -p -c -v -classpath <jar> net.minecraft.client.Options`。查找 `options.accessibility.high_contrast` 对应回调，可见对 `high_contrast` 调用 `PackRepository.addPack`、`removePack` 及 `updateResourcePacks`，因此按资源包保护规则禁用。查找 `options.framerateLimit` 可见滑块范围 1–26 和乘除 10 的转换，故只接受 10 的倍数。
- JSON 分类内部的嵌套深度限制为 64，避免递归解析和复制过深。某个模组目标超限只禁用该模组。模组未安装时不读取残留文件。结构与类型相符仍须通过版本、路径及值域校验，缺少可信版本时为 `UNVERIFIED_VERSION`。

## 原版字段

四个分类沿用旧键的归属。例如 `showSubtitles` 在 `audio`，`mouseSensitivity` 在 `accessibility`。以下范围用于保守筛选，通过范围检查后仍须符合目标版本的编码规则。

### video · 25 项

| 键 | 存储类型与限制 | 默认 | 复核重点 |
| --- | --- | --- | --- |
| `fov` | 数值 −1–1 | 手动 | 存储值为（角度 − 70）/ 40，不能直接写入角度 |
| `fovEffectScale` | 数值 0–1 | 手动 | 视野变化幅度 |
| `gamma` | 数值 0–1 | 手动 | 亮度，跳过扩展模组的越界值 |
| `renderDistance` | 整数 2 至目标上限 | 手动 | 原版上限可能为 16 或 32，保留整合包性能设置 |
| `simulationDistance` | 整数 5 至目标上限 | 手动 | 受目标环境和运算负载影响 |
| `entityDistanceScaling` | 数值 0.5–5 | 手动 | 实体渲染开销 |
| `graphicsMode` | 枚举整数 0–2 | 手动 | 还需确认本机支持对应图形模式 |
| `ao` | 布尔 | 手动 | 环境光遮蔽，拒绝旧版数字形式 |
| `particles` | 枚举整数 0–2 | 手动 | 粒子渲染负载 |
| `maxFps` | 整数 10–260，步长 10 | 手动 | 保留设备限制 |
| `enableVsync` | 布尔 | 手动 | 依赖显示器刷新设置 |
| `fullscreen` | 布尔 | 手动 | 影响窗口模式 |
| `guiScale` | 非负整数 | 手动 | 0 为自动，其他值检查当前窗口可用档位 |
| `entityShadows` | 布尔 | 手动 | 实体阴影开销 |
| `renderClouds` | JSON 字符串枚举 | 手动 | 核对带引号的 `"false"`、`"fast"`、`"true"`，旧布尔编码单独验证 |
| `forceUnicodeFont` | 布尔 | 手动 | 字体和可用缩放可能改变 |
| `bobView` | 布尔 | 手动 | 视角摇晃 |
| `biomeBlendRadius` | 整数 0–7 | 手动 | 使用半径，避免误用界面展示的直径 |
| `mipmapLevels` | 整数 0–4 | 手动 | 纹理和显存开销 |
| `screenEffectScale` | 数值 0–1 | 手动 | 屏幕扭曲强度 |
| `darknessEffectScale` | 数值 0–1 | 手动 | 黑暗效果强度 |
| `darkMojangStudiosBackground` | 布尔 | 手动 | 加载画面偏好 |
| `hideLightningFlashes` | 布尔 | 手动 | 避免自动恢复闪光 |
| `prioritizeChunkUpdates` | 枚举整数 0–2 | 手动 | 区块更新策略与性能 |
| `showAutosaveIndicator` | 布尔 | 手动 | 保留整合包提示设置 |

### audio · 13 项

| 键 | 存储类型与限制 | 默认 | 复核重点 |
| --- | --- | --- | --- |
| `soundDevice` | JSON 字符串或旧裸值 | 手动 | 校验设备是否可用，见下文 |
| `soundCategory_master` | 数值 0–1 | 推荐 | 主音量，预览显示百分比 |
| `soundCategory_music` | 数值 0–1 | 推荐 | 音乐音量 |
| `soundCategory_record` | 数值 0–1 | 推荐 | 唱片和音符盒 |
| `soundCategory_weather` | 数值 0–1 | 推荐 | 天气 |
| `soundCategory_block` | 数值 0–1 | 推荐 | 方块 |
| `soundCategory_hostile` | 数值 0–1 | 推荐 | 敌对生物 |
| `soundCategory_neutral` | 数值 0–1 | 推荐 | 友好生物 |
| `soundCategory_player` | 数值 0–1 | 推荐 | 玩家 |
| `soundCategory_ambient` | 数值 0–1 | 推荐 | 环境音效 |
| `soundCategory_voice` | 数值 0–1 | 推荐 | 语音 |
| `showSubtitles` | 布尔 | 推荐 | 字幕偏好 |
| `directionalAudio` | 布尔 | 手动 | 与本机音频能力相关 |

`soundDevice` 先解读一层设备名编码。旧样例中的裸值 `扬声器: USB` 与 `options.txt` 中的 `soundDevice:"扬声器: USB"` 应按同一设备比较。写回只编码一次，保留冒号、空格和中文。空设备名按目标默认设备规则判断。缺少设备清单或设备不存在时禁用。P6 空音频驱动的读写测试无法证明实体设备可用。

### language · 1 项

| 键 | 存储类型与限制 | 默认 | 复核重点 |
| --- | --- | --- | --- |
| `lang` | 当前客户端可用的语言标识 | 推荐 | 例如 `en_us`、`zh_cn`。缺少对应语言时跳过，不切换资源包 |

### accessibility · 32 项

| 键 | 存储类型与限制 | 默认 | 复核重点 |
| --- | --- | --- | --- |
| `narrator` | 枚举整数 0–3 | 手动 | 检查朗读能力，避免意外开关 |
| `autoJump` | 布尔 | 推荐 | 自动跳跃习惯 |
| `autoSuggestions` | 布尔 | 手动 | 聊天自动建议 |
| `chatColors` | 布尔 | 手动 | 聊天颜色 |
| `chatLinks` | 布尔 | 手动 | 保留本地链接策略 |
| `chatLinksPrompt` | 布尔 | 手动 | 避免自动关闭链接确认 |
| `chatVisibility` | 枚举整数 0–2 | 手动 | 避免意外隐藏聊天 |
| `chatOpacity` | 数值 0–1 | 推荐 | 使用存储值，区分界面百分比 |
| `chatLineSpacing` | 数值 0–1 | 手动 | 与字体和窗口相关 |
| `chatHeightFocused` | 数值 0–1 | 手动 | 聚焦聊天高度 |
| `chatHeightUnfocused` | 数值 0–1 | 手动 | 非聚焦聊天高度 |
| `chatScale` | 数值 0–1 | 手动 | 聊天缩放 |
| `chatWidth` | 数值 0–1 | 手动 | 聊天宽度 |
| `chatDelay` | 数值 0–6 | 手动 | 消息延迟，单位秒 |
| `textBackgroundOpacity` | 数值 0–1 | 手动 | 文字背景可读性 |
| `backgroundForChatOnly` | 布尔 | 手动 | 背景的适用范围 |
| `hideServerAddress` | 布尔 | 手动 | 只涉及显示偏好，实际服务器信息禁止导入 |
| `reducedDebugInfo` | 布尔 | 手动 | 调试信息可见性 |
| `mouseSensitivity` | 数值 0–1 | 推荐 | 鼠标灵敏度，保留存储精度 |
| `mouseWheelSensitivity` | 数值 0.01–10 | 手动 | 对数滑块，按设备验证 |
| `discrete_mouse_scroll` | 布尔 | 手动 | 保留原键中的下划线 |
| `rawMouseInput` | 布尔 | 手动 | 依赖系统与输入设备 |
| `invertYMouse` | 布尔 | 手动 | 改变视角操作方向 |
| `touchscreen` | 布尔 | 手动 | 依赖输入设备 |
| `toggleCrouch` | 布尔 | 手动 | 蹲下切换模式，保留按键绑定 |
| `toggleSprint` | 布尔 | 手动 | 疾跑切换模式，保留按键绑定 |
| `highContrast` | 布尔 | 禁用 | 1.21.5 会连带改变资源包选择 |
| `glintSpeed` | 数值 0–1 | 手动 | 附魔光效速度 |
| `glintStrength` | 数值 0–1 | 手动 | 附魔光效强度 |
| `damageTiltStrength` | 数值 0–1 | 手动 | 受伤视角倾斜 |
| `notificationDisplayTime` | 数值 0.5–10 | 手动 | 通知显示时长倍率 |
| `operatorItemsTab` | 布尔 | 手动 | 仅涉及界面显示，不迁移权限 |

**始终保留本地值**　白名单外的键一律不可选，尤其是 `key_*`、`resourcePacks`、`incompatibleResourcePacks`、`lastServer` 和版本标识。即使这些字段混在合法分类中或玩家点击「全部选择」，也不能写入。实例的 `config/profilehub_init`、其他模组配置和共享库均不在目标集合内。

## 模组适配候选

[SI-5 实测](compatibility.md#si-5-可选模组适配)使用 Minecraft 1.21.5。[ModAdapter](../common/src/main/java/org/profilehub/importer/ModAdapter.java) 仅允许下列五种组合。每项默认保留本地值，只有两侧值均合法且不同才可手动勾选。[1.0 样例](../common/src/test/resources/profile-1.0.json) 没有版本元数据，来源版本仍显示未知，禁止根据文件猜测目标安装状态。

| 分类和实例文件 | 已验证平台与实际 ID | 加载器返回的完整版本 | 唯一开放的叶子及原生 JSON 类型 |
| --- | --- | --- | --- |
| `sodium` · `config/sodium-options.json` | Fabric、NeoForge 均为 `sodium` | `0.6.13+mc1.21.5` | `performance.chunk_builder_threads` · 整数，0 为自动，最大为客户端 JVM 的 `Runtime.availableProcessors()` |
| `sodium_extra` · `config/sodium-extra-options.json` | Fabric 查询 `sodium-extra`，NeoForge 查询 `sodium_extra` | `0.6.3+mc1.21.5`，同时要求上行 Sodium 已安装且版本匹配 | `animation_settings.water` · 布尔 `true` 或 `false` |
| `modmenu` · `config/modmenu.json` | 仅 Fabric 的 `modmenu` | `14.0.2` | `compact_list` · 布尔 `true` 或 `false` |

- 两端分别用 `javap -p -c` 检查 `net.caffeinemc.mods.sodium.client.gui.SodiumGameOptionPages` 中的线程滑块、绑定及默认值。最小 0，步长 1，最大为当前 JVM 可用处理器数。本次实机上限 2。未知上限、负数、越界、浮点、指数或字符串均不放行。布尔不接受数字和字符串。
- 精确比较版本，不能省略构建后缀。Forge 三项及 NeoForge 的 Mod Menu 在该版本候选中没有对应构建，保持禁用。其他版本或 ID、质量枚举、其他动画、`hidden_mods`、更新检查等均未开放。
- 只按完整路径段定位唯一的现有标量。带点的单个键不等于嵌套路径。缺文件、损坏 JSON、根或父节点类型异常、重复父节点或叶子、缺字段、数组和类型冲突分别跳过。未安装时不读取残留文件。其他独立分类仍可比较。
- 来源和目标先严格解析。写入只替换目标叶子的字面量，不序列化整棵树。保留相邻值、数组、精度、转义、空白和目标独有字段，不补建文件、父节点或叶子。应用和撤销均需确认，见[写入与恢复](smart-import.md#11-安全写入与失败回滚)。
