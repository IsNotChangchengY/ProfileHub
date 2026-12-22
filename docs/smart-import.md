# 智能导入设计与开发交接

[开发进度](README.md) · [字段与适配规则](import-rules.md) · [测试与验收](smart-import-testing.md) · [P6 实测记录](compatibility.md#p6-三端客户端与配置互通)

**接手点**　`refactor/architectury-1.21.5` 已完成 P7 和 P8 的 SI-1 至 SI-4。配置列表默认进入差异预览，确认「应用并退出」后才写入选中的原版设置。重启后从本实例的 Profiles 菜单查看「上次结果」或「撤销上次导入」。

> 本文、规则表和测试计划均为临时开发文档。2.0.0 开发完成且上述分支合入 `main` 后，所有临时开发文档都可能被删除。参见[合并后的文档处理](README.md#合并后的文档处理)。

## 1. 玩家要解决的问题

新整合包把视距设为 8，玩家的旧配置是 24。玩家希望恢复中文、鼠标灵敏度和音乐音量，同时保留整合包的视距、按键、资源包和专属配置。打开详情后应能看清将修改、保留和跳过的内容。选择推荐项后只改这三项，操作失误可在当前实例撤销。

判断依据来自本地配置、目标实例和明确的字段规则。无需模型、网络服务或服务端配合。

## 2. 历史问题与当前基线

Fabric 1.0 曾用两个临时目录和模拟模组 JSON 复现下列问题。原始实现见 [1.0 解析器](https://github.com/IsNotChangchengY/ProfileHub/blob/4a0bb94/src/main/java/org/profilehub/parser/OptionsParser.java#L213-L315)和[加载回调](https://github.com/IsNotChangchengY/ProfileHub/blob/4a0bb94/src/client/java/org/profilehub/client/gui/SubMenu.java#L95-L104)。表中现状以重构分支的 [OptionsParser](../common/src/main/java/org/profilehub/parser/OptionsParser.java)、[ProfileFiles](../common/src/main/java/org/profilehub/file/ProfileFiles.java) 和 [P6 回归](compatibility.md#p6-三端客户端与配置互通)为准。

| 1.0 问题 | P7 已有保护或仍保留的行为 | P8 接手内容 |
| --- | --- | --- |
| 手工 JSON 可以绕过导出白名单，缺键会追加 | 写入时检查白名单和多行值，仍追加缺键 | 比较时检查分类、类型、值域和目标键，拒绝追加 |
| 视距随整份配置一起改变 | 仍按整份原版配置应用 | 让玩家逐项选择，默认保留性能设置 |
| 模组文件被整体覆盖或新建，嵌套字段丢失 | 平台可查询安装状态，导入尚未使用查询结果 | 只合并已验证的现有叶子字段 |
| 原版已写入后才发现模组文件不可写 | 已预检常见路径、权限和链接问题 | 处理预检后的 I/O 故障和进程中断 |
| 损坏输入可能崩溃，写入失败仍提示成功 | 已严格读取 JSON、拒绝空配置、失败返回详情 | 区分整体错误、单项跳过、已回滚和恢复不完整 |
| 配置名校验不足，同名保存直接覆盖 | 已校验名称和文件类型，同名仍会覆盖 | 同名保存增加二次确认，独立于导入处理 |

## 3. 范围与优先级

- **首版必需**　只读差异、分类和单项选择、自动跳过、确认后安全写入、失败回滚与撤销上次导入。
- **首版交互**　推荐选择、全部选择、全部取消和仅显示差异。原版先开放，三个可选模组按各自验证进度开放。
- **后续评估**　自定义预设、按键冲突处理、跨模组转换、自动导入和云同步单独设计。首版不自动应用，不迁移按键、资源包或服务器信息。

## 4. 配置格式与读取

保留 `~/ProfileHub/<名称>.json` 及 `video`、`audio`、`language`、`accessibility`、`sodium`、`sodium_extra`、`modmenu` 七个分类。原版值沿用字符串，模组保留嵌套 JSON 类型。允许省略分类，旧配置缺少来源版本时显示“未知”。不改写来源，不要求重新导出。

读取时区分三种情况。

1. **无法预览**　来源不可读、JSON 截断、根节点或已知分类结构错误、空配置、缺少必要的 `options.txt` 时显示文件错误，禁止应用。损坏配置仍可在列表中定位。
2. **局部不兼容**　单个字段类型不符、目标缺键、可选模组文件损坏等只影响对应字段或分类，显示原因。原版和其他独立分类仍可比较。
3. **没有可应用项**　仅有未知项、全部相同或全部跳过时解释原因，禁用应用，不创建备份、不退出。

**SI-1 读取边界**　`loadFromJson()` 会把原版基本值转成字符串，`Result.all` 会按键合并分类，`parse()` 会把缺少的可选文件读成空对象。只使用这些结果会丢失类型、重复键和文件状态。[ProfileReader](../common/src/main/java/org/profilehub/importer/ProfileReader.java) 在转换前保留原始类型、分类、键出现次数和文件状态，按需读取各目标。保留现有保存与加载路径的行为，避免为了预览放宽旧校验。

## 5. 差异与选择

比较器接收来源快照、目标快照和环境信息。按固定分类顺序和来源内顺序输出。每条 `OptionDiff` 以分类和路径段标识，包含当前值、配置值、状态、默认选择、风险及跳过原因。先判兼容性，再比较值。细则见[字段规则](import-rules.md)。

| 状态 | 判断 | 交互 |
| --- | --- | --- |
| `CHANGED` | 两侧均有效且值不同 | 可勾选，仅选中项进入写入计划 |
| `UNCHANGED` | 两侧均有效且值相同 | 默认折叠，绝不重复写入 |
| `UNSUPPORTED` | 未知键、分类不符、目标缺键、类型冲突、模组缺席或规则不足等 | 禁用，给出具体原因 |

推荐选择重建默认勾选集合。全部选择只覆盖可选的 `CHANGED`。全部取消清空选择。分类复选框具有全选、部分选中、未选三种状态，无可选项时禁用。筛选和折叠只改变显示，不改变选择。计数按差异记录计算，保留数为未选的 `CHANGED`，相同项单独统计。

## 6. 操作流程

SI-3 接通第 1 至 4 步，SI-4 接通第 5 步。

1. 从 Profiles 列表进入配置详情，读取一次快照并预览。返回、取消、Esc 均不写文件。
2. 玩家调整选择，点击「应用 N 项」进入确认页。N 为零时禁用按钮。确认页列出待改项目、影响文件、备份位置及需从启动器手动重启的提示。
3. 仅在点击「应用并退出」后重读来源和相关目标，复核安装状态与规则。任一依据变化就废弃旧计划，回到新预览并要求重新确认。
4. 预检、备份、准备临时文件、逐个替换并验证。成功后记录摘要并立即请求退出。失败显示实际恢复情况，留在客户端处理。
5. 重新启动后，可在本实例查看上次结果或发起撤销。共享配置和其他实例不受影响。

## 7. 界面草图

沿用 [ProfileMenu](../common/src/main/java/org/profilehub/client/gui/ProfileMenu.java) 的保存、分页和选择入口，左上角提供「上次结果」，底部提供「撤销上次导入」。没有可用备份时置灰。保留删除配置的独立确认。

SI-2 使用 [ImportPreviewScreen](../common/src/main/java/org/profilehub/client/gui/ImportPreviewScreen.java) 和原版滚动列表，分类标题可折叠。多项分类和折叠分类可整组勾选，展开的单项分类直接使用字段复选框。无可选项时隐藏复选框。按空格切换选择，左右键折叠或展开，回车或「详情…」打开完整原始值。保留 [SubMenu](../common/src/main/java/org/profilehub/client/gui/SubMenu.java) 供旧版加载独立使用，避免给预览绑定全量写入。下图为[最小场景](smart-import-testing.md#最小场景)的目标示意，旧配置的来源版本显示为未知。

```text
智能导入 · 日常设置                         1.21.5 · Fabric
[推荐选择] [全部选择] [全部取消]             [仅显示差异 ✓]

设置                         当前值       配置值
▼ 语言                                           1 / 1
  ☑ 语言                     en_us    →   zh_cn
▼ 音频                                           1 / 1
  ☑ 音乐音量                 100%     →   10%
▼ 辅助功能                                       1 / 1
  ☑ 鼠标灵敏度               0.50     →   0.35
▼ 视频                                           0 / 1
  ☐ 视距                     8        →   24
  — 垂直同步                 目标缺少此键
▶ Mod Menu                   未安装，跳过 1 项

已选择 3 项 · 保留 1 项 · 跳过 2 项
[返回]                  [应用 3 项]            [删除配置]
```

支持滚轮、键盘导航和小窗口。悬停或聚焦可查看未截断的键名、原始值及原因。调整窗口大小或从确认页返回时保留有效选择、焦点和滚动位置。切勿只用颜色区分状态。

- 成功摘要示例为“已修改 3 项，保留 1 项，跳过 2 项。已创建恢复备份。”在下次启动后查看，成功路径不等待额外点击。
- 失败示例为“无法写入 sodium-options.json，已恢复导入前的配置。”只有核对恢复成功后才能这样提示。
- 恢复不完整时列出未恢复文件、备份位置和手动恢复步骤，保留错误详情和重试入口。

## 8. 公共层与平台分工

以下名称为建议，按任务逐步引入。公共业务代码位于 `common/src/main/java/org/profilehub/`。比较器和文件测试不加载 Minecraft 或平台类。

| 建议位置与对象 | 职责 |
| --- | --- |
| `parser/OptionsParser`、`OptionsCategory`、`file/ProfileFiles` | 复用现有格式、白名单、名称和实例路径约束 |
| `importer/ProfileReader`、`importer/ProfileValidator` | 读取时保留重复项、类型、路径及原文，校验原版来源与目标 |
| `importer/ProfileComparator`、同包的 `Comparison`、`OptionDiff`、`DiffStatus`、`SkipReason` | 只读计算差异和原因，不持有界面选择状态 |
| `importer/ImportEnvironment` | 传入目标游戏版本、加载器、已安装模组 ID、距离上限及可用值，待 SI-5 补充模组版本 |
| `importer/ImportPlan` | 冻结已确认的路径、变更、原始快照标识和预期结果 |
| `importer/ImportService`、`ImportTransaction`、`ImportResult` | 执行写入和恢复，按文件返回修改、跳过、失败与恢复结果 |
| `importer/adapter/ConfigAdapter` | 统一读取、兼容判断、比较和合并，分别实现 `VanillaOptionsAdapter`、`SodiumAdapter`、`SodiumExtraAdapter`、`ModMenuAdapter` |
| `importer/BackupManifest`、`ImportFiles` | 清单读写、未完成操作检查、目录约束与文件核验 |
| `client/gui/` | 复用列表、详情和 `RestartConfirmScreen`，用 `PreviewTextScreen` 展示结果，`RestoreConfirmScreen` 负责撤销确认 |

三端提供加载器名称、实例目录和 `ProfileHubClient.isModLoaded(id)`。客户端采集游戏版本和动态能力，模组版本查询留给 SI-5。详见[平台接口交接](architectury-migration.md#p8-智能导入接口交接)。

## 9. 原版设置合并

只修改目标中唯一存在、分类正确、通过白名单和字段校验、已选中的差异。按第一个冒号分隔，仅替换对应值。保留未选行、未知行、注释、空白、顺序、混合换行符及末尾是否换行。拒绝多行值，缺键不追加，重复键不猜测。沿用旧 `soundDevice` 的引号兼容处理。

## 10. 模组设置合并

先核对实际安装、平台 ID、适配版本、目标文件和嵌套类型。没有可验证规则时只展示并解释跳过原因。仅更新已选的现有叶子，保留所有目标独有字段。禁止整份覆盖，也不补建缺少的文件或父节点。

例如，假定某适配器已允许 `quality.weather`。目标为 `{"quality":{"weather":"FAST","unique_setting":true}}`，导入 `{"quality":{"weather":"FANCY"}}` 后应为 `{"quality":{"weather":"FANCY","unique_setting":true}}`。这是合并算法示例，实际路径见[模组适配候选](import-rules.md#模组适配候选)。

## 11. 安全写入与失败回滚

1. 确认时复检计划，只检查实际待写文件的写入条件。校验配置名称、文件类型、父目录、链接、权限、原始内容和可解析性。路径由适配器和实例目录决定，配置内容不得指定任意目标路径。
2. 在 `<实例>/profilehub/backups/<时间戳-唯一标识>/` 备份所有待写原件，保留 `options.txt`、`config/…` 的相对层级。`manifest.json` 记录实例标识、配置名、时间、相对路径、原文件是否存在、修改前后摘要、操作与每个文件的状态。复制并回读校验全部通过后才能替换。
3. 在各目标同目录生成临时文件，重新解析，核对选中项和保留项。全部准备成功后再次检查原件是否变化，逐文件替换，每步记录并核对结果。单文件替换优先使用文件系统支持的原子移动。
4. 多文件操作可能部分完成。失败时按相反顺序恢复已改文件，逐份与原始备份核对。遇到第三方新修改时停止覆盖该文件并报告冲突。区分“未写入”“已回滚”“恢复不完整”。失败不退出、不替换上次成功记录。
5. 中断后依据清单与实际文件摘要判断哪些文件已改动。发现未完成操作时先提供恢复检查，保留未核实的备份和记录，避免继续导入掩盖问题。

## 12. 撤销上次导入

[LastImport](../common/src/main/java/org/profilehub/importer/LastImport.java) 只读检查当前实例的清单，按时间核对成功记录。原有 `IMPORT` 清单格式保持不变。最近的成功操作为导入时，展示配置名、时间、修改、保留和跳过数量及备份目录。检查实例标识、目录名、清单状态、路径白名单和原件摘要。拒绝链接、越界和不可无损读取的内容。原件损坏、当前文件缺失或已与原件一致时，禁用撤销并解释原因，不改选更早的导入。来源 JSON 即使已删除也可撤销。

[撤销确认页](../common/src/main/java/org/profilehub/client/gui/RestoreConfirmScreen.java) 提示将整份恢复 `options.txt`。当前内容与导入后摘要不符时列出冲突文件，提醒后续修改会丢失，默认聚焦「取消」。需经「继续核对…」和「覆盖并退出」两次确认。取消或 Esc 均返回配置列表。确认时重新读取记录、原件和本地内容，任一变化都需重新核对。

`ImportService.restore` 只消费一次计划，复用 `ImportTransaction`。先在新的实例备份目录保护当前文件，再准备、替换、回读。仅 `operation=UNDO` 且 `status=SUCCESS` 的清单通过 `undoOf` 标记对应的导入已撤销。它必须紧接该次成功导入，目标集合和恢复后摘要须与导入原件相符。原导入清单不改写，成功立即退出，重启后不提供重复撤销或更早的恢复点。撤销失败回滚到撤销前的内容，核实回滚后可重新发起。恢复不完整或中断时先人工检查，按第 11 节处理，禁止自动覆盖或删除。

## 13. 客户端设置持久化

[P6 已复现](compatibility.md#复现的缺陷与变化)导入后选择「稍后退出」，再打开原版选项点击「完成」，视距和语言即回退。Minecraft 1.21.5 的 `OptionsScreen.removed()` 会调用 `Options.save()`。

旧版全量加载走 `RestartConfirmScreen` → `SubMenu.applyAndExit()` → `ProfileFiles.apply`。该回调会重新加载整份配置，无法表达预览中的勾选。SI-3 已接入独立的确认与写入路径，沿用 P6 的退出时机。仅在确认写入并验证成功后调用 `Minecraft.stop()`。取消、Esc、预检失败或写入失败均不退出。只有解决内存与磁盘同步并在三端验证后，才重新评估「稍后退出」。

## 14. 子任务与完成条件

| 阶段 | 交付物 | 完成条件 |
| --- | --- | --- |
| SI-0 | [71 项规则草案](import-rules.md)和错误分级 | 已列出字段及策略，依赖运行环境的限制随实现复核 |
| SI-1 已完成 | 原版只读比较器和临时目录测试 | 三种状态、错误原因、稳定顺序和零写入均有断言 |
| SI-2 已完成 | 分类预览与选择 | 计数、筛选、缩放、取消正常。安全写入接通前不把选择交给旧的全量应用路径 |
| SI-3 已完成 | 写入计划、备份和回滚 | 仅修改选中原版项，能模拟第二份文件失败并恢复 |
| SI-4 已完成 | 结果展示与撤销 | 恢复原件、后续修改冲突、恢复失败和实例隔离均有验证 |
| SI-5 | 三个可选模组适配器 | 逐个验证版本和叶子合并，缺席或未知组合保持禁用 |
| SI-6 | 三端回归与交付 | 记录最终包、实测组合和未测项，按实际结果同步玩家说明与发布说明 |

## 15. 下次开发从这里开始

**本次交接停在 SI-4，下一步为 SI-5。** 检查工作区，切到 `refactor/architectury-1.21.5`，执行 `git pull --ff-only origin refactor/architectury-1.21.5`。保持 ProfileHub 2.0.0、Minecraft 1.21.5 和 Fabric 1.0 七分类格式，勿改 `legacy-fabric/`。

### SI-3 与 SI-4 已验证的起点

- [验收记录](compatibility.md#si-3-原版选择性写入)和[故障注入用例](smart-import-testing.md#si-3-验收记录)对应 `612275b`、`f441c21`。原版写入使用 [ImportConfirmScreen](../common/src/main/java/org/profilehub/client/gui/ImportConfirmScreen.java) 和 [ImportService](../common/src/main/java/org/profilehub/importer/ImportService.java)。来源和目标在预览时各读取一次。`Comparison.Snapshot` 保存路径、来源 SHA-256、目标原文与环境，`ImportPlan` 冻结完整选中差异且只消费一次。确认时重新采集能力并比较，失效后回新预览。
- [ImportTransaction](../common/src/main/java/org/profilehub/importer/ImportTransaction.java) 在 `<实例>/profilehub/backups/<毫秒时间戳>-<UUID>/` 为每次操作独立保存原件和 `manifest.json`。实例标识为规范化绝对目录字符串的 UTF-8 SHA-256。文件记录用相对路径索引，生产入口和启动检查仅允许 `options.txt`。写入前核对临时文件、清单、备份及原件，替换后复读。多文件仅在测试中模拟。
- [BackupManifest](../common/src/main/java/org/profilehub/importer/BackupManifest.java) 记录 `PREPARING`、`PREPARED`、`WRITING` 和结局。仅 `SUCCESS` 表示已验证成功。失败分为 `NOT_WRITTEN`、`ROLLED_BACK`、`INCOMPLETE`，不覆盖以前的记录。清单进度可能落后于磁盘。首次标题就绪和再次加载时只读核对未完成记录，不自动恢复、推断成功或清理。若有冲突，先退出游戏并另存当前文件，比对原件和后续修改，人工核实后将该次记录移出备份目录。
- 保留[第 11 节](#11-安全写入与失败回滚)的路径和恢复约束。[第 12 节](#12-撤销上次导入)的检查同样适用于后续新增目标。禁止从旧全量入口恢复。按[交付手册](build-and-delivery.md#本地构建)同步归档清单、反例和实测证据。推送开发分支并检查 Actions，不合并、不打标签、不发布。
- [SI-4 验收记录](compatibility.md#si-4-结果展示与撤销)和[撤销故障用例](smart-import-testing.md#si-4-验收记录)对应 `e80f908`、`69046d8`。保留 SI-3 清单兼容性。扩展适配器时同步核对预览、写入、启动检查及撤销的目标范围，勿直接信任清单给出的文件名。备份保留数量未定，不自动清理任何记录。

### 后续阶段与未测项

- **SI-5**　验证 Sodium、Sodium Extra、Mod Menu 的平台 ID、版本、实际结构和叶子合并，补 T11、T12。未验证组合保持禁用。
- **SI-6**　补 Forge、NeoForge 预览实测，三端都用最终包重跑[客户端回归](smart-import-testing.md#si-6-客户端回归)。包括确认删除、跨加载器互通、选择性写入后重启及撤销。真实整合包、物理音频设备、触屏和联机分别记录，无法验证的能力继续跳过。
