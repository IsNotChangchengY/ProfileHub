# P9 多版本兼容开发路线

[开发进度](README.md) · [SI-6 实测](compatibility.md#si-6-三端成品回归) · [智能导入交接](smart-import.md#15-下次开发从这里开始) · [字段规则](import-rules.md) · [当前交付手册](build-and-delivery.md)

**P9 已列入开发计划，MV-0 待开始。** ProfileHub 2.0.0 在发布候选验收（RC）前增加 P9。目标是让玩家在 1.21.x 与 26.x 的 Fabric、Forge、NeoForge 实例间安全迁移个人设置。下次开发从 [MV-0 交接](#mv-0-交接)开始。

**当前证据**　以 [e696169](https://github.com/IsNotChangchengY/ProfileHub/commit/e6961693e88d6c928c9230e4e286fedf53a7fffe) 为对照。2.0.0 仅在 Minecraft 1.21.5 三端通过 P8 限定范围验收。[Actions #14](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/51908000047) 构建成功，282 项 JUnit、18 项 Python 测试及三端交付核验通过。Fabric 1.0 的历史实测只适用于当时的发布包。

## 候选矩阵

按精确的游戏版本与加载器计数。1.21 系列 18 组，26 系列 9 组，合计 **11 个游戏版本、27 个候选组合**。其中 3 组已有 SI-6 基线，24 组尚未验证。阶段号表示安排在哪一阶段适配。破折号表示未纳入。最终支持清单以成品实测为准。

| Minecraft | Java | Fabric | Forge | NeoForge |
| --- | --- | --- | --- | --- |
| 1.21 | 21 | MV-3 | — | — |
| 1.21.1 | 21 | MV-3 | MV-3 | MV-3 |
| 1.21.2 | 21 | MV-3 | — | — |
| 1.21.3 | 21 | MV-3 | — | — |
| 1.21.4 | 21 | MV-3 | MV-3 | MV-3 |
| 1.21.5 | 21 | SI-6 基线 | SI-6 基线 | SI-6 基线 |
| 1.21.8 | 21 | MV-4 | MV-4 | MV-4 |
| 1.21.11 | 21 | MV-4 | MV-4 | MV-4 |
| 26.3 | 25 | MV-5 | MV-5 | MV-5 |
| 26.1.2 | 25 | MV-6 | MV-6 | MV-6 |
| 26.2 | 25 | MV-6 | MV-6 | MV-6 |

- 保留 Fabric 1.0 用户曾实测的 1.21 至 1.21.5 六个游戏版本作为迁移目标。1.21.8 和 1.21.11 覆盖[历史上文字绘制、边框和界面变化](compatibility.md#失败位置)。逐版验证，禁止用连续版本范围跨过未验证的小版本。
- 先验证三端均有非预发布依赖的 26.3。26.4.1 的 Fabric、Forge 可另行评估，当前不计入 27 组。26.1、26.1.1、26.4、26.4.1 在本次目录核对时仅有 NeoForge 预发布构建。1.20.1 和其他未列出的组合暂缓。
- 2026-12-26 核对了 [Mojang 版本清单](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)、[Fabric API](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml)、[Forge](https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml) 和 [NeoForge](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml)。依赖目录会更新。MV-0 需重新核对、试编译和启动，再决定具体依赖与必交组合。调整范围时保留原因与未通过记录。

## 阶段与完成条件

| 阶段 | 工作 | 完成条件 |
| --- | --- | --- |
| MV-0 | 两条版本线的可行性调研 | 提交四个代表版本的探测记录、逐组合依赖表、配置差异、构建选型与阻塞项。明确首批必交范围 |
| MV-1 | 公共核心与双版本构建 | 同一提交可独立构建 1.21.5 与 26.3 的试验包。两套 JDK 跑通核心测试，输出互不覆盖。原三端构建与交付检查继续通过 |
| MV-2 | 版本识别与配置规则 | 1.21.5 和 26.3 的代表实例完成双向选择性导入、重启、原版保存和撤销。未知版本、缺键、语义变化与跨版本恢复有反例测试 |
| MV-3 | 较早的 1.21 版本 | 先完成 1.21.1、1.21.4 三端，再补 1.21、1.21.2、1.21.3 的 Fabric。每组有七分类互读和成品实测记录 |
| MV-4 | 较新的 1.21 版本 | 先完成 1.21.8，再完成 1.21.11 三端。复测标题注入、输入、滚动、边框、文字和非空详情 |
| MV-5 | 26.3 三端适配 | 三端成品分别通过界面、重启持久化、安全撤销和失败保护，明确 Forge 的构建与交付路径 |
| MV-6 | 扩展 26.x | 逐端验证 26.1.2、26.2 的游戏接口、配置键、资源格式和成品。逐组合记录差异和限制 |
| MV-7 | 全矩阵客户端回归 | 同一提交的候选成品逐组回归，完成同版本、跨版本和跨加载器互通，以及实例升级与降级保护测试 |
| MV-8 | 多版本构建与交付验收 | 确认交付清单，完成自动化、静态检查、严格 SHA-256、干净源码离线重建、远端产物比对和发布流程本地演练。满足条件后进入 RC |

## MV-0 交接

1. 在 `refactor/architectury-1.21.5` 核对工作区、HEAD 和远端。读 [AGENTS.md](../AGENTS.md)、[构建手册](build-and-delivery.md)、[P8 回归记录](smart-import-testing.md#si-6-验收记录)。保留 `2.0.0`、`legacy-fabric/`、模组 ID、原版界面风格和共享库路径。先复核 1.21.5 基线。
2. **首个新增探测为 26.3 Forge。** 在隔离的试验目录检查 Java 25、开发插件、启动入口、标题 Mixin 和资源格式。先试编译，再启动客户端，依次记录标题入口、配置列表与非空详情。区分官方示例、最小试验包与 ProfileHub 成品。无法继续时记录首个异常、复现命令及已验证的替代方案。
3. 继续探测 26.3 Fabric、NeoForge，以及 1.21.1、1.21.11 三端。与 1.21.5 对照，分别采集原版首次保存、修改单项和再次保存后的 `options.txt`。按键记录类型、编码、范围、是否存在及实际含义。只保留合成样例或脱敏差异。
4. 为每个候选核对精确 Java、Gradle、插件、游戏、加载器、Fabric API、映射与资源格式。未试的组合显式写“未测”。在[兼容性记录](compatibility.md)新增 MV-0 调研结果，链接试验提交和证据，说明 MV-1 的构建方案、未解风险及下一项工作。
5. 本阶段限于调研和试验。保留现有玩家支持声明、加载器版本约束及安全检查。不得为通过探测直接放宽版本号、关闭校验或将试验包列入发行清单。

### 构建方案待验证

- 共用不依赖游戏类的解析、差异比较、选择、备份、事务和恢复逻辑。以 Java 21 可用的 API 为公共核心基准，在 Java 21 与 25 分别运行测试。原版界面绘制、输入、标题注入、能力读取、加载器入口和资源按实际差异隔离。先用试验结果确定模块或源码目录划分。
- 1.21.x 保留 [现有 Architectury 构建](architectury-migration.md#p0-已验证的边界)作为起点。26.x 采用 Java 25 和未混淆的官方名称。参考 [Architectury 26.3 构建脚本](https://github.com/architectury/architectury-api/blob/26.3/build.gradle)试验 `dev.architectury.loom-no-remap`。其[平台清单](https://github.com/architectury/architectury-api/blob/26.3/gradle.properties)只列 Fabric、NeoForge。保持客户端独立安装，无需额外安装 Architectury API。
- Forge 若无法共用插件，试验同仓库独立构建并复用公共源码。已查阅 [26.3-66.1.13 官方 MDK](https://maven.minecraftforge.net/net/minecraftforge/forge/26.3-66.1.13/forge-26.3-66.1.13-mdk.zip) 的 ForgeGradle 7、Gradle 9.7.1 与 Java 25 配置。Fabric 可先试 [26.3 官方示例](https://github.com/FabricMC/fabric-example-mod/blob/26.3/gradle.properties)中的 Loader 0.20.1 和 Fabric API 0.170.0+26.3。NeoForge 可先试 26.3.0.119。这些版本尚未锁定。

## 跨版本配置与恢复

| 位置 | 实施要求 |
| --- | --- |
| [ClientCapabilities](../common/src/main/java/org/profilehub/client/gui/ClientCapabilities.java) 与 [ImportEnvironment](../common/src/main/java/org/profilehub/importer/ImportEnvironment.java) | 从实际运行环境获取目标游戏、加载器、模组与硬件能力。确认时重新采集。旧七分类没有来源版本，保持“未知”，不得用目标版本反推 |
| [ProfileComparator](../common/src/main/java/org/profilehub/importer/ProfileComparator.java)、[ProfileValidator](../common/src/main/java/org/profilehub/importer/ProfileValidator.java) 与 [OptionsParser](../common/src/main/java/org/profilehub/parser/OptionsParser.java) | 将 1.21.5 限定逐步改成经过验证的目标规则。保留 71 键独立基准，其他版本按实测建表。仅迁移目标已有、类型和值域合法、含义确定的项。改名或转换需双向样例，不能确定时展示跳过原因 |
| [ModAdapter](../common/src/main/java/org/profilehub/importer/ModAdapter.java) | 保留 SI-5 五个精确组合。其他游戏版本、加载器、模组 ID、完整版本及字段分别验收，默认禁用。缺模组、文件或叶子均不得补建。保留未选择的相邻字段 |
| [BackupManifest](../common/src/main/java/org/profilehub/importer/BackupManifest.java)、[LastImport](../common/src/main/java/org/profilehub/importer/LastImport.java) 与 [ImportTransaction](../common/src/main/java/org/profilehub/importer/ImportTransaction.java) | 评估在实例事务清单记录操作时的游戏版本，保持共享七分类格式不变。旧清单可检查，备份原件可人工核对。跨版本或无法确认兼容性时禁止静默恢复整份选项。未完成事务仍阻断危险操作，不清理、不覆盖 |

沿用[安全写入](smart-import.md#11-安全写入与失败回滚)和[撤销约束](smart-import.md#12-撤销上次导入)。保护按键、资源包、实例标记、无关文件及前序备份。预览、取消、Esc 零写入，失败不退出，成功立即退出。保留来源摘要复核、目录与链接保护、冲突默认取消及回滚。单独检查旧版全量加载可能补写或覆盖的风险，禁止复用该入口处理勾选或撤销。

## 成品回归

各客户端隔离游戏目录、HOME 和 JVM `-Duser.home`，每条互通链只传递自己的临时配置库。升级或降级测试只使用可丢弃的实例副本。禁止使用玩家目录。按[SI-6 步骤](smart-import-testing.md#si-6-客户端回归)逐组合记录以下结果。

- 核对实例实际加载的成品 SHA-256。测试首次引导、唯一标题入口、保存、分页、非空详情、损坏来源、同名替换、删除确认、键鼠输入和缩放。复测 800×560 与 640×480 缩放 2、560×420 缩放 1，记录实际生效的尺寸。
- 验证推荐、手动选择、应用退出、重启、原版「完成」、重新导出、结果展示、冲突撤销和再次重启。对照[旧样例](../common/src/test/resources/profile-1.0.json)与逐版期望，检查各键及原件字节。重放来源变化、只读目标、回滚、未完成事务和真实模组回归。
- 自动化测试覆盖候选游戏版本间的双向配置样例。每个新增游戏版本与 1.21.5 实测双向传递。保留 [SI-6 同版本两条链](compatibility.md#si-6-三端成品回归)，增加下表的跨版本链。首尾同平台也用独立实例。

| 方向 | 代表性链路 |
| --- | --- |
| 1.21.x 进入 26.x 再返回 | Fabric 1.21.5 → NeoForge 26.3 → Forge 1.21.11 → Fabric 26.3 → Fabric 1.21.5 |
| 26.x 进入 1.21.x 再返回 | Forge 26.3 → Fabric 1.21.1 → NeoForge 1.21.5 → Forge 26.3 |
| 26.x 内部双向 | Fabric 26.1.2 → Forge 26.2 → NeoForge 26.3，再按相反顺序传回 |

每跳至少一项选中差异、一项保留差异。重启并通过原版保存后，核对内存、磁盘和导出值，再将本次另存交给下一跳。保留最初来源，记录中间版本无法导出的字段。逐跳核对其他实例的设置、标记、撤销与备份隔离。

## 交付与后续交接

- 当前[工作流](../.github/workflows/build.yml)、[静态检查](../scripts/verify_jars.py)与[交付测试](../scripts/test_delivery.py)按一个游戏版本的三个 JAR 设计。MV-1 先隔离构建输出与报告，MV-8 按精确组合汇总。允许单端目标，检查缺包、多包、重名、串包、错误字节码、映射、Mixin、资源格式与过宽的版本声明。
- 每个组合独立成包，例如 `ProfileHub-2.0.0+mc26.3-forge.jar`。从同一提交运行全部 JUnit、Python 与目标构建，逐包核对静态检查、严格 SHA-256、干净源码离线重建及 GitHub Actions 回下载结果。若最终字节变化，重验受影响组合。只用分支构建和本地演练，禁止用正式标签测试。
- 必交组合的成品和互通验收通过后进入 RC。继续追踪 SI-6 的 NeoForge 早期窗口异常。Windows、联机、真实整合包、实体音频、触屏等分别记录证据和未测边界。合并、标签、发布仍待维护者明确决定。P9 不提前开展配置管理扩展、自动应用、云同步或新增模组功能。

**每阶段结束时**，在 [docs/README.md](README.md) 和 [AGENTS.md](../AGENTS.md) 更新当前阶段与下一步，在本页更新范围和接手点，在 [compatibility.md](compatibility.md) 追加可复现记录。不要覆盖历史结果。实测有变化时才同步玩家说明、元数据与交付手册。

| 记录内容 | 必填信息 |
| --- | --- |
| 环境和对象 | 日期、提交、操作系统、JDK、Gradle、插件、游戏、加载器与依赖、样例或成品、JAR 名称和 SHA-256 |
| 执行和证据 | 命令、隔离方式、测试输入、期望与实际、构建及静态检查、客户端、互通、恢复各自结论、证据链接 |
| 异常和下一步 | 区分通过、失败、未测、不适用。保留首个异常、复现步骤、原件和事务状态、复测结果、阻塞项与下一项操作 |
