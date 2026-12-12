# Architectury 三加载器迁移

[返回路线图](README.md) · [兼容性与验收](compatibility.md)

**第一阶段目标**是在 Minecraft 1.21.5 上，用一份公共代码生成 Fabric、Forge、NeoForge 三个独立客户端 JAR。每个实例只安装对应平台的一个包。保持 1.0 的配置可读、共享目录不变、服务端无需安装。

## P0 已验证的边界

独立最小工程使用下表组合完成了在线构建和 `--offline --rerun-tasks` 重建。每个包都检查了平台入口、公共类、客户端 Mixin 声明、`TitleScreen.init` 与 `render` 注入目标、`GuiGraphics.guiWidth()` 调用及跨加载器引用。还对照了三套开发依赖中的 11 个客户端成员签名。

这些是小模组的编译和静态检查。尚未启动它的三个客户端，尚未将 ProfileHub 移植到这套工程。现有 Fabric 1.0 的实测结果不能沿用到新包。

| 项目 | 首轮沿用的版本或设置 |
| --- | --- |
| 游戏 / Java / Gradle Wrapper | 1.21.5 / JDK 21 / 9.6.1 |
| Architectury Gradle Plugin | `architectury-plugin` 3.5.170 |
| Architectury Loom | `dev.architectury.loom` 1.17.495 |
| 开发映射 | `loom.officialMojangMappings()` |
| Fabric | Loader 0.19.3。原项目依赖 Fabric API `0.128.2+1.21.5` |
| Forge | `net.minecraftforge:forge:1.21.5-55.1.18` |
| NeoForge | `net.neoforged:neoforge:21.5.101` |

**运行时依赖决策**：[Architectury API 的 1.21.5 构建配置](https://github.com/architectury/architectury-api/blob/1.21.5/settings.gradle)只启用 Fabric 和 NeoForge。使用 Architectury Plugin 和 Loom 组织构建，各端走原生入口，公共业务代码不依赖 Architectury API。独立工程只用了 Fabric Loader 入口。原模组仍通过 Fabric API 注册客户端 tick，迁移该事件前保留 Fabric 端依赖。

## P1 先搭建可编译的四模块

1. 记录当前分支和工作区改动，保留 `ph1.0+mc1.21` 作为对照。先在原工程执行 `sh gradlew build`，记录环境、产物和基线结果。迁移分支可命名为 `refactor/architectury-1.21.5`。
2. `settings.gradle` 包含 `common`、`fabric`、`forge`、`neoforge`。插件解析配置 Maven Central、Gradle Plugin Portal、[Architectury](https://maven.architectury.dev/)、[Fabric](https://maven.fabricmc.net/)、[Forge](https://maven.minecraftforge.net/) 和 [NeoForge](https://maven.neoforged.net/releases/) 对应仓库。版本集中到 Gradle 属性或版本目录。
3. 根工程应用 Architectury Plugin，设置 `architectury.minecraft`。各子工程使用 Java 21、Architectury Plugin 和 Architectury Loom，统一声明 Minecraft 与 Mojmap。原单模块的 Fabric Loom 和 `splitEnvironmentSourceSets()` 配置不能直接套到四个模块。
4. `common` 使用 `architectury.common(['fabric', 'forge', 'neoforge'])`。预研在此引入 Fabric Loader 提供编译所需的 Mixin 类型，公共业务类不导入 Fabric、Forge 或 NeoForge 包。先用一段公共初始化逻辑和一个客户端标题 Mixin 验证打包。
5. 三端分别调用 `platformSetupLoomIde()` 和 `fabric()`、`forge()`、`neoForge()`。Forge 与 NeoForge 模块各自在 `gradle.properties` 中设 `loom.platform=forge` 或 `loom.platform=neoforge`。按下表配置入口和资源。

| 平台 | 客户端入口 | 元数据及 Mixin 注册 | 发行映射 |
| --- | --- | --- | --- |
| Fabric | `ClientModInitializer` | `fabric.mod.json` 的 `environment: client`、`entrypoints.client`、`mixins` | intermediary |
| Forge | `net.minecraftforge.fml.common.Mod`，按客户端发行侧初始化 | `META-INF/mods.toml` 设 `clientSideOnly=true`，Loom `forge.mixinConfig` 写入清单 `MixinConfigs` | Mojang |
| NeoForge | `net.neoforged.fml.common.Mod`，`dist=Dist.CLIENT` | `META-INF/neoforge.mods.toml` 中声明 `[[mixins]]` 和 `config` | Mojang |

### 如何把 common 装入发行包

开发时将 `:common` 的 `namedElements` 非传递地接入各端的编译、运行及 `developmentFabric`、`developmentForge` 或 `developmentNeoForge` 配置。打包时使用对应的 `transformProductionFabric`、`transformProductionForge`、`transformProductionNeoForge` 输出。预研通过 Gradle 的 `zipTree` 将该输出合入平台 `jar`，排除公共清单和 `architectury.common.json`，再由该端的 `remapJar` 处理。不要向玩家另发 common 包。

Forge 55.1.18 的开发流水线会出现 SRG 中间文件，最终运行名称为 Mojang。检查最终产物而非中间缓存。参见 [Forge 版本说明](https://maven.minecraftforge.net/net/minecraftforge/forge/1.21.5-55.1.18/forge-1.21.5-55.1.18-changelog.txt) 和 [Loom Mixin 文档](https://docs.architectury.dev/loom/mixins)。

**P1 验收**：三端构建命令成功，且产物能通过下方静态检查。旧源码、1.0 标签和玩家数据均保留。仅有入口的测试包不作为 ProfileHub 发行版。

## P2–P5 移植顺序

| 阶段 | 工作 | 完成条件 |
| --- | --- | --- |
| P2 共享配置 | 将 `OptionsParser`、`OptionsCategory`、`RootFileGenerator` 迁到 `common/src/main/java/org/profilehub`，沿用包名和旧格式 | 用临时目录读入旧 JSON，保存后重新读入。比较分类和值，保留目标按键、资源包和未知行 |
| P3 共享界面 | 迁移 `InitScreen`、`ProfileMenu`、`SubMenu`、`DeleteConfirmScreen`、`RestartConfirmScreen` 和 `TitleScreenMixin`。图标与客户端 Mixin 配置放在 common 资源中 | 五个界面使用同一套 Mojmap 名称。各包只有一套标题注入，空的通用 Mixin 配置和入口经确认后再清理 |
| P4 Fabric 回归 | 将 `ProfilehubClient` 的目录初始化、引导状态和界面逻辑提到公共层，原生事件留在 Fabric 侧 | 用 1.0 样例通过标题、首次引导、保存、加载、退出和删除测试。首轮只声明已验证的 1.21.5 |
| P5 Forge 与 NeoForge | 各自提供运行目录、已装模组检测、客户端就绪或 tick 回调。入口转交同一份公共逻辑 | 两端分别能启动并展示菜单。客户端事件只注册一次，公共代码不引用其他加载器的类 |

引导标记在每个实例的 `config/profilehub_init`。1.0 在启动时先创建标记，等待约 40 tick 后显示。迁移时验证资源加载较慢、跳过和二次启动三种情形。若调整时机，单独提交，确保只在标题界面就绪后提示，不覆盖世界或其他菜单。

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

## P6–P7 回归与交付

四模块建好后，分别执行以下命令。首次解析依赖需要联网，缓存完整后才适合离线重建。

```sh
sh gradlew :fabric:build :forge:build :neoforge:build
sh gradlew :fabric:build :forge:build :neoforge:build --offline --rerun-tasks
```

- **静态检查**：用 `jar tf`、`javap -v` 检查各模块 `build/libs/` 下最终包。核对入口、模组 ID、版本范围、图标、许可证、公共类和 Mixin。排除重复类、其他平台元数据及残留的占位符。Fabric 标题注入目标为 `method_25426` 和 `method_25394`，两个 Forge 平台为 `init` 和 `render`。
- **P6 客户端回归**：按[兼容性文档](compatibility.md)用发行包在干净实例中运行，验证三端互读、可选模组缺席和失败路径。分别标记已验证的平台和版本。
- **P7 自动构建**：在 PR 和分支构建中使用 JDK 21、Wrapper 与公共层测试，分别验证并归档三个成品。建议文件名 `ProfileHub-<版本>+mc1.21.5-<加载器>.jar`。排除开发包、源码包和中间产物。发布前核对安装说明、支持矩阵、升级与回退步骤，保留原版下载。
