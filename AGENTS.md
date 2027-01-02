# ProfileHub 开发指南

ProfileHub 是纯客户端 Minecraft 模组。玩家在不同整合包之间复用个人设置时，应能保留整合包原有的按键、资源包和专属配置。面向维护者的说明使用中文，类名、配置键和日志标识保留原文。

## 从这里接手

1. 先读 [开发路线与进度](docs/README.md)，再检查 `git status --short --branch` 和 `git log -1 --oneline`。若代码已推进，以当前分支的实现和可复现测试为准。
2. 最近发布的基线是 **Fabric 1.0**（`ph1.0+mc1.21`，`4a0bb94`）。保留的完整工程在 `legacy-fabric/`，修订版 `1.0+compat` 收紧了游戏版本声明。原发布标签不变。
3. [Architectury 迁移](docs/architectury-migration.md) 已完成 P7 自动构建与交付及 P8 智能导入的限定范围验收。P1 至 P9 同属 `2.0.0` 重构周期。P 编号只记录阶段，推进阶段时保持版本号不变。历史验收记录保留当时的文件名和校验值。请先读[交付手册](docs/build-and-delivery.md)和 [2.0 交付复核](docs/compatibility.md#20-交付复核)。
4. 对外宣称支持某个游戏版本前，查阅 [兼容性记录与验收步骤](docs/compatibility.md)。P8 复核从[智能导入交接](docs/smart-import.md)、[字段规则](docs/import-rules.md)和[验收计划](docs/smart-import-testing.md)接手。SI-0 至 SI-6 是 P8 的子任务。

**[P9 的 MV-7](docs/mv-7.md) 已完成同提交的 27 组客户端和多跳互通验收，下一步是 [MV-8 多版本构建与交付](docs/multi-version.md#mv-8-交接)。** 先查磁盘、`refactor/architectury-1.21.5` 的远端、工作区和分支 Actions。读[交付手册](docs/build-and-delivery.md)、[逐包摘要](docs/mv-7.sha256)与[异常记录](docs/mv-7.md#异常与边界)。保持原架构、2.0.0 和五组模组规则。复核成品字节，变更后重验受影响组合。只做分支构建与本地演练，MV-8 后再进入 RC。

**MV-7 边界**　`0559f9f` 的 1.21.x 共 18 组、26.x 共 9 组已在 Linux 演示客户端实测。1.21.5 NeoForge 早期窗口异常再次出现，同实例重试通过，根因待查。常规分支构建仍只交付 1.21.5 三端。1.21.8 导出 71 键。1.21.11、26.1.2、26.2、26.3 分别导出 70、70、69、68 键，仅开放 20 键，距离要求内存和磁盘预设均为自定义。旧七分类和旧清单仍可读，新事务记录游戏版本。版本不明或不匹配时不能生成撤销计划。仅 1.21.5 保留旧版全量加载入口和已核验的模组写入。

**P8 约束**　SI-6 在 Minecraft 1.21.5 三端和五个可选模组组合内通过。复核[第 15 节](docs/smart-import.md#15-下次开发从这里开始)、[成品实测](docs/compatibility.md#si-6-三端成品回归)和[回归记录](docs/smart-import-testing.md#si-6-验收记录)。保持 2.0.0 和 `legacy-fabric/` 不变。联机、完整整合包、实体音频、触屏和 NeoForge 启动异常仍需独立复核。尚未授权合并、打标签或发布。

保护共享库及备份。保存前检查实例目录重叠和目录链接，同名保存使用同目录临时文件。智能预览与旧版详情的删除确认都要核对展示时的来源摘要，不能重新取一个摘要后自动重试。保留七分类和损坏来源的安全处理。

智能导入仅可修改本实例 `options.txt` 和三份指定模组 JSON 中已验证的现有叶子。模组默认不选。须核对平台 ID、完整版本、值域和文件，禁止补建。撤销时原版恢复整份原件，模组只还原对应叶子。历史检查始终使用固定路径白名单，本次只备份实际目标，不能用本次勾选缩小历史检查范围。保留预览与取消零写入、确认时重验、冲突默认取消、失败不退出、成功立即退出。成功的 `UNDO` 清单关联原导入，不能将撤销前的保护副本当成可撤销的导入。未完成记录须先核对，禁止自动清理或覆盖。旧版全量加载仍会追加缺键并覆盖非空模组配置，禁止用它处理勾选或撤销。

2.0.0 开发完成且该分支合入 `main` 后，所有临时开发文档都可能被删除。是否清理由维护者决定。清理前按[文档处理说明](docs/README.md#合并后的文档处理)保留必要信息，并同步修订本页和其他引用。

## 构建与验证

**发布须由维护者明确确认。** 分支构建仅供测试。推送新 `vX.Y.Z` 标签会公开发布三个 JAR，须事先准备对应的 `.github/release-notes/vX.Y.Z.md`。

- 按[双版本复核](docs/build-and-delivery.md#mv-1-双版本复核)先用 JDK 21 运行 `sh gradlew -p core test`。Java 21 核心复用 `common/src` 的文件、解析、导入代码与测试。保留严格 JSON。1.21 至 1.21.3 用私有重定位的 Gson 2.11.0，不更换宿主依赖。按[早期版本复核](docs/build-and-delivery.md#mv-3-早期版本复核)构建和检查 9 个包。按[较新版本复核](docs/build-and-delivery.md#mv-4-较新版本复核)依次验证 1.21.8 和 1.21.11 六个包。不同目标共享 Gradle 用户目录时串行构建。禁止打入探针或测试类。
- 1.21.5 构建使用 JDK 21（含 `javac` 和 `javap`）和仓库的 Gradle Wrapper。在根目录运行 `sh gradlew :common:test :fabric:build :forge:build :neoforge:build`。Windows 将 `sh gradlew` 换为 `.\gradlew.bat`。依赖齐备后可追加 `--offline --rerun-tasks`。
- 用 `python3 scripts/verify_jars.py`（Python 3.11+）检查各平台 `build/libs/` 中的最终包。加 `--stage` 核对测试报告并整理交付目录，运行 `python3 -m unittest discover -s scripts -v` 检查交付逻辑。下载后用 `--check-dir <目录>` 复核。核对入口、元数据、公共类和 Mixin。新增打包类或资源时同步更新脚本的归档清单。标签构建的版本来自标签，按交付手册做本地演练。分别记录编译、静态检查和游戏内验证结果，指出未测试的部分。
- 按[两个 26.x 目标的复核步骤](docs/build-and-delivery.md#mv-6-两个-26x-目标)，用 JDK 25 依次验证 `-Pmodern=26.1.2` 和 `-Pmodern=26.2`。分开核对各目标的报告、成品与 SHA-256。
- 26.3 使用 JDK 25，在 `versions/26.3/` 运行 `java -jar gradle/wrapper/gradle-wrapper.jar :forge:build :fabric:build :neoforge:build`，包含 JDK 25 核心测试。回根目录运行 `python3 scripts/verify_26_3_test.py -v` 和 `python3 scripts/verify_26_3.py --stage`。分别复核两个交付目录的 `SHA256SUMS`。[单独复核 Forge](docs/build-and-delivery.md#mv-5-263-成品复核)时只检查该端。26.3 成品不进 1.21.5 工作流或发布清单。
- 1.21.5 三端开发客户端任务为 `:fabric:runClient`、`:forge:runClient` 和 `:neoforge:runClient`。旧版使用 `sh gradlew -p legacy-fabric build` 与 `sh gradlew -p legacy-fabric runClient`。测试时隔离游戏目录和客户端 JVM 的 `user.home`，防止改动玩家共享的配置。同时隔离 HOME。仅互通测试可共享临时配置库。升级与降级测试使用专门的临时实例副本。
- 改动配置层时扩展 [common 的临时目录测试](common/src/test/java/org/profilehub)，保留 [1.0 导出样例](common/src/test/resources/profile-1.0.json) 作为独立对照。改动界面或映射时，至少走完标题按钮、保存、详情、加载、退出后核对文件的流程。

## 兼容约定

- 保留模组 ID `profilehub`、`org.profilehub` 包名、`~/ProfileHub/<名称>.json` 和旧配置读取能力。`config/profilehub_init` 留在每个游戏实例内。不要把用户配置、游戏文件、日志或构建缓存提交到仓库。
- 核心维护在 `common/src`，26.3 的界面、能力读取和标题注入在 `versions/26.3/common`，复用已有引导和展示模型。加载器入口、事件注册、运行目录和模组检测由平台模块提供。保留客户端边界，避免要求服务器安装。
- 用 `ProfileHubClient.initialize` 统一控制一次性注册，将客户端 tick 结束事件交给 `onEndTick`。不要再加一套引导计时器。Forge 的 `pack.mcmeta` 要随游戏资源包格式核对，缺失会在进入标题前弹出警告。
- 保持「应用并退出」确认后才写入。原版选项页会在离开时重新保存内存值。回归时确认取消、Esc 和失败都不退出，成功后重启并从游戏内选项重新保存，核对配置键和实例专属设置。71 键为 1.21.5 的基准，其他版本按实测建表。旧七分类缺来源版本，不能用目标版本推断。跨版本恢复须保护原件及旧清单。
- 提交前在本地核对 Git 配置，避免将个人信息写入仓库文件。
- 迁移与功能修改分开提交。使用 [Conventional Commits](https://www.conventionalcommits.org/zh-hans/v1.0.0/)，例如 `build: configure Architectury subprojects`、`fix(import): report failed writes`、`docs: update the compatibility matrix`。
- 完成一个阶段后，更新 `docs/README.md` 的进度、验证证据和下一步，并同步本页的接手说明。P9 另按[阶段交接要求](docs/multi-version.md#交付与后续交接)记录逐组合的证据与未测项。版本支持有变时同时核对加载器元数据、README 和兼容性文档。
