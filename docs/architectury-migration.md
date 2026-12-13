# Architectury 三加载器迁移

[返回路线图](README.md) · [兼容性与验收](compatibility.md)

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

## P2–P5 移植顺序

| 阶段 | 工作 | 完成条件 |
| --- | --- | --- |
| P2 共享配置 | 将 `OptionsParser`、`OptionsCategory`、`RootFileGenerator` 迁到 `common/src/main/java/org/profilehub`，沿用包名和旧格式 | 用临时目录读入旧 JSON，保存后重新读入。比较分类和值，保留目标按键、资源包和未知行 |
| P3 共享界面 | 迁移 `InitScreen`、`ProfileMenu`、`SubMenu`、`DeleteConfirmScreen` 和 `RestartConfirmScreen`。在 P1 的 `TitleScreenMixin` 接入菜单和悬停提示，复用已有图标与 Mixin 配置 | 五个界面使用同一套 Mojmap 名称。各包只有一套标题注入，空的通用 Mixin 配置和入口经确认后再清理 |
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

## 构建与静态检查

在仓库根目录执行以下命令。首次解析依赖需要联网，缓存完整后才适合离线重建。可选的检查脚本需要 Python 3.11 或更高版本，并要求 `javap` 在 PATH 中。

```sh
sh gradlew :fabric:build :forge:build :neoforge:build
sh gradlew :fabric:build :forge:build :neoforge:build --offline --rerun-tasks
python3 scripts/verify_jars.py
```

- **静态检查**：用 `jar tf`、`javap -v` 检查各模块 `build/libs/` 下最终包。核对入口、模组 ID、版本范围、图标、许可证、公共类和 Mixin。排除重复类、其他平台元数据及残留的占位符。Fabric 标题注入目标为 `method_25426` 和 `method_25394`，两个 Forge 平台为 `init` 和 `render`。

## P6–P7 回归与交付

- **P6 客户端回归**：按[兼容性文档](compatibility.md)用发行包在干净实例中运行，验证三端互读、可选模组缺席和失败路径。分别标记已验证的平台和版本。
- **P7 自动构建**：在 PR 和分支构建中使用 JDK 21、Wrapper 与公共层测试，分别验证并归档三个成品。建议文件名 `ProfileHub-<版本>+mc1.21.5-<加载器>.jar`。排除开发包、源码包和中间产物。发布前核对安装说明、支持矩阵、升级与回退步骤，保留原版下载。
