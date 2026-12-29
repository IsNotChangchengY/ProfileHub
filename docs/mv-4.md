# MV-4 较新的 1.21 客户端实测

[路线与完成条件](multi-version.md#mv-4-交接) · [构建与核验](build-and-delivery.md#mv-4-较新版本复核) · [目标规则](import-rules.md#mv-4-较新目标)

2026-12-29（UTC），从 `refactor/architectury-1.21.5` 的 [d32d0cb](https://github.com/IsNotChangchengY/ProfileHub/commit/d32d0cb) 和成功的 [Actions #19](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/52300781958) 接手。以下均为 ProfileHub 2.0.0 分支测试品。常规交付仍只有 1.21.5，27 个候选和 SI-5 的五个模组组合不变。

## 环境与复现

Debian 13 x86_64，2 核、8 GiB。OpenJDK 21.0.13，Gradle Wrapper 9.6.1，Architectury Plugin 3.5.170，Loom 1.17.495。逐版使用 Mojang 官方映射，Fabric 生产名为 intermediary，Loader 0.19.3。用官方 Fabric 启动配置和 Forge、NeoForge 安装器运行演示客户端。Xorg dummy、Mesa llvmpipe、OpenAL 空驱动。每次隔离游戏目录、HOME 及 JVM `-Duser.home`。通过 X11 键鼠操作实际窗口，截取画面，临时 Java 观察器仅在客户端线程读取控件、滚动位置和原版选项，不改字节码，不进成品。

1. 按 Mojang 清单的 SHA-1 校验客户端与映射，核对包内 `version.json`、运行时版本和宿主 Gson。无 ProfileHub 实例用英语、`onboardAccessibility:false`、缩放 2、帧率 30。点「Options… → Done」，从原版保存结果提取[独立样本](../common/src/test/resources/recent)，仅保留数据版本和七分类识别的原版键。另用 `javap -p -c -classpath <映射包> net.minecraft.client.Options` 对照初始化、上下限和序列化。
2. 逐组将依赖和对应成品放入空实例的 `mods/`，逐字节对照并记录 SHA-256。无引导标记，首次启动后跳过。标题页点唯一的 Profiles。准备 36 份分页配置、旧 [1.0 样例](../common/src/test/resources/profile-1.0.json)、截断 JSON、大写 TRUE、重复 gamma、字符串 TRUE 和超长无效值。核对翻页返回、边框和中文。选择旧样例打开非空详情，核对鼠标、键盘、折叠、筛选和滚动。验证损坏项无法应用。输入 `ztest` 保存，取消删除，再确认前用 `{}` 替换同名文件。删除应失败并保留替换文件。重新同名保存，确认删除，另存 `initial`。
3. 独立 1.21.5 Fabric 发送端设亮度 0.65、音乐 0.75、自动跳跃关、视距 14、帧率 40、跳跃键 K。接收端分别为 0.5、0.25、开、8、30、J。只复制发送端导出的 `sender.json`。取消全选、恢复推荐音乐和自动跳跃，手动勾选亮度。确认页取消和 Esc，分别向来源追加换行、将选项改为只读再确认。每次确认失败后核对程序未退出、未建事务、原件未变。还原后重新打开预览并确认，退出后比较整个文件，只允许三处改变。
4. 重启核对内存并用原版「完成」保存，逐字节比对，另存 `back`，核对七分类。查看上次结果、撤销确认后 Esc，留存撤销前快照。把亮度改为 0.7 模拟冲突。继续核对时覆盖按钮起初禁用，Esc 应保留冲突。重新确认覆盖后退出。核对两个清单的目标、版本、状态、关联和备份字节。再启动、原版保存、查看结果和退出，复查原件、引导标记及无关配置。
5. 在全新 1.21.5 Fabric 实例接收新版 Fabric 的 `back`，手选帧率 40 → 30，保留视距 14 和 K，重复上面的失败、重启、另存和冲突撤销。把两端的成功导入快照各复制回对应的原临时路径，分别切换到另一版本，另测同版本无 `minecraftVersion` 的旧清单。先让原版保存，记录此时的选项，打开「上次结果」，检查提示和撤销按钮，退出后检查选项、共享库和整棵备份树。
6. 对主链的已撤销实例，把历史 IMPORT 清单在测试期间改为 `WRITING`，验证列表与预览阻断后还原测试夹具。独立实例只选自动跳跃，在首个 `options.txt` 原子替换的文件事件后建立残缺备份目录，核对失败页面、清单及恢复结果。模组实例加入真实 JSON 的相反值，点「全部选择」，检查只有原版项被选，应用后复核备份和模组配置。
7. 两个独立实例分别使用 1.0 样例和只含 `video.renderDistance="24"` 的七分类输入。从 8 出发，取消全部后只选距离，应用退出、重启读内存、原版保存、再导出，核对只有目标行变化，来源和备份保持原件。

## 1.21.8 三端

[17926e6](https://github.com/IsNotChangchengY/ProfileHub/commit/17926e6c71667d5e2ca7a814fb3465925d6efe31)。资源包 64，数据包 81，选项数据版本 4440，宿主 Gson 2.11.0。Fabric、Forge、NeoForge 原版保存各 148 行，原件 SHA-256 前 16 位依次为 `85169e00d0d40bae`、`529e976eb45f1328`、`529e976eb45f1328`。三端均识别 71 键。对比 1.21.5 的选项初始化和原版保存，新增的 `cloudRange`、`musicFrequency`、`showNowPlayingToast` 和 `key_key.quickActions` 只保留本地。版本读取改为 `WorldVersion.name()`，标题提示改为 `setTooltipForNextFrame`，文字调用返回 void，Forge 订阅 `ClientTickEvent.Post.BUS`。

| 平台及依赖 | 成品 | SHA-256 |
| --- | --- | --- |
| Fabric API 0.136.1+1.21.8 | `ProfileHub-2.0.0+mc1.21.8-fabric.jar` | `91904374a6b883522ac72b3cd3d8364f595708884202320712748381535d08af` |
| Forge 58.1.26 | `ProfileHub-2.0.0+mc1.21.8-forge.jar` | `6a7a4319adc846fea4d12f09a5d96408611d0ee92089b282947c7a0d81b0931f` |
| NeoForge 21.8.57 | `ProfileHub-2.0.0+mc1.21.8-neoforge.jar` | `9f98d67d6d7a521bbf5f33edc189abd4bdf24baea0fa296c36f7bc180131a61f` |

首次构建时给已配置的工程补源目录，需重新加载配置才能识别 `GameApi`。随后 Forge 找不到 `Minecraft.getInstance()`。不同工作树并发构建 1.21.5 和 1.21.8，共用了同一 Loom 官方映射坐标，Forge 的基础映射仍是 1.21.5 的 `fqq/Q`。仅重新生成映射后，已打补丁的旧缓存仍露出 `m_91087_`。隔离本次生成的 Forge 映射、迁移记录、补丁结果和命名包，离线重建缺 `downloadClientMappings`，联网串行重建恢复 `fue/R`，实际命名包有 `getInstance()`。三端成品通过 523 项 JUnit、静态检查、严格摘要及目录复核。三组临时串包、调用和资源反例均通过。

### 1.21.8 原件与结果

下表和后续各表的短摘要均为 SHA-256 前 16 位。原件取自首次原版「完成」之后，冲突列为撤销前的保护副本。正向保留帧率 30 和视距 8，反向保留视距 14。每次撤销后应与第一列原件完全相同。

| 接收端 | 原件 | 导入后 | 冲突 | 选 / 留 / 同 / 跳 | 首次导出 → 重启另存 |
| --- | --- | --- | --- | --- | --- |
| Fabric | `41014f2db7a6d668` | `b931c35f613acbfd` | `c3b1df01327285b5` | 3 / 2 / 62 / 4 | `46cb11e90c0996fe` → `1d46ca54937cedd8` |
| Forge | `9c1ca99d51377e22` | `aea586b15c8f8096` | `f6c2505c3483e34a` | 3 / 2 / 62 / 4 | 同上 |
| NeoForge | `9c1ca99d51377e22` | `aea586b15c8f8096` | `f6c2505c3483e34a` | 3 / 2 / 62 / 4 | 同上 |
| 返回 1.21.5 Fabric | `66159c23e49f45a6` | `717f9a01c7733319` | `b5deb87e9f6028a3` | 1 / 1 / 65 / 4 | 另存 `4ac91e9c52bae363` |

- 三端以 71 键导出，旧样例显示 3 / 1 / 1 / 7。正反向主链跳过 `directionalAudio`、`touchscreen`（能力未知）、`highContrast`（受保护）和 `lang`（首轮精简资源缺原版外置 `pack.mcmeta`，语言不可用）。
- Fabric 降级首次断言把 1.21.5 自己的旧版入口当成错误。改为检查实际运行版本，用原快照重测，降级、升级及同版旧清单均显示「游戏版本不同或未知」，无法撤销。版本切换后原版重存的版本分别为 4325、4440，随后文件、备份和库未改。
- 三端 640×480 的列表滚轮与 End 偏移为 44、266，长文本为 27、250。Home 回到 0。三种尺寸实得逻辑宽高 320×240、560×420、400×280。逐项检查按钮矩形、标题入口、分页和详情，`renderDistance` 当前值 8，配置值 12。列表边框、勾选框、标题提示和中文文字可见。
- 三端主链 IMPORT 和 UNDO 均成功并正确关联，重启、原版保存、导出和撤销字节检查通过。来源变化、只读、未完成记录均阻断，替换后故障三端均停在游戏内，`ROLLED_BACK` / `RESTORED`。真实 [Mod Menu 15.0.2](https://modrinth.com/mod/modmenu/version/ku5NivOP) 和 [NeoForge Sodium 0.7.3](https://modrinth.com/mod/sodium/version/q6wdZywr) 各跳过一个未验证字段，仅备份及修改原版自动跳跃。Forge 没有 SI-5 适配组合。
- 从 Mojang 资源索引补齐外置 `pack.mcmeta` 后另开三个实例，独立预览 `en_us` → `zh_cn` 均为可选，随后取消，不测试语言切换。第一次把语言样例放进已经打开的菜单，列表尚未刷新，改为进菜单前放入。
- 8 → 12 和 8 → 24 六组均通过重启、内存读取、原版保存和另存检查。Fabric 写后摘要分别为 `03575b2da286701a`、`99320d53bf192b76`，Forge、NeoForge 均为 `df18803dae8ac4a7`、`ead6c1d436e34524`。1.0、1.21.5 和 1.21.8 三端的五套解析器各通过 15 份七分类字节往返。

## 1.21.11 三端

[0bd8dee](https://github.com/IsNotChangchengY/ProfileHub/commit/0bd8deea1a4ce984e7ae93f6742edc172ae5a22d)。资源包 75.0，数据包 94.1，选项数据版本 4671，宿主 Gson 2.13.2。三个无 ProfileHub 实例各保存 185 行，原件均为 `bb0ec506ad1574b1`，逐键对照[样本](../common/src/test/resources/recent/1.21.11.txt)的 70 个原版键。首次启动输入包含缩放和引导设置，原版保存后是 `custom`。另明确输入图形预设，避免把首次保存值当成所有实例的默认值。

| 原版 Fabric 输入 | 首次启动内存与保存 | 再次指定距离并重启、保存 |
| --- | --- | --- |
| `graphicsPreset:"fancy"`，视距 14、模拟距离 10 | FANCY，16、12 | FANCY，16、12 |
| `graphicsPreset:"custom"`，视距 14、模拟距离 10 | CUSTOM，14、10 | CUSTOM，14、10 |

1.21.11 不转换 `graphicsMode`，保留本地预设。导出 70 键，按[已验证的 20 键](import-rules.md#mv-4-较新目标)进行选择性导入。预览与确认分别核对内存和磁盘。两者均为自定义才可导入距离。正向及两个独立距离实例显式使用 `graphicsPreset:"custom"`。

- [公共预览](../common/src/main/java/org/profilehub/client/gui/PreviewList.java)继续管理分组、勾选、折叠、详情与导航。按目标选择[旧参数](../common/src/keys/java/org/profilehub/client/gui)或[事件对象](../common/src/events/java/org/profilehub/client/gui)。新版行内容区域由原版提供，标题居中使用整个列表的宽度。Fabric 的边框调用为 `method_73198`，1.21.8 为 `method_49601`。
- 在首次 Gradle 配置之后新增了源目录，最初找不到 `ListInput` 和 `TextInputScreen`。加载新配置后发现 `MultiLineLabel.renderCentered` 已移除。改用 `Font.split` 和 `drawCenteredString` 逐行绘制短文本，长内容保留原版滚动控件。
- 首轮脚本按首屏定位亮度，新版预览还会列出未验证项，亮度实际位于第 13 行。未确认写入，三端退出测试后核对原件和备份目录，再启动同一实例，按滚动偏移定位目标行。

| 平台及依赖 | 成品 | SHA-256 |
| --- | --- | --- |
| Fabric API 0.141.7+1.21.11 | `ProfileHub-2.0.0+mc1.21.11-fabric.jar` | `f98c4d830c3d735c0a38cb2554fd9a17c8544957a9ec9afde84305672f7897ee` |
| Forge 61.2.6 | `ProfileHub-2.0.0+mc1.21.11-forge.jar` | `d0d0c9f0d71a6966d6e2bf99259e78ce85f404d9232ed032463df73a0ef362fe` |
| NeoForge 21.11.48 | `ProfileHub-2.0.0+mc1.21.11-neoforge.jar` | `48d08fa8b8f0646aa59fbc29e1325e21ef5e50310964f153c2d2be06bff69ac2` |

### 1.21.11 原件与结果

三个实例都能从唯一的标题按钮打开列表。36 个分页占位项加上来源和反例，640×480、560×420、800×560 分别为 3、1、2 页。可翻页的尺寸均前进再返回。640×480 旧样例显示 4 / 1 / 0 / 7。视距行显示 8 → 12，详情非空。

Forge 和 NeoForge 的自动输入曾在滚动未结束时点到相邻的帧率或过期的 `graphicsMode` 详情。测试停止时没有事务，逐字节核对来源与原件。将自动输入改为等待 18 个滚轮步长的偏移全部生效（198）再操作，确认前检查具体键的勾选状态。此项只改临时测试脚本。

| 接收端 | 原件 | 导入后 | 冲突 | 选 / 留 / 同 / 跳 | 首次导出 → 重启另存 |
| --- | --- | --- | --- | --- | --- |
| Fabric | `b8f38708b625a816` | `c82db533546028c3` | `ae5b3e57cad07e83` | 3 / 2 / 15 / 51 | `f278307267a1e916` → `1ac6fc22d46ea643` |
| Forge | `b8f38708b625a816` | `c82db533546028c3` | `ae5b3e57cad07e83` | 3 / 2 / 15 / 51 | 同上 |
| NeoForge | `b8f38708b625a816` | `c82db533546028c3` | `ae5b3e57cad07e83` | 3 / 2 / 15 / 51 | 同上 |
| 返回 1.21.5 Fabric | `66159c23e49f45a6` | `717f9a01c7733319` | `b5deb87e9f6028a3` | 1 / 1 / 65 / 3 | 另存 `4ac91e9c52bae363` |

三端列表滚轮和 End 后的偏移分别是 44、288，长文本为 27、250。Home 回到 0。推荐音乐和自动跳跃，手选亮度，保留帧率 30、视距 8。51 个跳过项包括目标缺少的 `graphicsMode`。标记、跳跃键 J、资源包及无关配置保持本地。来源或权限发生变化后确认失败，都未建立事务。正常导入后重新启动，内存与原版保存值一致。冲突取消、覆盖并退出、再次启动后恢复原件、查看已撤销结果及未完成记录阻断均通过。三组 IMPORT 和 UNDO 均为 SUCCESS，关联正确，备份分别等于原件与冲突文件。

- Fabric 往返只复制七分类 JSON，返回 1.21.5 时 `graphicsMode` 不在来源中，未推断或补写。帧率 40 → 30，视距仍为 14。重启、原版保存、再次导出和冲突撤销通过。两个成功导入快照互换运行版本，再测同版旧清单，均拒绝恢复。原版保存后的版本为 4325 或 4671，复查备份树、选项、标记和共享库无变化。
- 三端首个目标替换后故障均为 `ROLLED_BACK` / `RESTORED`，客户端未自动退出。真实 [Mod Menu 17.0.1](https://modrinth.com/mod/modmenu/version/cLkYaVuL) 和 [NeoForge Sodium 0.8.15](https://modrinth.com/mod/sodium/version/F0YAC5tk) 分别跳过 `compact_list` 和 `performance.chunk_builder_threads`，原因均为 `UNVERIFIED_VERSION`。配置原件不变，成功事务只有 `options.txt`。Forge 无对应的 SI-5 组合。
- 第一次 Sodium 测试中，观察器线程在窗口初始化期间反射查询游戏类，触发 Sodium 的 `NvidiaWorkarounds` 类加载错误。游戏仍进入引导页，正常退出，未测试写入。临时观察器改用游戏的类加载器，等待标题类加载后再读。独立实例用相同成品和相同 Sodium 复测通过，未复现该错误。

### 1.21.11 距离专项

| 三端各自测试 | 内存 / 磁盘 | 结果 |
| --- | --- | --- |
| 旧样例 8 → 12 | CUSTOM / `"custom"` | 首次确认后只改视距，写后 `0d9dad634c4c359e` |
| 独立来源 8 → 24 | CUSTOM / `"custom"` | 首次确认后只改视距，写后 `08ba671a8bd76d8f` |
| 旧样例，临时改磁盘预设 | CUSTOM / `"fancy"` | 视距行显示 GRAPHICS_PRESET，取消后文件不变 |
| 来源视距 8、模拟距离 10 | FANCY / `"fancy"` | 两行均不可选，详情提示需自定义，未写入 |
| 同上，仅把磁盘改回自定义 | FANCY / `"custom"` | 两行仍不可选，退出前还原测试输入，原件 `fea9c567ee1b3aa9` |

六次成功写入的备份均为 `b8f38708b625a816`，重启后从内存、原版保存及再导出三处核对目标距离。所有拒绝场景均未建立事务。没有在游戏中迁移预设或单独勾选模拟距离。缺失、重复、未加引号及确认前能力变化另由[事务测试](../common/src/test/java/org/profilehub/importer/MultiVersionTest.java)覆盖。

## 同一代码提交复核

[0bd8dee](https://github.com/IsNotChangchengY/ProfileHub/commit/0bd8deea1a4ce984e7ae93f6742edc172ae5a22d) 的生产代码和测试基准如下。后续文档变更不参与打包。初始接手时先跑 `sh gradlew -p core test` 及常规构建，分别为 488 和 502 项，1.21.5 三个原始摘要与 [MV-3 末次记录](mv-3.md)一致。两条互通链固定使用 [17926e6](https://github.com/IsNotChangchengY/ProfileHub/commit/17926e6c71667d5e2ca7a814fb3465925d6efe31) 时的 1.21.5 Fabric 对照包 `88e9e1b16e4e9a22978b922a1864c1e86097e2b69325094f18e8a5a2ccf3ecb2`，发送端 JSON 为 `e3051e2d268f62d7a6a84075890465514b384d42f09e039fe07ced101290c4f6`。首份发送端输入遗漏 `version`，原版数据迁移无法处理键名，已弃用该实例，补 4325 后重新生成。

- 复现命令见[常规构建](build-and-delivery.md)与[较新版本复核](build-and-delivery.md#mv-4-较新版本复核)。Java 21 独立核心 532 项，1.21.5、1.21.8、1.21.11 每版 546 项 JUnit，均无失败、错误或跳过。含[九目标 72 个有向组合](../common/src/test/java/org/profilehub/importer/MultiVersionTest.java)、[逐键规则](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java)及[新增键和模组隔离](../common/src/test/java/org/profilehub/importer/RecentVersionTest.java)。有向组合使用临时目录和构造的选项样例，与真实客户端分开计数。
- 三版九个包均通过成品静态检查、暂存、严格 SHA-256 和目录复核。1.21.8、1.21.5 在依赖齐备后串行离线重建。常规交付 [18 项测试](../scripts/test_delivery.py)与[较新目标 4 组反例](../scripts/verify_recent_test.py)均通过。反例覆盖串版、错误资源格式、Forge 事件总线、键鼠、列表行、边框、预览和详情文字。
- 用 JDK 21 的 `javac` 将 1.0 解析器源码只读编译到仓库外。分别将旧解析器目录或每个测试 JAR 与对应 Gson、SLF4J 放入独立 JVM 的类路径。针对 1.0 样例、发送端、三端首次与重启导出、返回端以及六个距离导出，逐份执行 `OptionsParser.loadFromJson`、`saveToJson` 和 `Files.mismatch`，期望为 -1。未改动旧工程。
- 1.21.11 摘要见上表。共用的选择列表和短文本绘制更新后，1.21.8 和 1.21.5 成品字节发生变化，最终摘要如下。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.8-fabric.jar` | `6b89545fd77bdf44a5ee848329508718821587f4dc8a9295e096dccbd88ad735` |
| `ProfileHub-2.0.0+mc1.21.8-forge.jar` | `fb62bbe75e72af5c1c3b86a059717b5fd5f4a4802df353c51255c889203b9893` |
| `ProfileHub-2.0.0+mc1.21.8-neoforge.jar` | `0774723275e473c4f6736fdd4050c2fc5536e140886e22f6be56759de2238965` |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `db9c300cdec03f67a67711ce4b5e6d6881f84acf7e53b32b37c5e04e4d08e979` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `3465c3c68fd3a4615e50227e3eaf36f1186e11a8a47887538acbae1b2b9211ca` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `403f62652d9fc1148a7ac759dcc21e3a8b372e997bdb40aba47cc745849162b6` |

两版各 15 份样本均通过最终八套解析器的逐字节往返核对（1.0、1.21.5 Fabric 和 MV-4 六份最终 JAR）。两版返回链各另存一份 1.21.5 七分类，摘要相同。旧解析器编译输出、观察器及游戏实例均在仓库外。

### 最终成品客户端复测

- 上表的 1.21.8 三端和 1.21.5 Fabric 使用空实例重跑步骤 2 至 4 及未完成记录阻断。三尺寸、唯一入口、保存、分页、非空详情、滚动、失效来源、只读、确认、重启、原版保存、再导出、冲突撤销和再次重启均通过。选中 3、保留 2、相同 63、跳过 3。补齐外置语言元数据后，`en_us` 归入相同，旧样例的 `zh_cn` 变为可选。
- 1.21.8 各端的原件、导入后、冲突、首次导出及重启另存摘要均与首轮表格相符。1.21.5 Fabric 对照原件 `ef80bf1cc466cfa6`，导入后 `1c93df6088680752`，冲突 `09a1477b3029f04e`，首次导出和重启另存分别为 `46cb11e90c0996fe` 和 `1d46ca54937cedd8`。对照仍显示其原有旧版入口，未执行全量加载。
- 首次汇总比对在 Fabric 客户端完成启动前进行，运行中读数与原件不一致。四组都以撤销后原版「完成」、退出且进程返回 0 为终点。重新核对清单、备份原件、导入快照、冲突副本和最终字节均通过。

## 复核边界

- 分阶段成品验收。首轮 1.21.8 记录包含独立距离、模组、故障注入和双向传递，后续共用界面变更的重建包复测主链。1.21.5 的 Forge、NeoForge 在本轮仅做构建、单元和交付检查。未把首轮结果当成所有版本同一提交的完整验收。MV-7 再从同一提交验证全部候选与多跳链路，MV-8 再做全矩阵干净源码离线构建和远端回下载比对。
- 仅覆盖 Linux 菜单与上述目标、字段和输入。使用菜单相关资源。虚拟 X11 有 `Standard cursor shape unavailable` 日志，点击、滚动与键盘操作有实际响应。演示账号有用户属性、Realms、更新查询等外部服务错误。未验证联机、世界内效果、实体音频、完整整合包、触屏、Windows 或所有硬件。仍需追踪 SI-6 的 NeoForge 早期窗口异常。
- 下一步按 [MV-5 交接](multi-version.md#mv-5-交接)测试 26.3 三端。未扩大常规交付、模组白名单或正式版范围。
