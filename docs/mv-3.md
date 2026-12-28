# MV-3 早期 1.21 客户端实测

[路线与完成条件](multi-version.md#mv-3-交接) · [构建手册](build-and-delivery.md) · [历史记录](compatibility.md#mv-3-较早的-121-版本)

2026-12-28（UTC），从 [a7df792](https://github.com/IsNotChangchengY/ProfileHub/commit/a7df792) 和已通过的 [Actions #18](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/52046400654) 开始。仅在 `refactor/architectury-1.21.5` 工作。所有包为 ProfileHub 2.0.0 分支测试品。没有新增发布目标。27 组候选、旧版 1.0 的范围和 1.21.5 的五个可选模组组合不变。

## 环境与方法

Debian 13 x86_64，2 核、8 GiB。OpenJDK 21.0.13、Gradle Wrapper 9.6.1、Architectury Plugin 3.5.170、Loom 1.17.495 和每版 Mojang 官方映射。Fabric 生产名为 intermediary，Loader 0.19.3。以官方 Fabric 启动配置和 Forge、NeoForge 官方安装器运行演示客户端。使用独立 Xorg、Mesa llvmpipe、OpenAL 空驱动。每个实例隔离游戏目录、HOME 与 JVM `-Duser.home`。以窗口事件操作实际按钮，截图并用临时 Java 观察工具在客户端线程读取控件、尺寸和选项。工具不修改字节码，不随包交付。

1. 对照 Mojang 清单下载并校验客户端，核对 `version.json` 和 `options.txt` 的数据版本。每版单独运行无 ProfileHub 的 Fabric 实例，经「选项 → 完成」保存，提取[独立样本](../common/src/test/resources/early)。只保留版本和 71 个原版键。按[逐键测试](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java)的独立分类核对 25、13、1、32 项。版本只取实际运行环境，七分类来源仍为未知。早期目标关闭旧版全量加载，模组适配保持禁用。
2. 在各实例 `mods/` 放入必要依赖和对应成品，核对 SHA-256。英语、跳过原版辅助功能欢迎页，首次不放引导标记。检查引导、跳过、唯一 Profiles 按钮，依次调整为 640×480、560×420 和 800×560，实际缩放分别为 2、1、2。经原版「完成」保存原件。每端各自创建无关文件和 36 份分页样例，下一页再返回。尝试大写 TRUE、截断 JSON、重复 gamma 及字符串 TRUE，均无可应用项。打开未改动的 [1.0 样例](../common/src/test/resources/profile-1.0.json)，检查非空详情、滚轮、End、Home 和 Esc。
3. 输入 `ztest` 并保存，取消删除。再次确认前替换同名文件，删除失败且新文件保留。重新打开菜单同名保存，再确认删除。核对共享原件、实例选项和空事务目录。保存 `initial`，对照本地选项检查七分类、全部原版值及三个空模组分类。
4. 从独立 1.21.5 Fabric 实例 A 只复制 `sender.json`。A 设亮度 0.65、音乐 0.75、自动跳跃关、视距 14、帧率上限 40、跳跃键 K。接收端设 0.5、0.25、开、8、30、J。取消全选、恢复推荐，进入确认后 Esc。推荐音乐及自动跳跃，手动加亮度。两次故障分别在确认前给来源追加换行、把目标设为只读。均拒绝且未退出，原件未变，无新清单。还原并重新预览，确认后退出。核对仅三个值改变，视距、帧率、按键、资源包等其余字节不变。
5. 重启核对内存中的视距、亮度、自动跳跃。原版「完成」后整个文件应与应用后相同，再导出 `back`，逐项核对七分类。检查上次结果，撤销确认页 Esc 后再核对磁盘。给亮度写入后续值 0.7，进入冲突二次确认，覆盖按钮起初禁用。Esc 保留冲突，重新确认覆盖并退出。核对 `IMPORT`、`UNDO` 均为 `SUCCESS`、`minecraftVersion` 正确、`undoOf` 指向原导入。只有 `options.txt` 在清单内，两份备份分别等于原件及冲突文件。再次启动，原版保存、撤销按钮禁用、结果页和正常退出后再比对原件、标记时间及无关文件。
6. 每个早期游戏版本取 Fabric 重启后的 `back` 交给 1.21.5 Fabric，手动只选帧率上限 40 → 30，保留视距 14。重复确认前故障、应用、重启、原版保存、再导出和冲突撤销。各链只复制指定 JSON。另在停止客户端后移开临时实例，在**原绝对路径**放入撤销前副本。早期端升到 1.21.5，1.21.5 端降到早期版。再在早期端只删除副本清单的 `minecraftVersion` 模拟旧格式。核对原版保存后的数据版本、结果页和禁用的撤销按钮。退出后目标与原版保存后字节相同，备份、共享库、标记和无关文件不变，最后放回临时原实例。

## 严格解析与打包

[2e28237](https://github.com/IsNotChangchengY/ProfileHub/commit/2e28237) 在游戏自带 Gson 2.10.1 的目标中使用 Shadow 9.4.3 单独重定位 Gson 2.11.0。仅处理 ProfileHub 和测试的临时源码副本。宿主类路径不升级。检查每个包内 223 个私有类的路径及字节汇总摘要、许可证、说明和调用方。1.21.4、1.21.5 使用宿主 2.11.0，26.3 继续用 2.14.0。三条路径继续严格解析，重复字段按原始路径标记，损坏来源不得产生部分预览。

初次目标试编译时版本设置晚于根项目创建游戏依赖，映射误取 1.21.5。在加载项目时设置精确目标，增加映射版本检查后重跑。1.21.1 单独编译还发现 `scrollAmount`、`setScrollAmount` 为 protected，最大偏移和列表滚动方法名不同，按接口分开 `ScrollText`。冷构建过程中修改源码目录导致缺类，重新配置解决。试过按需配置时 `transformProductionFabric` 报 `Cannot get MappingsProvider before it has been setup`，改用明确的平台集合。上述失败发生在启动前。

## 1.21.1 三端

[1c28fea](https://github.com/IsNotChangchengY/ProfileHub/commit/1c28fea)。数据版本 3955，资源格式 34，数据包格式 48。380 项 JUnit、三端静态检查、严格摘要校验通过。1.21.5 基线复核通过 380 项 JUnit 与 18 项交付测试。三个隔离反例测试覆盖遗漏严格类、替换解析器、混入宿主依赖、私有额外类、缺少说明、放宽游戏版本及错误资源格式。

| 依赖 | 成品 | SHA-256 |
| --- | --- | --- |
| API 0.116.19+1.21.1 | `ProfileHub-2.0.0+mc1.21.1-fabric.jar` | `8d71e60c1e04d6ee26650dc8e379d3c07c3242c82f76bafea14f7c93c230137a` |
| Forge 52.1.22 | `ProfileHub-2.0.0+mc1.21.1-forge.jar` | `f751e698bcda6b3c0a70bc43a8b9021694f9a85562fe84e89eb93450c3627031` |
| NeoForge 21.1.268 | `ProfileHub-2.0.0+mc1.21.1-neoforge.jar` | `d7abce5955e879e38b8d4fc715338d5ab23aee6b3bc29d075f732dde06ad7d37` |

三端分别通过步骤 2–5。Fabric 与 1.21.5 完成步骤 6。Forge 撤销后一次启动已到标题，观察工具未读到控件而超时。保留该次失败，同一实例原包重试，运行时为 8、开、0.5，原版保存及退出后均与原件逐字节一致。临时核对工具初版误要求只写原版设置的清单含 `platform`，已按真实格式复核，只有模组事务需要该字段。1.21.5 演示启动初次重复载入 ASM 9.10.1 和 9.6，在独立启动器按加载器优先合并类路径后重试通过，未改变模组依赖。

## 1.21.4 三端

[5d9c0d1](https://github.com/IsNotChangchengY/ProfileHub/commit/5d9c0d1)。数据版本 4189，资源格式 46，数据包格式 61。386 项 JUnit 通过。三端均使用游戏自带的严格模式和新版滚动接口，静态检查、目录复核和严格摘要校验通过。

| 依赖 | 成品 | SHA-256 |
| --- | --- | --- |
| API 0.119.4+1.21.4 | `ProfileHub-2.0.0+mc1.21.4-fabric.jar` | `c317694c4632869b0c2ee0225c06dc905fc249132d2fc0e6dae09aac8386716b` |
| Forge 54.1.22 | `ProfileHub-2.0.0+mc1.21.4-forge.jar` | `e4d19b8b94689e84bebb0dfd0172509475a459e69fbb3b7f2d3680bd01dd4103` |
| NeoForge 21.4.161 | `ProfileHub-2.0.0+mc1.21.4-neoforge.jar` | `13ff65cd01d3f051d758fab33fedbfaaf76390a180e610200f263bcc183ffb37` |

三端分别通过步骤 2–5。Fabric 与 1.21.5 双向完成步骤 6。导入时选中 3 项、保留 2 项、跳过 3 项，撤销重启后恢复原件。升级后数据版本为 4325，降级与缺版本清单用例为 4189，三个副本均无法从历史整份恢复。

## 1.21、1.21.2、1.21.3 的 Fabric

[dcd16c3](https://github.com/IsNotChangchengY/ProfileHub/commit/dcd16c3)。三个目标分别通过 502 项 JUnit、Fabric 构建、静态检查、暂存目录复核和严格校验。每个目标只生成一个包。在这三版的 Forge、NeoForge 上构造目标环境，校验均拒绝。

| 数据版本 · 资源 / 数据包格式 | Fabric API | 成品 | SHA-256 |
| --- | --- | --- | --- |
| 3953 · 34 / 48 | 0.102.0+1.21 | `ProfileHub-2.0.0+mc1.21-fabric.jar` | `e74564c6137a5268f7d286bba26e551a8cc7ced8d2d5a2433034ee52e23f4055` |
| 4080 · 42 / 57 | 0.106.1+1.21.2 | `ProfileHub-2.0.0+mc1.21.2-fabric.jar` | `6fd8896910cb1448ccf79d8a33f80d8fa0e8ac41ecaa53c658764442ea62724b` |
| 4082 · 42 / 57 | 0.114.1+1.21.3 | `ProfileHub-2.0.0+mc1.21.3-fabric.jar` | `fe17112e2c264fd8c2f1ad8d56f05d9849acd85831f8ccbd1af28004494f148c` |

1.21.2、1.21.3 首次编译找不到 `maxScrollAmount` 与 `refreshScrollAmount`。用 `javap -p` 核对各版映射包的 `AbstractScrollWidget` 和 `AbstractSelectionList`，确认两版仍用 `getMaxScrollAmount` 与 `clampScrollAmount`，改用同一早期适配后重跑。1.21.2 第一次同名保存时，自动化工具按已存在的同名按钮判断保存完成，过早读取到故意替换的 `{}`。停止后文件摘要与期望一致，实例原件未变，无事务。改为同时等待保存按钮禁用和文件替换完成，在新实例复测通过。三版均完成步骤 2–6。

## 配置与互读证据

- 对六个 1.21 系列映射包运行 `javap -p -c -classpath <jar> net.minecraft.client.Options`，比对选项初始化时的值域、枚举、默认值与编码。跳转地址差异不改变两个距离的判定。1.21 和 1.21.1 的 `ParticleStatus` 在 `net.minecraft.client`，后来位于 `net.minecraft.server.level`，逐版核对 ALL、DECREASED、MINIMAL 的值为 0、1、2。未将高对比度边框、闲置降帧等额外选项加入迁移清单。[71 键反例](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java)覆盖推荐、手动、保护和两侧非法值。没有逐键操作全部游戏滑块。
- [方向测试](../common/src/test/java/org/profilehub/importer/MultiVersionTest.java)覆盖已接入的七版之间 42 个有向组合，逐个核对两个独立实例、版本不匹配、选中和保留差异、撤销与旧清单。[目标测试](../common/src/test/java/org/profilehub/importer/EarlyVersionTest.java)另核对 9 组合、重复和冲突数据版本、旧版加载与模组拒绝。实际跨版客户端取各自 Fabric，Forge 与 NeoForge 也各自接收 1.21.5 的来源。
- 各次 1.21.5 对照端用 [1c28fea](https://github.com/IsNotChangchengY/ProfileHub/commit/1c28fea) 的 `ProfileHub-2.0.0+mc1.21.5-fabric.jar`，API 0.128.2+1.21.5，SHA-256 为 `37a28f2b0ecdb3884e33111fcf14d74cc4f532d7aac687679340cc678d33c070`。A 的 `sender` 为 `e3051e2d268f62`，早期九组的 `initial` 均为 `46cb11e90c0996`，重启后另存 `back` 均为 `1d46ca54937ced`。1.21.5 回传端只选 1 项，保留 1 项，跳过 3 项，另存为 `4ac91e9c52bae3`。这里及下表为 SHA-256 前缀，实际断言比较完整字节。
- 下表从两份事务备份以及应用后、冲突前的文件计算。每端撤销、再重启、原版保存后与第一列原件相同。冲突文件保存为撤销的保护副本。

| 实例 | 原件与恢复后 | 应用后 | 冲突文件 |
| --- | --- | --- | --- |
| 1.21.1 Fabric | `d74de926a7d152cc` | `37016a9e55a80598` | `6e2cfe0e3f3ed4bf` |
| 1.21.1 Forge、NeoForge | `792365c5aa9c49e1` | `0d871020a646980f` | `bffd598412488399` |
| 1.21.4 Fabric | `62d43d52347a0a37` | `f38c2b702336dddc` | `ebe972244bafd271` |
| 1.21.4 Forge、NeoForge | `a88971e4502d087e` | `adc83fbd92424ac2` | `3cebab4b3b022fdf` |
| 1.21 Fabric | `aad0e4877b8a4a7c` | `afb44e1b2b4be724` | `9b1cc864a97daf9e` |
| 1.21.2 Fabric | `233bcaeac5da4a7c` | `7e0e0ca138f62c42` | `f1a6a12a24678699` |
| 1.21.3 Fabric | `4503158d163bfac6` | `199f7097fdbdb4fe` | `1213e1ff4c3fa28c` |
| 1.21.5 Fabric 回传 | `66159c23e49f45a6` | `717f9a01c7733319` | `b5deb87e9f6028a3` |

## 故障与模组边界

1. **未完成记录**　在隔离实例的标题页把第一份成功导入清单的状态临时改为 `WRITING`，打开 Profiles、尝试选择来源。九组均不能撤销，选择来源只显示核对提示。原件和临时清单未被程序改写。取证后由测试工具放回原清单。最初在 1.21.1 Fabric、Forge 过早放入异常记录，启动提示先打开，工具等不到菜单。保留提示证据，将注入时机移到标题稳定后，两端复测通过。
2. **单文件回滚**　另开实例，仅提供 `{"accessibility":{"autoJump":"false"}}`，从开启切换到关闭。确认前用 Linux inotify 监听游戏目录，第一次收到 `options.txt` 的 `IN_MOVED_TO` 即在该实例 `profilehub/backups/` 下新建空的 `interrupted/`，模拟替换后发现另一条不完整历史。九组均显示失败且不退出，清单 `ROLLED_BACK`，目标状态 `RESTORED`。原件与备份逐字节一致，来源、无关文件、标记和外部新增目录均保留。多目标逆序回滚、回滚冲突与回滚本身失败另由[事务测试](../common/src/test/java/org/profilehub/importer/ImportTransactionTest.java)注入。
3. **真实模组**　每组单独启动，让对应模组自行创建文件。选取原来的布尔值取反或将线程数 0 改为 2，与 `autoJump:false` 一起放入来源。全选后只有一项可用。应用退出，清单仅列 `options.txt` 且跳过 1 项。模组文件与应用前字节相同。Forge 没有支持的适配，未装这些模组。仅沿用 1.21.5 的 [SI-5 正向实测](compatibility.md#si-5-可选模组适配)，没有把五个组合扩展到早期版本。

| 目标和模组 | 版本与 Modrinth 文件 | JAR SHA-1 |
| --- | --- | --- |
| 1.21、1.21.1 Fabric · Mod Menu | [11.0.5](https://modrinth.com/mod/modmenu/version/6lgOkclV) | `2321d890a25b5985eba576d7cd8fe9a9c136e33d` |
| 1.21.2、1.21.3 Fabric · Mod Menu | [12.0.1](https://modrinth.com/mod/modmenu/version/fzwJOLlA) | `32a4d57de36fb741d69676c158bcca1888ade384` |
| 1.21.4 Fabric · Mod Menu | [13.0.4](https://modrinth.com/mod/modmenu/version/qEKKsTqd) | `b5d816f6df9ffb9af8f9c2b43dfb15d9bbfcf400` |
| 1.21.1 NeoForge · Sodium | [0.8.15+mc1.21.1](https://modrinth.com/mod/sodium/version/npJ9iftz) | `68c5a80d9b4d9a11ff585862cc2ad4b5d44f1d2e` |
| 1.21.4 NeoForge · Sodium | [0.6.13+mc1.21.4](https://modrinth.com/mod/sodium/version/XgEfENfn) | `3983693715e20e3c1c9294a034b5b6b56215a7ec` |

## 构建复核与未测项

在 [dcd16c3](https://github.com/IsNotChangchengY/ProfileHub/commit/dcd16c3) 复核[早期和常规入口](build-and-delivery.md#mv-3-早期版本复核)及 [26.3 独立入口](build-and-delivery.md#mv-1-双版本复核)。早期 5 版和 1.21.5 各 502 项 JUnit，Java 21 和 Java 25 各 488 项核心测试，均无失败、错误或跳过。26.3 使用 Temurin 25.0.5.1+2、Gradle 9.7.1、Loom no-remap 1.17.495、Fabric Loader 0.20.1、API 0.170.0+26.3、Forge 66.1.13、NeoForge 26.3.0.119。通过三端构建、8 项交付测试、暂存、目录复核与严格校验，未重跑 26.3 客户端。

- 互读复现时用 JDK 21 将 `legacy-fabric/src/main/java/org/profilehub/parser/*.java` 编译到仓库外临时目录。按不同解析器分别启动 JVM，类路径只放当前成品或该临时目录、SLF4J 和对应宿主 Gson。在临时目录逐份执行 `OptionsParser.saveToJson(OptionsParser.loadFromJson(input), output)`，用 `Files.mismatch(input, output) == -1` 核对。输入包括旧 1.0 样例、九端各两份 `initial` 和 `back`、一份 `sender` 及五份 1.21.5 回传另存。旧解析器、九个分步实测包和 1.21.5 对照端、复核构建的九个包及 1.21.5 Fabric 各通过 25 份，未修改旧版工程。
- 按版本分步加入目标后，1.21.1、1.21.4、1.21.5 三端用 `--offline --rerun-tasks` 重新构建。逐项解包与各自前一批产物对比，只有 `ImportEnvironment.class` 变化，增加了其余目标与平台限制。下表为复核构建，前文则保留各轮实测原包。其余三个 Fabric 包与上表相同。

| 复核成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.1-fabric.jar` | `0bd8d7c015b4a67bdd78db9f61a1570872f006dc5605a4f32d033f338965a9aa` |
| `ProfileHub-2.0.0+mc1.21.1-forge.jar` | `0273babe5e85df4491994db4ef47dcefe331a1f92a106b377c6ab639a9f12366` |
| `ProfileHub-2.0.0+mc1.21.1-neoforge.jar` | `1931b3356b0961c1f0c6ff0a4bb456ab3d08e39a79f61d610e33b57b88d284e5` |
| `ProfileHub-2.0.0+mc1.21.4-fabric.jar` | `b30a2153695cd07366b8f6b342aaf085203e5d0637d3e43f8700ac2b8f9a9599` |
| `ProfileHub-2.0.0+mc1.21.4-forge.jar` | `d98160e212b49c6fca132ef66aa6daf1fac70e746cd4e2cfb1ac3caada253020` |
| `ProfileHub-2.0.0+mc1.21.4-neoforge.jar` | `c685bca1d964b42f1f3bc05bcf9aa9420c62296e381ac4a7331b8539d16ab131` |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `63c2911f1b70f1b26adc467e88a1cc4e3c3638f187e0e4a094f8406695703f23` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `d7f05ca960a5c4136fa6f7e5e68a1145764fd1abd6aa7565b330728dee699aa4` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `b6bea7b63a00d0a1cf7485e80ff7ecf2208c8e73d01c5290024f39d7a5613f82` |
| `ProfileHub-2.0.0+mc26.3-fabric.jar` | `951f65e414d78295b3484e2db36099cbeb41d05a5d9079fcae155fc2d692ef57` |
| `ProfileHub-2.0.0+mc26.3-forge.jar` | `3f82eb02d8107f0468a1d0d29dbf1e823a7b9b4334647ed942a60c63b7609bcd` |
| `ProfileHub-2.0.0+mc26.3-neoforge.jar` | `2bc01be42e8ba840a5763de52d1a620f82f970628ac34fff4017d2e6ce7c5a78` |

常规交付测试 18 项、早期隔离反例 3 项通过。26.3 仍为独立试验目标。沿用分支工作流的 1.21.5 三端范围，不合并、不打标签、不发布。

本轮仅准备菜单所需资源。演示账号属性、公钥和更新查询失败，日志中有 `programmer_art` 和 `high_contrast` 元数据缺失。未实测 Windows、联机、完整资源包与整合包、实体音频、触屏或其他显卡。SI-6 一次 NeoForge 早期窗口异常仍待查。全矩阵同提交回归安排在 MV-7，统一交付与远端逐包比对归入 MV-8。下次从 [MV-4](multi-version.md#mv-4-交接) 开始。
