# Architectury 三加载器迁移

[返回路线图](README.md) · [兼容性与验收](compatibility.md)

P1 至 P8 的目标版本统一为 **2.0.0**。后续 [P9 多版本兼容](multi-version.md)沿用这一版本号。下文按开发阶段记录当时的实现和测试结果，早期测试包的历史版本名照录。

**第一阶段目标**是在 Minecraft 1.21.5 上，用一份公共代码生成 Fabric、Forge、NeoForge 三个独立客户端 JAR。每个实例只安装对应平台的一个包。保持 1.0 的配置可读、共享目录不变、服务端无需安装。

## P0 已验证的边界

独立最小工程使用下表组合完成了在线构建和 `--offline --rerun-tasks` 重建。每个包都检查了平台入口、公共类、客户端 Mixin 声明、`TitleScreen.init` 与 `render` 注入目标、`GuiGraphics.guiWidth()` 调用及跨加载器引用。还对照了三套开发依赖中的 11 个客户端成员签名。

这些是小模组的编译和静态检查。当时尚未启动三个客户端，独立工程也未纳入本仓库。现有 Fabric 1.0 的实测结果不能沿用到新包。

| 项目 | 首轮沿用的版本或设置 |
| --- | --- |
| 游戏 / Java / Gradle Wrapper | 1.21.5 / JDK 21 / 9.6.1 |
| Architectury Gradle Plugin | `architectury-plugin` 3.5.170 |
| Architectury Loom | `dev.architectury.loom` 1.17.495 |
| 开发映射 | `loom.officialMojangMappings()` |
| Fabric | Loader 0.19.3。原项目依赖 Fabric API `0.128.2+1.21.5` |
| Forge | `net.minecraftforge:forge:1.21.5-55.1.18` |
| NeoForge | `net.neoforged:neoforge:21.5.101` |

**运行时依赖决策**：[Architectury API 的 1.21.5 构建配置](https://github.com/architectury/architectury-api/blob/1.21.5/settings.gradle)只启用 Fabric 和 NeoForge。使用 Architectury Plugin 和 Loom 组织构建，各端走原生入口，公共业务代码不依赖 Architectury API。独立工程只用了 Fabric Loader 入口。原模组仍通过 Fabric API 注册客户端 tick，P1 的 Fabric 模块保留这个依赖。

## P1 四模块构建

迁移分支为 `refactor/architectury-1.21.5`。原 Fabric 1.0 工程放在 [legacy-fabric](../legacy-fabric)，由同一个 Wrapper 单独构建，未加入根项目。可用 `sh gradlew -p legacy-fabric build` 重建含版本声明修正的旧版。需要最初发布的源码时使用标签 `ph1.0+mc1.21`。

- [settings.gradle](../settings.gradle) 注册四个模块并配置插件仓库。[gradle.properties](../gradle.properties) 集中锁定版本。[根构建脚本](../build.gradle) 统一配置 JDK 21、Architectury、Loom、Minecraft 与 Mojmap。
- [common](../common) 提供 `ProfileHubClient.initialize()`、图标和客户端 `TitleScreenMixin`。标题初始化后的首帧记录 GUI 宽度到调试日志，不创建配置或引导标记。Fabric Loader 提供编译所需的 Mixin 类型，公共 Java 代码不引用加载器类。
- [fabric](../fabric)、[forge](../forge)、[neoforge](../neoforge) 各自提供原生入口。两个 Forge 模块分别声明 `loom.platform`。NeoForge 模块还要在项目依赖仓库中声明 NeoForge Maven，仅配置插件仓库无法解析 `net.neoforged:neoforge`。

| 平台 | 客户端入口 | 元数据及 Mixin 注册 | 发行映射 |
| --- | --- | --- | --- |
| Fabric | `ClientModInitializer` | `fabric.mod.json` 的 `environment: client`、`entrypoints.client`、`mixins` | intermediary |
| Forge | `net.minecraftforge.fml.common.Mod`，按客户端发行侧初始化 | `META-INF/mods.toml` 设 `clientSideOnly=true`，Loom `forge.mixinConfig` 写入清单 `MixinConfigs` | Mojang |
| NeoForge | `net.neoforged.fml.common.Mod`，`dist=Dist.CLIENT` | `META-INF/neoforge.mods.toml` 中声明 `[[mixins]]` 和 `config` | Mojang |

### 如何把 common 装入发行包

开发时将 `:common` 的 `namedElements` 非传递地接入各端的编译、运行及 `developmentFabric`、`developmentForge` 或 `developmentNeoForge` 配置。打包时使用对应的 `transformProductionFabric`、`transformProductionForge`、`transformProductionNeoForge` 输出。[三端共享的打包脚本](../gradle/platform.gradle)通过 Gradle 的 `zipTree` 将该输出合入平台 `jar`，排除公共清单和 `architectury.common.json`，再由该端的 `remapJar` 处理。不要向玩家另发 common 包。

Forge 55.1.18 的开发流水线会出现 SRG 中间文件，最终运行名称为 Mojang。检查最终产物而非中间缓存。参见 [Forge 版本说明](https://maven.minecraftforge.net/net/minecraftforge/forge/1.21.5-55.1.18/forge-1.21.5-55.1.18-changelog.txt) 和 [Loom Mixin 文档](https://docs.architectury.dev/loom/mixins)。

[common 的构建脚本](../common/build.gradle) 设置 `injectInjectables = false`。三端使用原生入口，无需生成 `PlatformMethods`。默认生成的类名包含每次检出独有的标识，导致不同工作目录的 JAR 校验值不同。关闭后保留各平台的转换和 Mixin 重映射。

**P1 验收已通过。** 三端最小包均完成构建、离线重建和静态检查，旧工程也可独立构建。`1.0.0-dev.p1` 只标记迁移阶段，新包尚无配置读写及菜单，未启动游戏客户端。详见[构建记录](compatibility.md#p1-三端测试包)。

## P2 共享配置

[OptionsParser 和 OptionsCategory](../common/src/main/java/org/profilehub/parser) 沿用 1.0 的七个分类和 71 个原版设置键。[RootFileGenerator](../common/src/main/java/org/profilehub/file/RootFileGenerator.java) 保留 `~/ProfileHub`。应用配置时再次检查白名单，拒绝多行原版值，保留目标中的按键、资源包、未知行和原有换行符。

在根目录运行 `sh gradlew :common:test` 可用[旧版样例](../common/src/test/resources/profile-1.0.json)验证临时目录读写。测试 JVM 的工作目录和 `user.home` 位于 `common/build/tmp/test`。见[文件级验证](compatibility.md#p2-共享配置)。

## P3 共享界面

- [五个界面](../common/src/main/java/org/profilehub/client/gui)均使用 Mojmap。[TitleScreenMixin](../common/src/main/java/org/profilehub/mixin/client/TitleScreenMixin.java) 在 `init` 添加 Profiles 按钮，在 `render` 末尾显示悬停提示。较矮的窗口将按钮放在首排右侧。P1 的首帧调试日志已移除。
- Fabric 从 `FabricLoader.getGameDir()` 获取实例目录，Forge 和 NeoForge 使用各自的 `FMLPaths.GAMEDIR.get()`。三个入口将目录传给 `ProfileHubClient.initialize(Path)`。[ProfileFiles](../common/src/main/java/org/profilehub/file/ProfileFiles.java) 把共享库和当前实例的 `options.txt` 分开，首次保存时创建共享目录。
- `ProfileMenu` 按当前窗口尺寸分页。保存后显示对应页。`SubMenu` 按分类展示内容，支持滚动。删除需要确认。读取失败时禁用加载，写入失败时保留详情页。只有写入成功才打开 `RestartConfirmScreen`，退出后需从启动器手动启动。
- 同名保存仍会覆盖文件。应用时仍会追加目标缺失的白名单键，并整份写入非空的模组配置。跨文件回退和字段级合并留给[智能导入](smart-import.md)。见[客户端验证记录](compatibility.md#p3-共享界面)。

## P4 Fabric 首次引导

[ProfileHubFabric](../fabric/src/main/java/org/profilehub/fabric/ProfileHubFabric.java) 在客户端入口初始化公共层，随后注册一次 `ClientTickEvents.END_CLIENT_TICK`。[ProfileHubClient.onEndTick](../common/src/main/java/org/profilehub/client/ProfileHubClient.java) 检查启动流程已结束、当前界面为 `TitleScreen`、没有世界和加载遮罩。引导保留当时的标题界面，跳过、按 Esc 或退出配置列表都会返回该界面。

[FirstRunGuide](../common/src/main/java/org/profilehub/client/FirstRunGuide.java) 按本次启动管理状态，独立于共享配置库。

- 标题连续就绪 40 个客户端 tick 后检查实例的 `config/profilehub_init`。加载资源、进入其他菜单或世界都会清零计时。只检查一次，已有 1.0 标记时保留原文件。
- 1.0 在启动时创建标记。P4 等到 `setScreen` 后确认当前界面为刚打开的 `InitScreen`，才创建空标记。跳过和进入配置菜单都算已展示。
- 如果打开被拦截或标记写入失败，本次启动不会重复弹窗。写入失败记录警告，下次启动若仍无标记则重新引导。参见[自动化测试](../common/src/test/java/org/profilehub/client/FirstRunGuideTest.java)和[客户端记录](compatibility.md#p4-fabric-首次引导与回归)。

**旧版音频设备名**　1.21.5 从 `options.txt` 读取 `soundDevice` 时需要 JSON 字符串。应用 1.0 样例时，[OptionsParser](../common/src/main/java/org/profilehub/parser/OptionsParser.java) 将裸值 `扬声器: USB` 写成 `soundDevice:"扬声器: USB"`，已有引号的设备名保持原样。旧配置文件本身不变。

## P5 Forge 与 NeoForge

三端向 [ProfileHubClient.initialize](../common/src/main/java/org/profilehub/client/ProfileHubClient.java) 传入实例路径、按 ID 查询模组的 `Predicate<String>` 和注册事件的 `Runnable`。初始化方法同步执行，第一次创建配置入口与 [FirstRunGuide](../common/src/main/java/org/profilehub/client/FirstRunGuide.java) 后才注册事件。重复调用直接返回，保留原实例、查询方法和引导进度。见[重复初始化测试](../common/src/test/java/org/profilehub/client/ProfileHubClientTest.java)。

| 平台入口 | 客户端 tick 结束事件 | `ProfileHubClient.isModLoaded(id)` 的查询来源 |
| --- | --- | --- |
| [Fabric](../fabric/src/main/java/org/profilehub/fabric/ProfileHubFabric.java) | `ClientTickEvents.END_CLIENT_TICK` | `FabricLoader.getInstance().isModLoaded(id)` |
| [Forge 55.1.18](../forge/src/main/java/org/profilehub/forge/ProfileHubForge.java) | `MinecraftForge.EVENT_BUS` 上的 `TickEvent.ClientTickEvent.Post` | `net.minecraftforge.fml.ModList.get().isLoaded(id)` |
| [NeoForge 21.5.101](../neoforge/src/main/java/org/profilehub/neoforge/ProfileHubNeoForge.java) | `NeoForge.EVENT_BUS` 上的 `net.neoforged.neoforge.client.event.ClientTickEvent.Post` | `net.neoforged.fml.ModList.get().isLoaded(id)` |

对照上述版本的事件类、事件总线和 Mojang 映射核对签名。两个 `Post` 事件都由游戏事件总线派发，在回调中把 `Minecraft.getInstance()` 交给 `ProfileHubClient.onEndTick`。Forge 在 `FMLEnvironment.dist.isClient()` 判断后才进入客户端逻辑，引用游戏客户端类的回调放在内部类中。NeoForge 沿用 `@Mod(dist = Dist.CLIENT)`。三端均沿用 P4 的连续 40 tick 判定，未增加额外的引导触发点。

公共层只接收查询函数，不依赖加载器或 Architectury API。查询使用当前平台实际的模组 ID。P5 保留 1.0 JSON 和现有读写策略，按安装状态筛选配置留给 P7 之后的[智能导入](smart-import.md)。

Forge 55.1.18 会检查模组资源包的元数据。[pack.mcmeta](../forge/src/main/resources/pack.mcmeta) 只放在 Forge 模块中，`pack_format` 取自原版 1.21.5 客户端 `version.json` 的 `pack_version.resource`（55）。NeoForge 21.5.101 的 `ResourcePackLoader` 支持缺省元数据。见[加载警告及客户端回归记录](compatibility.md#p5-forge-与-neoforge)。

### 1.21.5 映射速查

| 旧 Yarn 写法 | Mojmap 写法 |
| --- | --- |
| `MinecraftClient`、`runDirectory`、`scheduleStop()` | `Minecraft`、`gameDirectory`、`stop()` |
| `Text`、`MutableText`、`Text.literal` | `Component`、`MutableComponent`、`Component.literal` |
| `ButtonWidget`、`TextFieldWidget`、`TextWidget` | `Button`、`EditBox`、`StringWidget` |
| `DrawContext`、`TextRenderer`、`textRenderer` | `GuiGraphics`、`Font`、`font` |
| `addDrawableChild`、`close`、`dimensions`、`setPlaceholder` | `addRenderableWidget`、`onClose`、`bounds`、`setHint` |
| `drawBorder`、`drawTextWithShadow`、`drawTooltip` | `renderOutline`、`drawString`、`renderTooltip` 等，按签名选择重载 |
| `getWidth`、`fontHeight`、`trimToWidth` | `width`、`lineHeight`、`plainSubstrByWidth` 或 `substrByWidth` |

核对标题注入的 `init()V` 与 `render(GuiGraphics, int, int, float)`。迁移前后检查悬停提示、文本裁剪、滚轮、不同 GUI 缩放下的按钮位置。`stop()` 只安排客户端退出，重新启动仍需玩家操作启动器。

## 构建与静态检查

在仓库根目录执行以下命令。首次解析依赖需要联网，缓存完整后才适合离线重建。可选的检查脚本需要 Python 3.11 或更高版本，并要求 `javap` 在 PATH 中。

```sh
sh gradlew :common:test :fabric:build :forge:build :neoforge:build
sh gradlew :common:test :fabric:build :forge:build :neoforge:build --offline --rerun-tasks
python3 scripts/verify_jars.py
```

- **静态检查**：用 `jar tf`、`javap -v` 检查各模块 `build/libs/` 下最终包。核对入口、模组 ID、版本范围、图标、许可证、公共类和 Mixin。排除重复类、其他平台元数据及残留的占位符。Fabric 标题注入目标为 `method_25426` 和 `method_25394`，两个 Forge 平台为 `init` 和 `render`。
- [检查脚本](../scripts/verify_jars.py)也核对客户端依赖声明、各端的模组查询方法、事件类型、注册调用点及公共回调映射。静态调用点的数量不能证明运行时只注册一次，需配合重复初始化测试和客户端记录。

## P6 客户端回归与配置互通

[验收记录](compatibility.md#p6-三端客户端与配置互通)列出 `1.0.0-dev.p6` 的三端成品校验值、测试矩阵、双向传递步骤和未验证范围。构建与事件接入沿用 P5。

- P6 调整了 P3 的加载顺序。[SubMenu](../common/src/main/java/org/profilehub/client/gui/SubMenu.java) 先打开 [RestartConfirmScreen](../common/src/main/java/org/profilehub/client/gui/RestartConfirmScreen.java)。取消或按 Esc 不写入。点击「应用并退出」时，`applyAndExit()` 重读配置，应用成功再调用 `Minecraft.stop()`。失败返回详情并显示错误。保留「稍后退出」会让原版设置页有机会将内存旧值写回。
- [OptionsParser](../common/src/main/java/org/profilehub/parser/OptionsParser.java) 严格读取 JSON 对象，拒绝空配置和错误结构。导出时，缺失的可选文件对应空分类，损坏的文件会让本次保存失败。导入前先检查要写入的实例文件，已知路径错误不再导致先改原版设置。
- 七个分类、白名单、追加缺键及非空模组配置整文件写入的策略不变。尚未按模组安装状态筛选。文件级预检不能保证多文件写入原子性，字段合并和恢复机制见[智能导入计划](smart-import.md)。

## P7 自动构建与交付

[构建工作流](../.github/workflows/build.yml) 在一个 Linux 任务中用 JDK 21、Wrapper 和 Python 3.12 完成公共层测试、三端构建、静态检查与交付测试。普通构建从根 `gradle.properties` 取版本。标签构建用 `-Pmod_version` 将标签版本传入三个模块。沿用 P1 的 `remapJar` 和 P6 的客户端实现。

[检查脚本](../scripts/verify_jars.py) 仅复制三个模块中精确命名的成品。逐项核对归档清单、CRC 和元数据，用 `javap` 解析全部类并核对内部类名。两个 Forge 平台的开发与发行映射相同。当前 TinyRemapper 会给引导、公共入口和标题 Mixin 补全 `MethodParameters`，据此识别更改 ZIP 顺序的开发包。这项检查依赖当前工具链，不证明发布者身份。升级 Loom 或编译选项时复测[真实开发包反例](../scripts/test_delivery.py)。分支构建保留 `SHA256SUMS`，标签发布仅附三个 JAR。详见[交付手册](build-and-delivery.md)和[验证记录](compatibility.md#p7-构建与交付)。

## P8 智能导入接口交接

P7 已提供四模块构建、三端入口和隔离文件测试。[智能导入](smart-import.md)继续沿用这套工程。以下记录已实现的接口和后续衔接要求。

- **SI-1 已完成**　[ProfileFiles.compare](../common/src/main/java/org/profilehub/file/ProfileFiles.java) 复用名称校验与实例路径。[ProfileReader](../common/src/main/java/org/profilehub/importer/ProfileReader.java) 按需读取文件，[ProfileComparator](../common/src/main/java/org/profilehub/importer/ProfileComparator.java) 根据快照和 `ImportEnvironment` 计算差异。比较层仅用 JDK、Gson 和已有的 `OptionsCategory`。
- **SI-2 已完成**　三端通过 `ProfileHubClient.initialize` 传入平台名、实例目录和模组查询。由 [ClientCapabilities](../common/src/main/java/org/profilehub/client/gui/ClientCapabilities.java) 采集环境，`ProfileMenu` 默认进入 `ImportPreviewScreen`。原版列表与控件负责展示和导航，`PreviewSelection` 与 `PreviewText` 可独立于游戏测试。旧版加载从独立入口进入 `SubMenu`，预览勾选与其隔离。
- **SI-3 已完成**　[确认页](../common/src/main/java/org/profilehub/client/gui/ImportConfirmScreen.java)重采环境并调用独立的选择性导入服务。禁止将勾选交给旧版全量回调。保留 P6 的取消零写入、失败不退出、成功才调用 `Minecraft.stop()`。恢复点归当前实例，不放入共享库。
- **SI-4 已完成**　`ProfileFiles.lastImport()` 只读核对本实例的上次结果。[撤销确认页](../common/src/main/java/org/profilehub/client/gui/RestoreConfirmScreen.java)把一次性计划交给 `ImportService.restore`。复用导入事务保护当前文件，成功的 `UNDO` 清单标记原导入已撤销。未完成记录仍走原有启动检查。
- **SI-5 已完成**　复用 P5 的 `isModLoaded(id)` 并通过 `initialize` 传入版本查询函数。Fabric 从 `getModContainer` 读取 `getFriendlyString()`，NeoForge 从 `getModContainerById` 读取 `getModInfo().getVersion().toString()`。Forge 没有已验证组合，版本返回空串。版本不可用时保持禁用。Sodium Extra 的存档分类始终为 `sodium_extra`，实际查询 ID 在 Fabric 为 `sodium-extra`，在 NeoForge 为 `sodium_extra`。详见[适配候选](import-rules.md#模组适配候选)。
- **SI-6 限定范围通过**　三端成品、两条选择性互通链路及真实模组读数见[验收记录](compatibility.md#si-6-三端成品回归)。保存与删除现复核共享目录，预览的 `Comparison.sourceHash()` 由删除确认和导入重验共用。老版本工程未改。联机仍需单独验证。
- **每步交付**　新增类、内部类或资源时更新 `scripts/verify_jars.py` 的归档清单。当前脚本还检查 `SubMenu.applyAndExit()`、`ProfileFiles.apply` 与退出调用的顺序和次数。若写入入口变化，同步调整检查与反例测试，保留“确认后才写、成功后才退出”的约束。按[测试计划](smart-import-testing.md)逐步复核。
