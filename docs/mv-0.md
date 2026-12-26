# MV-0 双版本线可行性记录

[P9 路线](multi-version.md) · [验收历史](compatibility.md#mv-0-技术可行性) · [逐键实值](mv-0-options.md) · [探针与复现命令](../scripts/mv0/README.md)

2026-12-26 至 27 日，Debian 13 x86_64，2 个可用处理器，8 GiB 内存。交接提交 [d69e7a9](https://github.com/IsNotChangchengY/ProfileHub/commit/d69e7a99d328e93cd3850cbcbdc0a536d6eb2ec4) 与 [e696169](https://github.com/IsNotChangchengY/ProfileHub/commit/e696169) 只有文档差异。独立实验源码见 [cbc94f6](https://github.com/IsNotChangchengY/ProfileHub/commit/cbc94f6d4b1623f00ff7d888adf2927dacce163c)。26.3 Forge 增补 [bea1780](https://github.com/IsNotChangchengY/ProfileHub/commit/bea1780195d5120981c3575d3cc0c432e6215515) 的 Loom 对照构建。整个阶段保持 ProfileHub 2.0.0。

**首批必交范围定为 1.21.5 和 26.3 各三端。** MV-1 要能独立构建这六组，1.21.5 保留原交付门槛，26.3 先出试验包，完整适配仍在 MV-5 验收。优先处理跨两条版本线的公共核心、界面差异和三端打包。另 21 组依原阶段顺序保留，不删减候选。只有 1.21.5 三端已有 [SI-6 成品实测](compatibility.md#si-6-三端成品回归)。新增 24 组均未做成品兼容验收。

## 27 组依赖核对

逐项核对 [Mojang 清单](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) 中的正式版本、Java 主版本、Gson 和映射条目。按清单 SHA-1 检查下载的客户端，从 JAR 内 `version.json` 读取资源和数据格式。另核对 [Fabric Loader](https://maven.fabricmc.net/net/fabricmc/fabric-loader/maven-metadata.xml)、[Fabric API](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml)、[Forge](https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml)、[NeoForge](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml) 的精确目录项。Forge 完整版本为游戏版本加连字符和表内版本。

- **21** 对应 OpenJDK 21.0.13、Gradle 9.6.1、Architectury Loom 1.17.495、该游戏版本的官方 Mojang 映射。Fabric 生产名为 intermediary。1.21.5 另用 Architectury Plugin 3.5.170。其他版本的单模块探针未使用 Architectury Plugin。1.21.1、1.21.11 的 Forge 和 NeoForge 本轮用安装器类路径和 javac，Gradle 路径未测。
- **25** 对应 Temurin 25.0.5.1+2、Gradle 9.7.1、未混淆的官方名称。Fabric 和 NeoForge 使用 `dev.architectury.loom-no-remap` 1.17.495，Forge 验证了 ForgeGradle 7.0.42 和 no-remap 1.17.495。26.1.2、26.2 沿用候选工具版本，尚未验证解析。探针均不需要额外安装 Architectury API。
- 下表括号内为本次证据。**基线**指重建和交付检查，游戏内证据沿用 SI-6。**探针**的具体结果见下表之后。**未测**仅核对目录、版本信息和格式，构建和启动均未测。横线表示不在候选内。每个 Fabric 单元格依次列出 Loader 和 API。

| Minecraft | JDK | Gson | 资源 / 数据 | Fabric | Forge | NeoForge |
| --- | --- | --- | --- | --- | --- | --- |
| 1.21 | 21 | 2.10.1 | 34 / 48 | 0.19.3、0.102.0+1.21（未测） | — | — |
| 1.21.1 | 21 | 2.10.1 | 34 / 48 | 0.19.3、0.116.19+1.21.1（探针） | 52.1.22（探针） | 21.1.268（探针） |
| 1.21.2 | 21 | 2.10.1 | 42 / 57 | 0.19.3、0.106.1+1.21.2（未测） | — | — |
| 1.21.3 | 21 | 2.10.1 | 42 / 57 | 0.19.3、0.114.1+1.21.3（未测） | — | — |
| 1.21.4 | 21 | 2.11.0 | 46 / 61 | 0.19.3、0.119.4+1.21.4（未测） | 54.1.22（未测） | 21.4.161（未测） |
| 1.21.5 | 21 | 2.11.0 | 55 / 71 | 0.19.3、0.128.2+1.21.5（基线） | 55.1.18（基线） | 21.5.101（基线） |
| 1.21.8 | 21 | 2.11.0 | 64 / 81 | 0.19.3、0.136.1+1.21.8（未测） | 58.1.26（未测） | 21.8.57（未测） |
| 1.21.11 | 21 | 2.13.2 | 75.0 / 94.1 | 0.19.3、0.141.7+1.21.11（探针） | 61.2.6（探针） | 21.11.48（探针） |
| 26.3 | 25 | 2.14.0 | 97.1 / 121.0 | 0.20.1、0.170.0+26.3（探针） | 66.1.13（探针） | 26.3.0.119（探针） |
| 26.1.2 | 25 | 2.13.2 | 84.0 / 101.1 | 0.20.1、0.155.5+26.1.2（未测） | 64.1.8（未测） | 26.1.2.130（未测） |
| 26.2 | 25 | 2.14.0 | 88.0 / 107.1 | 0.20.1、0.161.2+26.2（未测） | 65.1.10（未测） | 26.2.0.95（未测） |

## 构建与启动对象

**1.21.5**　在独立工作树按[交付手册](build-and-delivery.md#本地构建)执行 Gradle 四模块命令、`--stage`、`sha256sum --strict --check SHA256SUMS` 和 Python 单测。24 个任务执行，282 项 JUnit、18 项 Python 测试通过，JUnit 错误、失败和跳过均为 0。在缓存齐备后追加 `--offline --rerun-tasks` 重跑以上步骤及 `--check-dir build/delivery`，结果相同。三个最终 JAR 全名和 SHA-256 均与 [SI-6 表格](compatibility.md#si-6-三端成品回归)一致。冷启动首轮缺完整 JDK 路径与代理配置，报 `architectury-plugin:3.5.170` 无法解析。明确指定完整 JDK 21、代理和含环境 CA 的独立信任库后成功，保留 HTTPS 验证。

**新增探针**　首个为 26.3 Forge，随后是 26.3 Fabric、NeoForge 和两个 1.21.x 版本各三端。只装测试用 `mv0probe` 及必要依赖。使用官方安装器或 Fabric 启动配置、演示模式、专用 Xorg、Mesa 25.0.7 llvmpipe 和空音频驱动。每次用新游戏目录，同时隔离 HOME 和 JVM `user.home`。用窗口输入和截图检查 800×560、逻辑 400×280 下的标题入口、单行列表、带边框的非空文字详情与 Esc 返回。每次比对装入实例的 JAR 摘要。实际点击读取的是内嵌的[七分类样例](../common/src/test/resources/profile-1.0.json)，预期 `renderDistance = 12 / 7 categories`。本实验不读取或写入共享库，不注册引导或事务。

[探针静态检查](../scripts/mv0/check.py)核对四个类、字节码主版本 65 或 69、元数据、Mixin、样例及资源。归档反例覆盖改动 TOML、pack、清单、类头、样例，多余条目、错游戏版本和错平台，均拒绝。下表每项均有入口日志、标题按钮、列表和非空详情截图，详情实值与预期一致。安装器路径用 `javac`，不推断开发插件可用。

| 目标 | 探针 | SHA-256 | 观察结果 |
| --- | --- | --- | --- |
| 26.3 Forge（javac） | `fg26-min.jar` | `d8f032b675c5c115f4731417a9cfc5b932f7be76e4d9d94c996fabd48a17bd5e` | 标题、列表、详情、返回，退出 0 |
| 26.3 Forge（Loom） | `mv0-26.3-forge.jar` | `5ed6679fd7bff5567601d725132b000e87f42ce64341664aeeac2d0492496fe6` | 标题、列表、详情、返回，退出 0 |
| 26.3 Forge（ForgeGradle） | `mv0-26.3-forge.jar` | `457ae6d27b517e1f17995da04f6c88044d511b8a2ed72adcddcb385330b46f04` | 标题、列表、详情、返回，退出 0 |
| 26.3 Fabric | `mv0-26.3-fabric.jar` | `65944edb4c561ef6264183e82c46906fd4fac0fd088031c46c50db3cb83a4adb` | 标题、列表、详情、返回，退出 0 |
| 26.3 NeoForge | `mv0-26.3-neoforge.jar` | `f5140bb10f4e21c20f52e87eecd965e7a414c988515e8af0badb8ff6cec601e1` | 标题、列表、详情、返回，退出 0 |
| 1.21.1 Forge | `fg1.jar` | `8fc0163c6c7fd7ef2fe7152fe2762d3b396f3211bb229068cf2bbe95b3343e92` | 标题、列表、详情、返回，退出 0 |
| 1.21.1 Fabric | `mv0-1.21.1-fabric.jar` | `34dda11639a9690405c5e4bcd11025c0e1839a5e2c3e32ef6d39256b9d4e5869` | 标题、列表、详情、返回，退出 0 |
| 1.21.1 NeoForge | `neo1.jar` | `488dbdfa1a9bd752f0ec7269daf8aff8e8a629e2e8ff72eee41bb86f4adefd99` | 标题、列表、详情、返回，退出 0 |
| 1.21.11 Forge | `fg11.jar` | `d8ef520a51c99e2fc8e8ae6a1ef587c1d6fb16550e7ec14f2e2d2d421a5f97b0` | 标题、列表、详情、返回，退出 0 |
| 1.21.11 Fabric | `mv0-1.21.11-fabric.jar` | `7bc728fa1bd1d303aa547378971a4c36c8593293b26ee8540b10d6ba21650f3d` | 标题、列表、详情、返回，退出 0 |
| 1.21.11 NeoForge | `neo11.jar` | `5d5707370af3ab744a884d9c4fc6cfefd22fb11f1f672403c2bd2ed25f473cc7` | 标题、列表、详情、返回，退出 0 |

## 26.3 Forge 对照实验

1. 从 [66.1.13 MDK](https://maven.minecraftforge.net/net/minecraftforge/forge/26.3-66.1.13/forge-26.3-66.1.13-mdk.zip) 起步。ZIP 实测 SHA-256 为 `60ae3da6d9a59322368b622388fac4f200229d85f958827f62e63a4be5539a58`。Gradle 9.7.1 Wrapper JAR 为 `7a9ce74cff467ca1bf60a4fcd9f05185acceda4d0f382434d393e17864262c5d`，发行 ZIP 为 `acd53f1edaf02f1a8ff99879f8a34b302661a057d9b063ae9e35b552f804d20a`。官方示例解析到 ForgeGradle 7.0.42。首次并行准备环境时 `decompile` 退出 137，容器记录一次 OOM kill。限制工作线程并错开重任务，复用完成的 Minecraft Maven 处理结果后按[复现命令](../scripts/mv0/README.md#准备)重跑。官方示例 `compileJava jar` 成功，`examplemod-1.0.0.jar` 为 `e5849a04b52ced66a6c12de841bea5bc7df4de9b708d0439d98fe8e6e19ee832`，未启动示例。
2. 最先启动的 `fg26-min.jar`（`7c21034b3791251ea3e1bc36e669d22327bcabd1eafa01cc52cd0b68fc887ac0`）缺少 Mixin 的 `minVersion`，随后 GLX 报 `Couldn't find matching GLX visual`，Vulkan 缺 `VK_KHR_surface`。关闭错误窗口后进程退出 0，未到标题，判失败。补齐 `minVersion=0.8`，保留 `required=true` 和 `defaultRequire=1`。Forge 所带 Mixin 0.8.7 的兼容级别最高为 `JAVA_21`，实际在 Java 25 加载主版本 69 的类。MDK 的 `pack.mcmeta` 写 121，与数据格式主版本一致。客户端资源取 `version.json` 的 97.1，探针将 `min_format` 和 `max_format` 均设为 `[97,1]`。
3. 在隔离目录给 `VK_DRIVER_FILES` 指定 Mesa lavapipe，javac 版与 26.3 Fabric 经 Vulkan 软件渲染到达标题。再设 `SDL_VIDEO_FORCE_EGL=1`，两个 Gradle 产物分别通过 OpenGL 4.5 运行。两个同名包解压后的四个类及资源逐字节相同，`MANIFEST.MF` 不同，都有 `MixinConfigs: mv0.mixins.json`。另用 `--loom-forge` 重新生成独立目录，`jar --offline` 后用 `cmp` 核对，与 Loom 实测包逐字节相同。其余八种目标拒绝此开关。
4. **MV-1 优先选用 Loom no-remap 1.17.495 构建 26.3 三端。** 三端使用相同的 Gradle、Java 和官方名称，Forge 的独立 Loom 构建已跑通。保留 ForgeGradle 7.0.42 作为备选。尚未验证 ProfileHub 公共代码的打包、跨模块变换、开发启动任务及成品交付，不能据此承诺三端共用同一个 Gradle 工程。

## 其余客户端及接口差异

- **26.3 NeoForge** 首轮早期窗口报同一 GLX 错误，退出 1。保留早期窗口与原包，改用上述 EGL 设置后经 OpenGL 4.5 跑通。首次自动化误选 RenderPearl 隐藏窗口，限定实际 800×560 窗口后在原进程继续。与 SI-6 的 `GlDebug.setCapabilities` 空指针分开追踪。
- **1.21.1 NeoForge** 首轮 `ResolutionException` 指向 `minecraft` 和 `_1._21._1` 重复提供 `net.minecraft.server`，退出 1。修正[隔离启动器的版本名](../scripts/mv0/README.md#对照安装器路径)，同包先到标题正常退出，再用新实例完成全程。**1.21.11 NeoForge** 按旧版类路径试编译报 `package net.minecraft.client does not exist`，显式加入安装器生成的 `minecraft-client-patched-21.11.48.jar` 后编译和加载成功。
- **1.21.1 与 1.21.11** 的 Fabric 用 `remapJar`，分别有重复 `package-info` 和 `Cannot remap modifiers` 警告，仍需核查完整界面。Forge、NeoForge 的 javac 对照仅验证安装器类路径。部分退出按钮纵坐标随版本和加载器变化，遇到窗口输入超时后按实际截图在原进程操作，另核对游戏退出码。
- **界面边界** 九组均以 `TitleScreen.init` 尾部注入。1.21.1 和 1.21.11 的 `render` 使用 `GuiGraphics.renderOutline` 与 `drawString`，所用字符串重载返回值由 int 变为 void。26.3 改用 `extractRenderState`、`GuiGraphicsExtractor.outline`、`text` 和 `Minecraft.gui.setScreen`。读取画面和遮罩改查 `gui.screen()`、`gui.overlay()`。应单独适配标题绘制、提示、键鼠事件和客户端状态，不能直接套用 1.21.5 的绘制注入点。
- **验证边界** 只备菜单所需资源，系统光标、图标、声音、可选资源包和账号、Realms、更新请求有缺失或失败。不评价真实图形性能和联机。未运行新增版本的 ProfileHub 成品，未验收引导、分页、滚动、不同缩放、真实模组、导入、重启、互通、失败回滚、撤销或跨版本恢复。试验没有玩家配置原件和导入事务，未触碰任何玩家目录。

## 公共核心与严格 JSON

从 `common` 取 `file`、`parser`、`importer` 的生产代码、同名测试目录与原测试资源，独立于游戏和加载器。将 JUnit Platform Console Standalone 1.12.2、SLF4J API 2.0.16 及各版 Gson 的完整路径分别设为 `junit`、`slf4j`、`gson`。在仓库根目录、独立 HOME 中运行下列 Bash 命令，编译时使用 JDK 21 和 Gson 2.11.0。运行时切换 `JAVA_HOME` 和 `gson`。每次运行前核对版本。

```bash
root="$PWD/common/src"
work=$(mktemp -d)
mkdir "$work/classes" "$work/home"
find "$root"/{main,test}/java/org/profilehub/{file,parser,importer} -name '*.java' -print0 |
    xargs -0 "$JAVA_HOME/bin/javac" -encoding UTF-8 --release 21 \
        -cp "$slf4j:$junit:$gson" -d "$work/classes"
"$JAVA_HOME/bin/java" -Duser.home="$work/home" -jar "$junit" execute --details=summary \
    --class-path "$work/classes:$root/test/resources:$slf4j:$gson" --scan-class-path --fail-if-no-tests
```

| 编译与运行 | 结果 |
| --- | --- |
| Java 21，Gson 2.11.0（1.21.5） | 268 项成功 |
| 同一份字节码，Java 21，Gson 2.13.2（1.21.11） | 268 项成功 |
| 同一份字节码，Java 25，Gson 2.14.0（26.3） | 268 项成功 |
| Java 21，将编译类路径换为 Gson 2.10.1（1.21 至 1.21.3） | 编译失败，缺 `com.google.gson.Strictness` |
| Java 21，宿主 2.10.1 在前，另行重定位 2.11.0 | 268 项成功 |

失败涉及 `OptionsParser`、`BackupManifest`、`ProfileReader`、`ProfileValidator`。为验证隔离方案，在 `$work/relocate` 下新建临时 Gradle 工程。`settings.gradle` 仅写 `rootProject.name = 'strict-json-probe'`，`build.gradle` 如下。

```groovy
plugins {
    id 'java'
    id 'com.gradleup.shadow' version '9.4.3'
}
repositories { mavenCentral() }
dependencies {
    implementation('com.google.code.gson:gson:2.11.0') { transitive = false }
}
shadowJar {
    from '../classes'
    relocate 'com.google.gson', 'org.profilehub.probe.internal.gson'
}
```

运行 `sh gradlew -p "$work/relocate" --no-daemon --max-workers=1 shadowJar`，用 `jar tf` 查重定位后的 `Strictness.class`。将上述 JUnit 命令的类路径改为 `"$slf4j:$gson:$work/relocate/build/libs/strict-json-probe-all.jar:$root/test/resources"`，其中 `gson` 指向 2.10.1。含测试类的实验 JAR 实测 SHA-256 为 `8e897e702e61789fbcec6a80be8a053b7035cbf70c690fb99c71aa0775e44b8d`。各轮执行的 268 项均无跳过或失败，重复运行不累加为新用例。

**仍有阻塞。** 该隔离方案只在独立类路径得到验证。早期版本成品还需核对实际加载器的模块与类加载隔离、许可证、服务与模块描述、归档清单和损坏 JSON 的反例。不得替换游戏自带的 Gson、放宽严格解析或将含测试类的 JAR 交付玩家。

## 交给 MV-1

- 从 Java 21 公共核心及其测试开始。在 JDK 21、25 各跑一遍，使用同一份源码和七分类样例。保留平台入口和客户端边界，将界面、事件和能力读取按实际差异分开。
- 保留 1.21.5 当前四模块及交付检查。为 26.3 设置独立 Gradle 入口，按游戏版本和平台分开输出、报告与暂存目录。优先按上述 Loom 路径试装公共核心，先做 Forge，再构建另两端。检测串包、缺包、覆盖和过宽声明。现有 CI 仍只验 1.21.5。
- [四版逐键对照](mv-0-options.md)为 MV-2 提供输入。旧样例的来源版本保持未知，缺键、改名、值域或语义未核对均不得写入。沿用[原有事务约束](multi-version.md#跨版本配置与恢复)，不可跨版本静默还原整份选项。
