# 智能导入字段与适配规则

[智能导入设计](smart-import.md) · [测试与验收](smart-import-testing.md) · [临时文档处理](README.md#合并后的文档处理)

**SI-1 只读规则**　[ProfileValidator](../common/src/main/java/org/profilehub/importer/ProfileValidator.java) 实现 Minecraft 1.21.5 的字段限制，[OptionsCategory](../common/src/main/java/org/profilehub/parser/OptionsCategory.java) 决定分类。独立的 [VanillaRulesTest](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java) 逐项核对 71 个键及推荐策略。SI-2 由 [ClientCapabilities](../common/src/main/java/org/profilehub/client/gui/ClientCapabilities.java) 在预览时采集环境，文件测试继续注入固定能力。模组适配候选仍待验证。

## 如何判断一项能否导入

1. **认键**　按来源分类与完整键名匹配，键名区分大小写。先检查重复键、跨分类冲突和目标中出现次数。目标已有且只出现一次才能写。无来源值的本地项原样保留。
2. **验值**　1.0 的原版值是字符串，表中类型指字符串内的存储值。先检查 JSON 原始类型，再解析内容。拒绝 `null`、容器、原生数字或布尔冒充字符串，以及换行、非法数字、越界或不认识的枚举。布尔仅接受 `true` 和 `false`。数值须有限，范围含端点，不自动截断到边界。
3. **看环境**　设备、可用语言、窗口缩放和视距上限等取决于当前客户端。需要动态校验时由外层传入已知能力，单测注入固定值。无法验证就跳过。旧配置缺来源版本时显示“未知”，逐项依据当前环境判断。
4. **比较**　两侧均有效才比较。数字按数值比较，`0.50` 和 `0.5` 相同。字符串按实际内容比较，枚举按有效标识比较。保留原始文本供显示和精确写回。相同项不重排、不重写。
5. **选项**　“推荐”仅在状态为 `CHANGED` 时默认选中。“手动”默认保留，仍须通过全部校验才允许选择。“全部选择”不得越过任何禁用条件。

例如 `{"video":{"lang":"zh_cn"}}` 分类错误，`{"audio":{"soundCategory_music":0.1}}` 缺少 1.0 外层字符串，`{"audio":{"soundCategory_music":"1.5"}}` 超出范围。三者均应解释具体原因。仅有无效项时不允许应用。

每种跳过原因应可区分，例如未知字段、受保护字段、分类不符、重复键、目标缺键、类型不符、值越界、环境信息不足、模组未安装、版本未验证、文件缺失或结构不匹配。损坏整个来源时按[文件级错误](smart-import.md#4-配置格式与读取)处理。

## SI-1 实现边界

- `ImportEnvironment` 的目标游戏版本须为 `1.21.5`。两个距离上限分别传入，0 表示未知，原版最高 32。平台名用 `fabric`、`forge`、`neoforge`，模组集合使用实际安装 ID。
- `availableValues` 使用原键名和可用值集合。提供 `lang`、解码后的 `soundDevice`、`graphicsMode`、`narrator`、非零 `guiScale` 档位以及 `directionalAudio`、`rawMouseInput`、`touchscreen` 的可用布尔值。缺少集合为 `UNKNOWN_CAPABILITY`，值不在集合为 `UNAVAILABLE`。默认设备可用时明确加入空串。两侧都须通过，不能用配置自身推断环境能力。
- SI-2 从客户端查询语言表、实际的视距与模拟距离范围、窗口支持的缩放、显卡警告、朗读者和原始鼠标输入。仅当枚举到音频设备时加入默认设备。触屏与定向音频的设置值无法证明硬件支持，保留未知。打开预览不切换设备，不修改原版选项。SI-3 在最终确认时重新采集，能力变化则作废原计划。
- 对 Loom 的 1.21.5 Mojang 映射合并包执行 `javap -p -c -v -classpath <jar> net.minecraft.client.Options`。查找 `options.accessibility.high_contrast` 对应回调，可见对 `high_contrast` 调用 `PackRepository.addPack`、`removePack` 及 `updateResourcePacks`，因此按资源包保护规则禁用。查找 `options.framerateLimit` 可见滑块范围 1–26 和乘除 10 的转换，故只接受 10 的倍数。
- JSON 分类内部的嵌套深度限制为 64，避免递归解析和复制过深。某个模组目标超限只禁用该模组。模组未安装时不读取残留文件。已安装且结构与类型相符的标量仍为 `UNVERIFIED_VERSION`，SI-5 验证前一律不可选。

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

[旧版样例](../common/src/test/resources/profile-1.0.json)提供测试路径。[P6 真实模组记录](compatibility.md#可选模组)验证的是整份配置应用后的运行时读数。以下字段仅用于安排 SI-5 的逐项验证，首版默认全部不选，适配器通过验证前标为 `UNSUPPORTED`。

| 分类与目标文件（相对实例） | 1.21.5 候选组合 | 首批验证的叶子 | 暂不处理 |
| --- | --- | --- | --- |
| `sodium` · `config/sodium-options.json` | Fabric、NeoForge 的 Sodium 0.6.13 | `performance.chunk_builder_threads`，整数，核对自动值和目标上限 | 未验证的质量枚举及其他性能项 |
| `sodium_extra` · `config/sodium-extra-options.json` | Sodium Extra 0.6.3。Fabric 查询 `sodium-extra`，NeoForge 查询 `sodium_extra` | `animation_settings.water`，布尔 | 未验证的动画和附加项 |
| `modmenu` · `config/modmenu.json` | Fabric 的 Mod Menu 14.0.2 | `compact_list`，布尔 | `hidden_mods` 数组及更新检查设置 |

- 平台 ID 与存档分类分开维护。P6 未找到上述三个模组的对应 Forge 构建，也未找到 NeoForge 的 Mod Menu 构建。不得据此推断其他版本的支持情况。
- 未安装、版本规则缺失、目标配置缺失、JSON 损坏或根类型异常时禁用该分类。不要创建文件，不因无关模组的异常阻止原版预览。
- 按已验证的路径段访问对象。中间节点缺失、叶子缺失、类型改变、数组或未知对象默认跳过。只替换已选的现有标量，保留其他字段的值和类型。原生模组 JSON 的布尔和数字不得转成原版字符串。
- 每开放一个字段，记录平台、模组 ID、版本范围、存储类型、合法值和真实客户端回读结果。保留目标独有字段和未选相邻字段的测试。Iris、ModernFix 另行评估。
