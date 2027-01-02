# Minecraft 兼容性记录与回归方法

[返回路线图](README.md) · [三加载器迁移](architectury-migration.md) · [P9 候选矩阵与验收计划](multi-version.md) · [P8 智能导入测试计划](smart-import-testing.md)

## Fabric 1.0 发布包

**2026-12-12 实测，核心流程通过范围为 Minecraft 1.21 至 1.21.5，含两端。** 这份结论限定于下列 Fabric 发布包。迁移后的 1.21.5 测试包见 [P4 Fabric](#p4-fabric-首次引导与回归)、[P5 Forge 与 NeoForge](#p5-forge-与-neoforge)、[P6 互通记录](#p6-三端客户端与配置互通)和 [P7 构建与交付](#p7-构建与交付)。

- 文件为 [ProfileHub-1.0.jar](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21)，标签 `ph1.0+mc1.21`，SHA-256 为 `679e30fa02dfb50c714bd75f3dd88e013fe236163057601b2cef83ecb6a917ad`。
- [构建参数](https://github.com/IsNotChangchengY/ProfileHub/blob/4a0bb94/gradle.properties)与 JAR 清单均指向 1.21.5。原版使用 Fabric Loom 1.17.13、Yarn `1.21.5+build.1`，Fabric API 为 `0.128.2+1.21.5`。
- [原版元数据](https://github.com/IsNotChangchengY/ProfileHub/blob/4a0bb94/src/main/resources/fabric.mod.json#L30-L34)和 README 写的是 `>=1.21`，未设上限。[修订版元数据](../legacy-fabric/src/main/resources/fabric.mod.json)与[安装说明](../README.md)已收紧到 1.21 至 1.21.5。原发布包未变更。
- Linux 隔离演示客户端，Java 21、Fabric Loader 0.19.3。每行都使用同一个 ProfileHub 发布文件和该行对应的 Fabric API。所有版本都加载了模组并进入标题界面。

| Minecraft | Fabric API | 配置列表 | 保存 | 进入非空详情并应用，退出后核对文件 |
| --- | --- | --- | --- | --- |
| 1.21 | `0.102.0+1.21` | 通过 | 通过 | 通过 |
| 1.21.1 | `0.116.19+1.21.1` | 通过 | 通过 | 通过 |
| 1.21.2 | `0.106.1+1.21.2` | 通过 | 通过 | 通过 |
| 1.21.3 | `0.114.1+1.21.3` | 通过 | 通过 | 通过 |
| 1.21.4 | `0.119.4+1.21.4` | 通过 | 通过 | 通过 |
| 1.21.5 | `0.128.2+1.21.5` | 通过 | 通过 | 通过 |
| 1.21.6 | `0.128.2+1.21.6` | 通过 | 通过 | 详情崩溃 |
| 1.21.7 | `0.129.0+1.21.7` | 通过 | 通过 | 详情崩溃 |
| 1.21.8 | `0.136.1+1.21.8` | 通过 | 通过 | 详情崩溃 |
| 1.21.9 | `0.134.1+1.21.9` | 列表崩溃 | 未到达 | 未到达 |
| 1.21.10 | `0.138.4+1.21.10` | 列表崩溃 | 未到达 | 未到达 |
| 1.21.11 | `0.141.7+1.21.11` | 列表崩溃 | 未到达 | 未到达 |

### 失败位置

- **1.21.6–1.21.8**：点击非空配置后，[SubMenu.java 第 186 行](https://github.com/IsNotChangchengY/ProfileHub/blob/4a0bb94/src/client/java/org/profilehub/client/gui/SubMenu.java#L183-L191)抛出 `NoSuchMethodError`。`DrawContext.drawTextWithShadow` 的字符串重载（`method_25303`）返回类型从 `int` 改为 `void`。即使调用方没有使用返回值，旧字节码仍要求返回 `int`。升级时检查同一方法中的两处调用。
- **1.21.9–1.21.11**：点击 Profiles 后，[ProfileMenu.java 第 124 行](https://github.com/IsNotChangchengY/ProfileHub/blob/4a0bb94/src/client/java/org/profilehub/client/gui/ProfileMenu.java#L120-L125)调用的 `drawBorder`（`method_49601`）缺失，抛出 `NoSuchMethodError`。修复边框后仍需回测详情渲染。
- **26.x**：未启动测试。依据[官方迁移说明](https://fabricmc.net/2026/03/14/261.html)和客户端类名检查，26.1 起改用未混淆的游戏代码和 Java 25，旧 intermediary 发布包不能直接复用。1.20.x 未实测，处于原版声明范围之外。

## 迁移分支的构建记录

迁移分支使用 Linux x86_64、OpenJDK 21.0.13 和 Gradle Wrapper 9.6.1 验证构建。上面的客户端实测结果只适用于原发布包。P2 和 P3 的提交编号已按署名更正后的历史更新，对应文件内容和产物校验值不变。

### Fabric 1.0 基线与修订版

| 工程 | 验证内容 | SHA-256 |
| --- | --- | --- |
| 原单模块 `431f086` | `sh gradlew build` 生成 `ProfileHub-1.0.jar`，源码与发布标签一致。另取同一提交离线重建，产物逐字节一致，与原发布包哈希不同 | `3e7550431d4186c679eef6b51ad1cf8c6ff95dd1cd37942c86fa91c1400f2245` |
| `legacy-fabric` 修订版 | `sh gradlew -p legacy-fabric build --offline` 生成 `ProfileHub-1.0+compat.jar`，与迁移目录前的修订包逐字节一致 | `e7d130e3d22bfb9a2a600a26fa8e14c4039bd188535af9d7193691cddb8add56` |

比较两份本地构建的 JAR，只有 `fabric.mod.json` 的内容变化，12 个 Java 类文件逐字节一致。修订版声明 `>=1.21 <1.21.6` 和 Java 21 以上，修正了项目地址与按键说明。未用修订包重复执行 12 版客户端矩阵。

### P1 三端测试包

验证提交 [`d5b43ad`](https://github.com/IsNotChangchengY/ProfileHub/commit/d5b43ad37079aebecddd2e92aefea597a75e6348)，目标为 Minecraft 1.21.5。**三个客户端均未启动，暂不声明游戏内兼容。**

| 构建依赖 | 最终 JAR | SHA-256 |
| --- | --- | --- |
| Fabric Loader 0.19.3 和 Fabric API `0.128.2+1.21.5` | `ProfileHub-1.0.0-dev.p1+mc1.21.5-fabric.jar` | `3beef1543fb8e7df72ce72a4bda132dbde01c07addc6030f70a22a62a7ccefa1` |
| Forge 55.1.18 | `ProfileHub-1.0.0-dev.p1+mc1.21.5-forge.jar` | `747bfee5f6ad3498fd8e6f4de9ad07927f4328211fffe7306fe6897127586149` |
| NeoForge 21.5.101 | `ProfileHub-1.0.0-dev.p1+mc1.21.5-neoforge.jar` | `d754761ea15376329a90b57d4629e08b7a8056c4353c73c8dc9c2af19146526f` |

- **构建**　使用[仓库中的命令](architectury-migration.md#构建与静态检查)完成联网构建，在两个检出目录使用同一份依赖缓存执行 `--offline --rerun-tasks`。各平台的离线产物与对应的联网产物逐字节一致。
- **静态检查**　[`verify_jars.py`](../scripts/verify_jars.py) 对三端最终包均检查通过，覆盖版本、原生客户端入口、公共初始化、图标、许可证、Mixin 注册和跨加载器引用。Fabric 的标题注入映射为 `method_25426` 和 `method_25394`，GUI 宽度调用为 `method_51421`。Forge 与 NeoForge 均使用 `init`、`render` 和 `guiWidth`。
- **检查脚本验证**　在临时副本中分别放宽 Minecraft 版本、混入其他平台元数据、加入随机命名的注入类，脚本均按预期报错。
- **待验证**　P1 包仅含初始化和标题 Mixin。客户端启动、菜单操作、旧配置互读和联机回归随功能移植分阶段完成。

### P2 共享配置

2026-12-13 用旧版解析器导出[七分类样例](../common/src/test/resources/profile-1.0.json)，另用全部 71 个白名单键生成测试数据。新旧代码分别导出、交叉读取和保存后，两组结果各自逐字节一致。用三端 JAR 中的配置类在临时目录进行双向互读，未启动客户端。

2026-12-14 重建 `b9e74cb`，公共层 9 项测试通过，三端构建和静态检查通过。三个 JAR 的校验值与前一天记录相同。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-1.0.0-dev.p2+mc1.21.5-fabric.jar` | `a3f4d18b31fc9a769358ac6cc4111797582710ceb0ae9c219f0984737c9cd10e` |
| `ProfileHub-1.0.0-dev.p2+mc1.21.5-forge.jar` | `c566cbe152f68be0014904077a679478fe73b8e2013dac6418ced04173d84416` |
| `ProfileHub-1.0.0-dev.p2+mc1.21.5-neoforge.jar` | `38270a82bdf25acac8823bf4b2fb2d8b045f7d772c291c428ccc6e2bf4035d52` |

### P3 共享界面

2026-12-14 验证 `95bfb5b`。Minecraft 1.21.5、JDK 21 和三端依赖沿用 P1。按[构建命令](architectury-migration.md#构建与静态检查)运行，公共层 14 项测试通过。工作区和 `git archive 95bfb5b` 导出的干净源码均完成离线重建，对应 JAR 逐字节一致。`verify_jars.py` 检查了入口、配置类、五个界面、标题 Mixin、悬停提示、边框、字符串绘制和退出调用。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-1.0.0-dev.p3+mc1.21.5-fabric.jar` | `d783f84e61dd799334d7f15cde296d1c0e170fe8230d1454edf19fdfda7ecc03` |
| `ProfileHub-1.0.0-dev.p3+mc1.21.5-forge.jar` | `2570bb51099cf73884633729b1c42081033c77b0660a88cfc05e0722a8112daf` |
| `ProfileHub-1.0.0-dev.p3+mc1.21.5-neoforge.jar` | `683dfdcfb859e9fe0554dc62672f83ec6b86b4faa6a848132cb0f593812ab870` |

**Fabric 客户端**　Linux 隔离演示实例，Loader 0.19.3、Fabric API `0.128.2+1.21.5`，独立游戏目录和临时 JVM `user.home`。以最终包完成以下检查。

1. 在 800×560、GUI 缩放 2 下，标题按钮及悬停提示可用。预置 37 份测试配置，列表分两页。保存 `ztest` 后自动显示第二页。核对 JSON 中视距为 `"8"`、语言为 `"en_us"`。确认删除后文件和保存提示一同消失。
2. 返回第一页，打开下文的 `Sample` 并加载，点击「退出游戏」。进程正常结束。对比保存前与退出后的 `options.txt`，仅视距从 8 改为 12、语言从 `en_us` 改为 `zh_cn`。跳跃键 `key.keyboard.j` 和资源包列表未变。
3. 把退出后的 `options.txt` 放入另一临时实例。通过额外的测试模组打开 `InitScreen`，点击「保存或加载配置」进入空列表，保存后核对视距 12、语言 `zh_cn`，返回后标题界面为中文。测试模组未打入成品包，P3 尚未自动触发引导或生成标记。

在 `f61163b` 对应的界面代码上还检查了缩放窗口至 640×480、输入框保留、详情滚动和取消删除。截断的 JSON 无法加载。临时移走 `options.txt` 时，加载失败并停留在详情页，恢复文件后可再次加载。

**P3 验证边界**　当时未测试自动引导、Forge、NeoForge、真实整合包、可选模组和联机。以上结果不扩大正式版支持范围。

### P4 Fabric 首次引导与回归

2026-12-15 在 Linux x86_64 上验证 `20bc177`，沿用 P1 的 Minecraft 1.21.5 和加载器版本。使用 JDK 21 和 Gradle Wrapper 9.6.1 执行[离线重建](architectury-migration.md#构建与静态检查)。公共层 21 项测试全部通过，三个最终包均通过 `verify_jars.py`。静态检查新增公共引导类、Fabric 客户端 tick 事件及其回调映射。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-1.0.0-dev.p4+mc1.21.5-fabric.jar` | `9bb9ed389256a1641700258c45dbf2085d37c93856a213189934b891d8e0b387` |
| `ProfileHub-1.0.0-dev.p4+mc1.21.5-forge.jar` | `28296f59076b5bf964a8729ab283a8523d07a829580292858f7b602edf334236` |
| `ProfileHub-1.0.0-dev.p4+mc1.21.5-neoforge.jar` | `96188d52c94371efc8171ce8a036f945fa2abc3275be89801129249debb394ff` |

**Fabric 测试环境**　Loader 0.19.3、Fabric API `0.128.2+1.21.5`，使用上表的 Fabric JAR 和演示模式。A、B 使用两个临时游戏目录和同一个临时 JVM `user.home`，两个实例都不预建引导标记。将 [1.0 七分类样例](../common/src/test/resources/profile-1.0.json) 复制为 `~/ProfileHub/Legacy.json`。预置三个模组的测试 JSON 和一份无关文件，未安装这些可选模组。

1. **A 首次启动**　启用原版辅助功能欢迎页，停留超过 40 tick，确认没有标记。点击继续后，标题界面就绪约两秒出现引导。此时只有 A 的 `config/profilehub_init` 存在。点击「跳过」回到标题。在 640×480 和 800×560、GUI 缩放 2 下，各有一个 Profiles 按钮，悬停提示可见。
2. **A 再次启动**　直接进入标题，标记未重写。保存 `alpha`，核对 25 个视频键、13 个音频键、1 个语言键、32 个辅助功能键和三份模拟模组配置，详情可滚动。临时移走 `options.txt` 后，加载报错并停留在详情页。恢复文件后，打开截断的 JSON，加载按钮禁用。用同名目录阻止保存，界面显示错误，目录保持原样。
3. **B 首次启动**　A 已有标记，B 仍出现引导。点击「保存或加载配置」能看到 `alpha` 和 `Legacy`。加载 `Legacy` 并确认退出。对比加载前后 `options.txt`，只有样例中的 7 个键变化，三份模拟模组配置与样例一致。
4. **B 第二次启动**　直接进入中文标题，视距从 6 变为 12。`options.txt` 与上次退出时逐字节一致。另存为 `beta`，取消删除后文件哈希不变，确认删除后文件和列表项消失。再加载 A 的 `alpha` 并退出，核对 71 个原版设置和三份模拟模组配置全部匹配。
5. **B 第三次启动**　标题恢复英文，视距为 8。配置列表只剩 `alpha` 和 `Legacy`。重启前后 `options.txt` 逐字节一致，71 个设置和三份模拟模组配置仍与 `alpha` 匹配。B 的跳跃键保留 K，未改为 A 的 J。B 的所有按键、资源包列表和无关文件未变。

五次启动均正常退出，每次只记录一条 ProfileHub 初始化日志。两个实例的标记均为独立的空文件，后续启动未重写。B 操作期间，A 的 `options.txt`、四份测试 JSON 和两份原始共享配置的 SHA-256 均未变化。

**重启发现的兼容问题**　`76dad23` 应用旧样例后，磁盘上的 `soundDevice:扬声器: USB` 在游戏重读时被截断为 `soundDevice:"扬声器"`。`20bc177` 将裸设备名作为 JSON 字符串写入，已有引号的值不重复编码。重启和另存后均保留完整的 `扬声器: USB`，旧版样例文件未改动。

**验证边界**　演示客户端仅加载菜单测试所需资源，日志中的缺失音效、Yggdrasil 公钥和 Realms 请求失败未影响本地测试。Forge、NeoForge 尚未启动，真实整合包、音频硬件、可选模组运行行为和联机仍待验证。该结果不扩大正式版支持范围。

### P5 Forge 与 NeoForge

2026-12-15 验证 `ed0d241`。Minecraft 1.21.5、JDK 21.0.13、Gradle Wrapper 9.6.1 和 P1 锁定的加载器版本。以下结果只适用于开发测试包。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-1.0.0-dev.p5+mc1.21.5-fabric.jar` | `afac6394da915414216c83a0f5a130a67e11dc6803eee898f3310ceb6c9ff502` |
| `ProfileHub-1.0.0-dev.p5+mc1.21.5-forge.jar` | `a0b3bb15a44fc3fa5e9d7995f859ad583010268be32b2a40b51ea514c3ec2d21` |
| `ProfileHub-1.0.0-dev.p5+mc1.21.5-neoforge.jar` | `2c54b8b894012086bbc66e44121731e274556e6db34a194ede5778e656f6cd11` |

**自动化测试与构建**　按[构建命令](architectury-migration.md#构建与静态检查)完成三端联网构建和离线强制重建，再从 `git archive ed0d241` 导出的干净源码离线重建。三轮对应 JAR 的 SHA-256 一致。公共层 22 项测试通过，含重复初始化、注册次数及模组查询。三个平台模块没有单独的 JUnit 测试。

**静态检查**　三个最终包均通过 [verify_jars.py](../scripts/verify_jars.py)。核对原生入口、客户端声明、结束事件、注册调用点、模组查询、公共回调和映射。公共类未引用加载器类，未引入 Architectury API。在临时的 `javap` 输出中分别模拟重复注册、改用开始事件和缺失查询方法，三端均检出错误。

**Forge 启动警告**　首次试装时，Forge 55.1.18 在进入标题前显示 `failed to load a valid ResourcePackInfo`。日志为 `Missing metadata in pack mod:profilehub`。`e9193d3` 补入 [pack.mcmeta](../forge/src/main/resources/pack.mcmeta)，格式为 55。新检查能拒绝缺失元数据的旧包，换用上表中的 Forge 包和全新目录后警告消失。

**客户端实测**　Linux x86_64、Xvfb、演示模式、800×560、GUI 缩放 2。使用官方安装器准备 Forge 55.1.18 和 NeoForge 21.5.101，分别把对应的最终 JAR 放入实例 `mods/`。每端两个游戏目录，均不预建标记。所有实例共用一个临时 JVM `user.home`，预置下文的 `Sample.json`。首次启动用临时 Java 观察工具读取界面、遮罩和模组查询结果，不修改游戏类或发行包。二次启动不带观察工具。

| 平台 | 实例 A 首次启动 | 实例 A 二次启动 | 实例 B 首次启动 |
| --- | --- | --- | --- |
| Forge 55.1.18 | 欢迎页和辅助功能设置未被打断。引导、跳过、标题入口和配置操作通过 | 中文标题，视距 12，未重复引导 | 标题上的 `ForgeLoadingOverlay` 消失约 2 秒后显示引导 |
| NeoForge 21.5.101 | 欢迎页和辅助功能设置未被打断。引导、跳过、标题入口和配置操作通过 | 中文标题，视距 12，未重复引导 | 标题上的 `NeoForgeLoadingOverlay` 消失约 2 秒后显示引导 |

1. **引导与隔离**　A 启用原版欢迎页，在辅助功能设置停留超过 40 tick，均无标记。继续进入标题约两秒后显示引导。跳过后只有一个 Profiles 按钮，悬停提示可见。B 关闭原版欢迎页，观察到标题已就绪但仍有加载遮罩时未写标记。引导出现后点击「保存或加载配置」进入列表。四个实例各自生成独立的空文件 `config/profilehub_init`。
2. **保存与删除**　两端分别保存 `forge`、`neoforge`。两份 JSON 都有 25 个视频键、13 个音频键、1 个语言键和 32 个辅助功能键，逐项匹配当前实例。详情可滚动。取消删除后文件逐字节不变，确认删除后文件和列表项消失。
3. **加载与重启**　两端分别加载 `Sample` 后点击「退出游戏」。核对 `options.txt` 只有视距从 8 改为 12、语言从 `en_us` 改为 `zh_cn`，跳跃键 J 和资源包列表未变。再次启动后在视频设置中确认视距，能从标题打开列表。退出后选项文件与上次退出时逐字节一致，标记文件的修改时间未变。
4. **模组查询与注册**　两个平台都识别出 `minecraft`、`profilehub` 和自身加载器，对另一加载器、未安装的 `sodium` 和虚构 ID 返回否。上表六次启动均正常退出，每次只有一条初始化日志。

**Fabric 补测**　Loader 0.19.3、Fabric API `0.128.2+1.21.5`，另用一个新实例启动一次。欢迎页无标记，继续后显示引导。跳过、悬停提示、打开 Profiles 列表和正常退出通过。查询能识别 `fabricloader`、`fabric-api`、`profilehub` 和 `minecraft`，对 `forge`、`neoforge` 和虚构 ID 返回否。未在 P5 重跑 P4 的全部 Fabric 场景。

**验证边界**　仅准备菜单所需资源，缺失音效、Yggdrasil 公钥及 Realms 请求失败未影响本地菜单测试。尚未完成三端双向配置互通、真实整合包、可选模组实际运行、音频硬件或连接未装 ProfileHub 的服务器验证。正式版支持范围不变。

### P6 三端客户端与配置互通

2026-12-16 验证 [a910165](https://github.com/IsNotChangchengY/ProfileHub/commit/a9101651d2c4b3d315cc891a7c479c6dc5a56d11)。以下记录针对 Minecraft 1.21.5 开发包，Fabric 1.0 的正式支持范围不变。先重建 P5 的 `e7a3df5`，22 项测试通过，三个包分别匹配上表的 SHA-256。

#### 构建与静态检查

Linux x86_64、OpenJDK 21.0.13、Gradle Wrapper 9.6.1、Architectury Plugin 3.5.170、Architectury Loom 1.17.495、Mojang 官方映射。Fabric Loader 0.19.3 与 Fabric API `0.128.2+1.21.5`、Forge 55.1.18、NeoForge 21.5.101。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-1.0.0-dev.p6+mc1.21.5-fabric.jar` | `a3fcde7871b5dcafd89edeb1981796e64e68f635b02c439e6556a5a99f3681b1` |
| `ProfileHub-1.0.0-dev.p6+mc1.21.5-forge.jar` | `fe75b5c63a1805d502ded371b293f503e407ca474361bf41f7f7ca90c1b1ea14` |
| `ProfileHub-1.0.0-dev.p6+mc1.21.5-neoforge.jar` | `49bab6ad90c459e01abb84f31eb71d302dd1bcd6aad4f016e005a74d280ee989` |

- 按[构建命令](architectury-migration.md#构建与静态检查)完成联网构建、离线强制重建，再将 `git archive a910165` 导入新目录离线强制重建。每轮均执行 `verify_jars.py`，三轮对应 JAR 逐字节一致。
- [公共层测试](../common/src/test/java/org/profilehub)共 30 项，失败、错误、跳过均为 0。新增 5 项失败路径测试和 3 项文件互读测试（含两种传递顺序）。平台模块没有单独的 JUnit 测试。
- [检查脚本](../scripts/verify_jars.py)在 P5 的入口、客户端边界、事件、Mixin 和映射检查之外，核对确认回调中应用与退出的调用顺序及调用点数量。临时修改三端的 `javap` 输出，模拟缺失确认回调、重复应用和缺失退出，9 种情况均被检出。公共层无加载器类引用，未增加 Architectury API 运行时依赖。

#### 复现的缺陷与变化

1. `84a49fc` 修复空配置、仅含非白名单原版键的配置及错误 JSON 结构可被读取的问题。原先截断的模组 JSON 会被当作空分类，覆盖同名存档。现在保存时区分缺失文件和损坏文件，后者报错。仍允许省略分类及只含非空模组分类的配置。
2. `8fd11c0` 修复 `config` 路径异常或后续模组文件不可写时，原版设置可能已被改动的问题。写入前检查路径、文件类型和权限，拒绝向符号链接形式的 `options.txt`、`config` 目录或目标模组文件写入。检查与实际写入之间仍可能发生权限变化、磁盘写满等错误，尚无跨文件回退。
3. `70f73ec` 修复「稍后退出」导致的设置回退。用 P5 Fabric 包加载旧样例后，磁盘已变为视距 12、语言 `zh_cn`。选择「稍后退出」，打开原版选项并点「完成」，视距和语言回到 8 和 `en_us`，正常退出后仍是旧值。1.21.5 的 `OptionsScreen.removed()` 会调用 `Options.save()`。P6 在确认时重新读取配置，应用成功就请求退出，取消或 Esc 返回详情。

#### 客户端环境与步骤

三端通过原生入口启动。Fabric 使用官方 Loader 启动配置，Forge 与 NeoForge 由对应官方安装器准备。运行 1.21.5 演示客户端，使用 Xvfb、Mesa llvmpipe 和 OpenAL 空驱动。每端有独立的游戏目录，在 JVM 参数里指定同一个临时 `user.home`。只有 `~/ProfileHub/` 用于共享配置。每个实例均核对 `mods/` 中的 ProfileHub 与上表对应 JAR 逐字节相同。

通过窗口输入操作真实菜单，用临时 Java 观察工具读取界面、遮罩、加载器查询结果及游戏内选项，不修改模组或游戏字节码。模拟文件与真实模组分开运行。以下步骤可在三个临时实例中复测。

1. 每端预置不同的语言、视距、音乐音量、自动跳跃、灵敏度和中文设备名。Fabric、Forge、NeoForge 的跳跃键依次设为 J、L、K，各选择一个不同的本地资源包。创建独立的无关文件和三份带本地字段的模拟模组 JSON。共享目录放入 36 份分页样例和未改动的 [1.0 样例](../common/src/test/resources/profile-1.0.json)。
2. 首次启动时不创建引导标记。分别在加载遮罩和原版辅助功能欢迎页观察标记，欢迎页停留超过 40 tick。继续进入标题，看到引导后跳过。800×560、640×480 使用 GUI 缩放 2，缩至 560×420 后实际缩放为 1。检查 Profiles 按钮数量和悬停提示。翻页、保存至末页、滚动非空详情。取消删除后比较文件哈希，确认删除后检查文件和列表。
3. 每端先保存自己的初始配置。按 Fabric → NeoForge → Forge → Fabric 的顺序，分别导入发送端原先保存的文件。每次确认后等待游戏正常退出，重新启动接收端，读取游戏内语言、视距、音乐音量、自动跳跃、灵敏度、垂直同步和音频设备名。打开原版选项点「完成」触发游戏保存，再逐项比较 25 个视频、13 个音频、1 个语言和 32 个辅助功能设置，另存为新配置。
4. 反向使用上一步重启后另存的配置，让每次加载都实际改变目标值。逐次检查原始共享文件、其他实例、引导标记修改时间、本地按键、资源包列表、无关文件和三个模拟模组文件。不要对三个目标重复导入同一组值。

#### 三端矩阵

| 接收端 | 初始语言、视距、音乐 | 正向来源与重启结果 | 反向来源与重启结果 |
| --- | --- | --- | --- |
| Fabric | `en_us`、8、0.25 | Forge → `en_gb`、14、0.75 | NeoForge → `en_us`、8、0.25 |
| Forge | `en_gb`、14、0.75 | NeoForge → `zh_cn`、10、0.5 | Fabric → `en_gb`、14、0.75 |
| NeoForge | `zh_cn`、10、0.5 | Fabric → `en_us`、8、0.25 | Forge → `zh_cn`、10、0.5 |

**启动统计**　6 个隔离实例共 19 次启动，均正常退出。Fabric 8 次（主矩阵 6、真实模组 2），Forge 5 次（主矩阵 4、异常路径 1），NeoForge 6 次（主矩阵 4、真实模组 2）。每次只有一条初始化日志。重复注册另由公共层单测核对。

**主矩阵**　三个实例各自通过首次引导、跳过、二次启动、标题入口和悬停、两种缩放、分页、保存、非空详情滚动、取消删除和确认删除。加载遮罩、原版欢迎页没有被打断。每端只有一个 Profiles 按钮。三个标记是不同的空文件，跳过后的修改时间不变。

**两轮互通**　正向 Fabric → NeoForge → Forge → Fabric，反向 Fabric → Forge → NeoForge → Fabric。六次都经菜单应用并退出，重启后运行时读数正确，原版重新保存后 71 项全部匹配，另存的七分类 JSON 和对应发送端的源文件逐字节一致。所有按键、资源包选择、不兼容资源包列表和无关文件均保持本地值。每次检查其他实例的选项、模组文件和标记，未发现串写。原始共享文件未被改动。

**1.0 互读**　三端各自打开样例详情（19 行，含分类标题），应用并正常退出。重启后运行时确认中文、视距 12、音乐 0.1、自动跳跃关、灵敏度 0.35、垂直同步开和完整设备名 `扬声器: USB`。重新保存后，样例的七个原版键按预期生效，其他 64 个白名单键保留，三份模组 JSON 与样例一致。设备名在 `options.txt` 中有 JSON 引号，样例原件未改变。三端另存文件逐字节相同。

单独编译 `legacy-fabric` 的原始解析器，并分别使用三个 P6 JAR 的解析器，读取再写出旧样例、主矩阵的 12 份新导出及真实模组测试的 6 份新导出。每个输出均与对应输入逐字节一致。没有在 Fabric 1.0 游戏客户端重复测试。

#### 可选模组

**模拟文件**　主矩阵未安装三个可选模组。即便未安装，也会导出存在的文件并按非空分类整份覆盖目标，目标额外字段会消失。文件测试确认非空分类还能新建缺少的文件，空分类不改动本地文件。安装状态查询未用于导入决策。

**真实模组**　另建两个实例，用 Modrinth 标注支持 Minecraft 1.21.5 和对应加载器的版本，按发布文件 SHA-1 校验。下表记录在模组运行时读取的值，未验证实际画面特效或性能。

| 平台 | [Sodium](https://modrinth.com/mod/sodium) 0.6.13 | [Sodium Extra](https://modrinth.com/mod/sodium-extra) 0.6.3 | [Mod Menu](https://modrinth.com/mod/modmenu) 14.0.2 |
| --- | --- | --- | --- |
| Fabric | 区块构建线程 0 → 2 | 水动画开 → 关，ID `sodium-extra` | 紧凑列表关 → 开 |
| NeoForge | 区块构建线程 0 → 2 | 水动画开 → 关，ID `sodium_extra` | 未找到对应构建 |
| Forge | 未找到对应构建 | 未找到对应构建 | 未找到对应构建 |

两个实例启动前均没有可选模组配置。进入菜单时模组已自行生成文件。先保存并核对生成的 JSON，再临时移走这些文件，模拟模组已加载但文件尚未生成的状态。再次保存得到空分类。用第一份导出制作测试输入，修改上表字段、视距和 Fabric 的 Mod Menu 更新检查开关。导入后文件重建，正常退出，重启时读取模组内存值并另存，所有对应模组分类与测试输入一致。未用损坏文件启动真实模组。

#### 异常路径与边界

- JUnit 在临时目录覆盖路径穿越、空白或含冒号的非法名称、中文和含空格及括号的有效名称、同名覆盖、删除不存在的文件、缺失分类、跨实例链接、异常目录和多行值。使用 `空白 + (2)` 验证有效同名保存会替换旧文件。
- Forge 另用隔离实例做界面故障测试。空文件、空对象、截断 JSON、错误分类类型和仅含非白名单键的配置都禁用加载。模拟模组 JSON 损坏时，同名保存失败且存档哈希未变。用同名目录替换待删文件，界面提示失败，目录保留。
- 点击加载后取消或按 Esc 均未改动选项和模组文件，进入原版设置重新保存后仍为原值。确认时分别移走 `options.txt`、设为只读、将 `modmenu.json` 设为只读、用普通文件代替 `config` 目录、将待加载配置换成空对象。五次均显示加载失败并返回详情，没有退出、误报成功或改动其他文件。
- 三端分别用关闭原版欢迎页的附加实例，观察标题界面已经出现但仍有加载遮罩时不写标记，遮罩消失约两秒后才显示引导。
- **联机未验证。** 演示模式的标题界面没有多人游戏入口，测试环境没有具备多人权限的账号。未启动本地服务器，未连接公共游戏服务器。元数据、客户端类隔离与事件检查不能证明握手通过。后续使用有权限的账号，逐端连接仅监听本地且不安装 ProfileHub 的 1.21.5 隔离服务器，核对进入世界和双方日志。
- 仅准备菜单所需资源。日志里有 Yggdrasil、Realms、模组更新检查请求失败及 Sodium Extra 映射文件警告，未阻止本次测试。未验证完整整合包、物理音频设备、世界内性能、其他系统和游戏版本。P7 交接见[构建与交付](architectury-migration.md#p7-自动构建与交付)。

### P7 构建与交付

2026-12-16 验证 [f681d58](https://github.com/IsNotChangchengY/ProfileHub/commit/f681d58a1e58113949567da27e6ad82c348ead4c)。工作流与操作步骤见[交付手册](build-and-delivery.md)。复核迁移分支 P6 的 `7a002b2` 时，30 项测试通过，三个成品摘要均与 P6 表格相同。P7 未修改客户端、配置格式、资源、映射或打包结构。解压对比两个版本，只有各自的加载器元数据文件变化。

| 最终 JAR | SHA-256 |
| --- | --- |
| `ProfileHub-1.0.0-dev.p7+mc1.21.5-fabric.jar` | `4a78f96f654a303608e6399903fa833a217ed657fed0c36dbf8d3da89c652e84` |
| `ProfileHub-1.0.0-dev.p7+mc1.21.5-forge.jar` | `9baa40688172ff6aa4a552699dd9a855f789ec2492a1ff7928bba7b53411ae0f` |
| `ProfileHub-1.0.0-dev.p7+mc1.21.5-neoforge.jar` | `d86f83b08cbea97499a412eabdc43a58c70755c6a704a5b04068c0b37c7c9c41` |

#### 构建证据

- **本地**　Linux x86_64、OpenJDK 21.0.13、Python 3.12.14。默认 Java 环境缺少编译器，改用完整 JDK 后成功。沿用 P6 的 Gradle 9.6.1、Architectury Plugin 3.5.170、Loom 1.17.495、Mojang 映射和三端版本。联网构建、`--offline --rerun-tasks`、`git archive f681d58` 导出的干净源码离线强制重建均成功。联网轮复用了已通过的公共测试结果，两轮离线均重新执行 24 个任务。三轮逐端通过静态检查、SHA-256 和 `cmp` 比较。
- **GitHub Actions**　迁移分支 push 触发[运行 49805669699](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/49805669699)，[任务日志](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/49805669699/job/153449000133)记录 Ubuntu 24.04、Temurin 21.0.13.1+2、Python 3.12.16 和 Gradle 9.6.1。Wrapper JAR 验证通过，首次无缓存命中，构建成功并保存缓存。公共层 7 份 XML 合计 30 项 JUnit，失败、错误、跳过均为 0。三端 build、静态检查、严格摘要校验、9 项 Python 交付测试和上传均通过。
- **下载复核**　云端 GitHub CLI 在重定向下载时收到 403，改用 GitHub 连接器获取日志和五份 ZIP。逐份比对 GitHub 返回的外层 SHA-256，三个加载器归档各只有一个对应成品，另两份分别包含 `SHA256SUMS` 和 JUnit XML/HTML 报告。解压后重新验证元数据、字节码和摘要，三个 JAR 及摘要文件与本地交付目录逐字节一致。未触发 PR、手动或 main 构建。
- **故障验证**　YAML 解析、actionlint 1.7.12、官方 Action 版本与输入参数核对通过。临时副本中填入错误 ZIP 摘要会阻止 Wrapper 启动。另加一个故意失败的 JUnit 用例，31 项中 1 项失败，Gradle 退出码为 1，单独运行整理脚本也拒绝生成交付目录。临时 JAR 测试拒绝缺包、损坏、错误平台、内部版本错误、改名开发包、错误摘要和额外文件。真实 P6 与 P7 包同目录时只收集 P7。

#### CI 成品客户端抽测

在 Linux x86_64 上使用 Xvfb、Mesa llvmpipe、OpenAL 空驱动和 Minecraft 1.21.5 演示模式。窗口 800×560，GUI 缩放 2。每端独立游戏目录和临时 JVM `user.home`。Fabric 采用官方 Loader 启动配置，Forge 和 NeoForge 采用各自官方安装器。逐端核对实际装入 `mods/` 的 JAR 与运行 49805669699 下载并验证的成品相同。

| 平台 | 首次启动 | 应用后重启 |
| --- | --- | --- |
| Fabric Loader 0.19.3 和 Fabric API `0.128.2+1.21.5` | 引导、标题入口、保存、详情和确认退出通过 | 中文标题、原版选项重新保存、另存通过 |
| Forge 55.1.18 | 引导、标题入口、保存、详情和确认退出通过 | 中文标题、原版选项重新保存、另存通过 |
| NeoForge 21.5.101 | 引导、标题入口、保存、详情和确认退出通过 | 中文标题、原版选项重新保存、另存通过 |

1. 预置未改动的 [1.0 样例](../common/src/test/resources/profile-1.0.json)，不预建引导标记。跳过引导，从标题的 Profiles 进入列表，先保存当前配置。打开旧样例的非空详情，点击「加载配置」和「应用并退出」。
2. 重启后进入原版选项，点击完成，再从 Profiles 另存。三端均从英文变为中文，视距 8 → 12，音乐 1.0 → 0.1，灵敏度 0.5 → 0.35，垂直同步开启，自动跳跃保持关闭，保留完整的 `扬声器: USB` 和本地跳跃键 J。逐端比对所有 71 个原版键和三个模拟模组分类，样例七个原版键按预期应用，其他 64 项保留。三端另存结果逐字节一致，原始样例未变。应用退出与原版重新保存后的 `options.txt` 逐字节一致。
3. 三个实例各两次，六次均正常退出，每次一条 ProfileHub 初始化日志。引导标记各自独立，重启时未重写。另用本地 Fabric 包预跑时，隔离资源目录缺少全景图等菜单文件，首次预跑中止。按 Mojang 索引补齐并校验资源后重新测试通过，预跑不计入上述六次。NeoForge 第一轮重启后的窗口脚本套用了其他平台的按钮位置，没有打开原版选项和正常退出，超时中止。按实际演示菜单坐标修正临时脚本，换新实例重测，表中只计完整通过的轮次。

**范围**　只验证菜单与本地设置。演示模式没有多人入口，未连接未安装 ProfileHub 的服务器。资源仅按菜单测试准备，缺失音效、Yggdrasil、Realms 及更新检查请求异常未阻止本次抽测。没有重复 P6 的双向矩阵和真实可选模组测试，也没有验证大型整合包、物理音频、其他系统、其他游戏版本和多文件故障恢复。尚未正式发布。

### 2.0 交付复核

P1 至 P8 都属于 ProfileHub 2.0.0 的重构周期。上文各阶段的包名及校验值对应当时的实际构建。2026-12-17 验证 [b269707](https://github.com/IsNotChangchengY/ProfileHub/commit/b26970791b17970e366b41bd1e085efb22faca4d)，仅限 Minecraft 1.21.5。未创建发布标签或 GitHub Release。

| 分支构建成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `3dd174270f26c03405d5f726398686d00e1449c7e11327a9b1f43a6c24cfbccd` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `1f9479edf91bab9beb4b295fdf16c8eec940b6e154602ab24e8a6721d374a59e` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `539cef289106b354a31080b1d47313e4826d11cf6567f606a00a0fac996c662c` |

- **构建**　Linux、OpenJDK 21.0.13、Gradle 9.6.1，沿用 P7 三端依赖。联网构建及 `git archive b269707` 干净源码离线强制重建成功。[分支 push 运行 50001902122](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/50001902122) 使用 Temurin 21.0.13.1+2 和 Python 3.12.16，Wrapper 验证、30 项 JUnit、14 项 Python 测试、三端构建与检查均通过，发布任务跳过。下载 5 份 Artifact，核对外层摘要和 7 份 XML。三个 JAR 和校验文件与本地两轮输出逐字节一致。
- **归档检查**　空类、截断的类、内部类名与路径不符、日志和额外类等均被拒绝。对三端真实开发包只改名或把清单移到首项，检查均失败。原 P7 成品仍通过。尚未处理本地许可证换行差异及只剩部分 JUnit 报告时的完整性判定。
- **发布演练**　工作流通过 actionlint 1.7.12。分别使用 `v2.0.0` 和临时 `v2.1.0` 说明运行标签构建命令，核对版本、三个 JAR 和 Markdown 路径。用替身记录 `gh` 参数，模拟标签指向变化、非法标签、空白或缺失说明、附件缺失、错误平台及多余文件，均在调用发布命令前中止。未实测 GitHub 的标签事件、跨任务下载和公开发布。操作步骤见[交付手册](build-and-delivery.md#按标签发布)。
- **客户端边界**　与 [P7 分支运行 49808599400](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/49808599400) 逐条目比较，三个包只有各自加载器元数据中的版本号变化。本轮没有重跑客户端或联机测试。正式发布前仍按下方清单验证候选包。

## 如何复现 1.0 的测试

1. 每个版本使用独立游戏目录和临时 JVM `user.home`，仅放入上表对应的 Fabric API 与校验过的 1.0 发布包。使用客户端 JVM 参数 `-Duser.home=<临时绝对路径>`。测试数据不得指向日常使用的配置库。
2. 在实例的 `options.txt` 设 `lang:en_us`、`renderDistance:8`、`guiScale:2`。原测试窗口为 800×560，预建 `config/profilehub_init` 以跳过引导。将以下内容保存到临时主目录的 `ProfileHub/Sample.json`。

```json
{
  "video": { "renderDistance": "12" },
  "language": { "lang": "zh_cn" }
}
```

3. 进入标题界面，点击 Profiles，保存为 `ztest`。核对 `ztest.json` 中的视距为 `"8"`、语言为 `"en_us"`。
4. 打开 `Sample`，确认详情可渲染，再点击加载和确认退出。检查正常退出后 `options.txt` 中有 `renderDistance:12` 与 `lang:zh_cn`。失败时记录首条与 ProfileHub 有关的异常、源码行和最后完成的步骤。

本轮只核对了上述读写和退出后的文件。未测试再次启动后生效、真实整合包、可选模组、首次引导、删除和联机。

## 迁移后新增验收项

以 [P6 记录](#p6-三端客户端与配置互通)为基线。后续每次交付用同一版本的三个最终包复测，记录提交、JAR 校验值、游戏和加载器版本、依赖版本、测试步骤与结果。

- 每个平台使用自己的游戏目录。首次安装时在没有标记的情况下检查引导、跳过、再次启动。切换窗口大小后标题入口只有一个，按钮和悬停提示可用。
- 除上述最小样例外，再用 1.0 完整 JSON 测试保存、列表、详情滚动、应用、取消删除、确认删除、退出并手动重启。核对按键、资源包和不相关配置未改变。
- 互通测试仅共享一个临时主目录。分别走 Fabric → NeoForge → Forge → Fabric 和反向流程。每端保存一份、读取上一端生成的一份，验证引导标记仍然按实例隔离。
- 对可选模组覆盖已安装、未安装和目标配置缺失三种状态。使用临时数据复现损坏 JSON、缺少 `options.txt`、写入失败，按[智能导入验收条件](smart-import.md)追踪已知问题和修复。
- 验证客户端能连接未安装 ProfileHub 的服务器。发布说明按实际通过的组合填写，单独列出未测项。

## P8 智能导入回归边界

### SI-1 只读比较

2026-12-19 在交接提交 `da7d8ce` 上完成[比较器 aa8b407](https://github.com/IsNotChangchengY/ProfileHub/commit/aa8b40797aa0a27f7a6c87011b5b6a5fb5f37512)，以[测试提交 7fb9de3](https://github.com/IsNotChangchengY/ProfileHub/commit/7fb9de31340af318f678107deb9ad9c5e8588f6d) 验收。版本仍为 2.0.0，目标 Minecraft 1.21.5。沿用 P7 的 Fabric Loader 0.19.3、Fabric API `0.128.2+1.21.5`、Forge 55.1.18、NeoForge 21.5.101。

| 分支构建成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `19d22302c387865568b6f0b75a3250d9162c990e0bcc9429a2e8a76601715c6c` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `053cc120e7ca9f0626b76ac36a256c7e07b68ad1e3a182d88d956cf4ceeee92c` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `b9d6b05870f37d8f1d09e0f61a2917bddde7988962797ae5757303c7f947f4bf` |

- **文件级**　[SI-1 验收记录](smart-import-testing.md#si-1-验收记录)覆盖 T01–T09、T19、T20 的只读部分。最小场景 4 项变化，默认选 3 项，保留视距，跳过 2 项。完整临时目录与文件字节不变。测试使用模拟能力和模组文件。
- **本地**　Linux x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Python 3.12.14。按[交付手册](build-and-delivery.md#本地构建)跑完 129 项 JUnit（原有 30、新增 99，失败、错误和跳过均为 0）、三端构建、归档检查、14 项 Python 测试和严格摘要校验。单独用 JDK 21、Gson 2.11.0 和 `OptionsCategory` 编译 `importer` 成功。检查脚本逐端核对新增 15 个类文件及游戏、加载器依赖边界。用 `git archive 7fb9de3` 导出干净源码，追加 `--offline --rerun-tasks` 重跑 24 个任务，三个 JAR 与 `SHA256SUMS` 均和首轮逐字节一致。
- **GitHub Actions**　[分支运行 50513778938](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/50513778938) 成功，[构建日志](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/50513778938/job/155863635798) 中提交、测试数量及三端摘要与本地一致，发布任务跳过。
- **未测范围**　尚未接入 GUI 和真实环境查询，未启动客户端，未验证物理设备、可选模组实际运行、整合包或联机。配置格式与 P6 的全量应用和退出路径保持不变。下阶段按 [SI-2 清单](smart-import-testing.md#si-2-预览与选择)验证界面，禁止将选择交给旧的全量写入。

### SI-2 预览与选择

2026-12-20 以 `610bedd` 为基线，[功能 a30214b](https://github.com/IsNotChangchengY/ProfileHub/commit/a30214bbf52d4c097d71c11adbae9290bf737081)、[测试 94a5ea9](https://github.com/IsNotChangchengY/ProfileHub/commit/94a5ea968e05e0e78d031f9a9c1d9e383c09ae67) 在原有三端版本上接入只读选择。配置存储和旧版应用方法保持不变。

| 分支构建成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `78e27fe78dea671cd54a4251b077b18b68db4814404849850c813aa6b22990ca` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `fd868f28c7c1a01dbc7c482da20da640b94f6385becfbe6d0021f930aacf4f42` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `7da1fdcc60c239c81efc743b7e180488ed47888d074a660ecc7629051ce09ced` |

- **本地**　Linux x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Python 3.12.14。按[交付手册](build-and-delivery.md#本地构建)运行 137 项 JUnit（新增 8 项，失败、错误和跳过均为 0）、三端构建、归档检查、15 项 Python 测试、交付整理与严格校验，均通过。用 `git archive 94a5ea9` 导出干净源码，追加 `--offline --rerun-tasks` 执行全部 24 个 Gradle 任务，三个 JAR 和 `SHA256SUMS` 均与首轮逐字节一致。
- **GitHub Actions**　[分支运行 50582269979](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/50582269979) 成功。[日志](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/50582269979/job/156077833025) 中提交、测试数量和三端 SHA-256 与本地一致，发布任务跳过。
- **Fabric 客户端**　使用上表 Fabric 包、Minecraft 1.21.5 演示模式、Fabric Loader 0.19.3、Fabric API `0.128.2+1.21.5`、隔离的游戏目录和 JVM 主目录、Xorg 虚拟显示、Mesa 软件渲染和 OpenAL 空输出。标题进入、保存、比较、只读清单、返回与取消均通过，见[详细用例](smart-import-testing.md#si-2-验收记录)。最小场景默认选 3 项、保留 1 项、跳过 2 项。另测原样 1.0 样例，视距 8 → 12 未选，无法使用的音频设备和缺失模组项被跳过。
- **P6 独立回归**　恢复完整测试输入，从「旧版加载…」选择只含视距和语言的配置。Esc 和「取消」均不写入或退出。确认「应用并退出」后进程返回 0，磁盘仅 `renderDistance` 从 8 改为 12、`lang` 从 `en_us` 改为 `zh_cn`。重启后界面为中文，视频设置显示 12 区块。打开原版选项并点「完成」，再次导出七分类 JSON，71 个原版字段中其余 69 项完全相同，`options.txt` 与确认退出后逐字节一致。引导标记和共享原件保持不变。
- **限制**　演示环境出现账号属性、公钥与 Realms 请求失败和原版着色器警告。未测试联机、物理音频与触屏、可选模组实装、整合包、Forge 和 NeoForge 的本阶段游戏内界面。SI-3 前无选择性写入，备份、回滚与撤销均未验证。

### SI-3 原版选择性写入

2026-12-21 从 `d77e4cd` 接手。[功能 612275b](https://github.com/IsNotChangchengY/ProfileHub/commit/612275b) 和[测试 f441c21](https://github.com/IsNotChangchengY/ProfileHub/commit/f441c21) 保持 2.0.0、Minecraft 1.21.5、Fabric Loader 0.19.3、Fabric API `0.128.2+1.21.5`、Forge 55.1.18 和 NeoForge 21.5.101。

| 分支构建成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `b7485594e27b931a402b02978a2ccb2dc06e16c62cf17cd5cb12d1307a42e49c` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `22a9473cbdc7eda02b9c1ef1535923e1e75dc74a9468b0ebddf6736d07853b18` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `73cee4439a30b9c3677c8dc8a18cf413d32b225251fe588ceb38a5989d8164f9` |

- **自动化**　Linux x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Python 3.12.14。179 项 JUnit（新增 42 项，失败、错误、跳过均为 0）、16 项交付测试、三端构建、静态校验、`--stage`、严格摘要检查和 `--check-dir` 均通过。详见[写入与故障验收](smart-import-testing.md#si-3-验收记录)。
- **复现**　`git archive f441c21` 导出干净源码，离线强制重跑全部 24 个 Gradle 任务。按交付手册在本地用 `v2.0.0` 参数核验说明、版本与 `--stage-release` 三个 JAR，再核验分支交付目录。三端 JAR 和分支摘要文件均逐字节一致。没有创建或推送标签。
- **Fabric 客户端**　用上表 Fabric 成品、隔离的演示实例和 JVM 主目录，Xorg 虚拟显示、Mesa 软件渲染、OpenAL 空驱动，界面缩放 2。验证标题入口、保存、详情、Esc、取消、过期计划、只读目标、应用退出、重启和原版选项保存。成功退出和重启后退出均返回 0。71 项仅改变语言、音乐和鼠标灵敏度，视距保持 8，按键、资源包、引导标记与共享原件不变。
- **限制**　演示环境仅准备菜单相关资源，缺失音效及账号、公钥请求错误与本地验收分开记录。多文件故障和中断仅由测试注入，未做实机断电测试。未验证 Forge、NeoForge 的本阶段界面、真实整合包、可选模组、实体音频、触屏及联机。没有实现主动撤销和模组逐项写入。

### SI-4 结果展示与撤销

2026-12-22 以 `11f57e0` 为基线，[功能 e80f908](https://github.com/IsNotChangchengY/ProfileHub/commit/e80f908)、[测试 69046d8](https://github.com/IsNotChangchengY/ProfileHub/commit/69046d8)。ProfileHub 2.0.0、Minecraft 1.21.5、Fabric Loader 0.19.3、Fabric API `0.128.2+1.21.5`、Forge 55.1.18、NeoForge 21.5.101。

| 分支构建成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `1b5b637a91ef055c4009d6efaada88c50bfedbef1c40adf572f6bff3d3beccb4` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `5ac06537f1c27e01954af1dd758ed96507eef25aa654563589833fda5598461d` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `0678bea77c46c00479e657ace6655ec543aeecbd5561c51f528f759780c1cc1c` |

- **自动化**　Linux x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Python 3.12.14。214 项 JUnit（新增 35 项，失败、错误和跳过均为 0）、17 项交付测试、三端构建、静态检查、`--stage`、严格校验和 `--check-dir` 均通过。详见 [T15、T18、T23 及相关故障验收](smart-import-testing.md#si-4-验收记录)。
- **复现**　用 `git archive 69046d8` 导出干净源码，按交付手册在本地传入 `v2.0.0` 参数，`--offline --rerun-tasks` 重跑 24 个 Gradle 任务和全部交付测试。`--stage-release` 三个 JAR、分支交付目录及 `SHA256SUMS` 与首轮逐字节一致。未创建标签或发布。
- **Fabric 客户端**　上表 Fabric 成品、演示模式、Xorg 独立虚拟显示、Mesa 软件渲染、OpenAL 空驱动，GUI 缩放 2。800×560 验证保存、详情、应用退出、重启查看摘要、来源移走、只读、过期计划、冲突默认取消、明确覆盖并退出。重启、原版选项保存和导出后 71 项恢复，整份文件与原件一致。640×480 复查菜单及撤销结果。三次运行退出码均为 0。
- **限制**　预检缺少标题全景资源，按官方索引补齐后再用成品测试。仅准备菜单相关资源，演示模式账号属性、公钥和 Realms 请求失败。未验证 Forge、NeoForge 本阶段游戏内界面、可选模组实装、整合包、实体音频、触屏和联机。跨实例、撤销中断和回滚故障为文件级测试，未做实机断电测试。

### SI-5 可选模组适配

2026-12-25，从 `3a9e1cb` 接手。[功能 78453e1](https://github.com/IsNotChangchengY/ProfileHub/commit/78453e1) 和 [回归 7f803c8](https://github.com/IsNotChangchengY/ProfileHub/commit/7f803c8)。ProfileHub 2.0.0、Minecraft 1.21.5、Fabric Loader 0.19.3、Fabric API `0.128.2+1.21.5`、Forge 55.1.18、NeoForge 21.5.101。Linux x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Python 3.12.14。

| 分支构建成品 | SHA-256 |
| --- | --- |
| `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `c82f7cc0924384d6965112b320217af897a685d65c58d7aa305d3862061d314e` |
| `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `c42421d04d3bd67599b26e861c53887a14a8bf19923bb87efc2656a4a830050e` |
| `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `6e59392b623a344109173bc3a0bb822ed18b71ffb4e35282650a1a8099134fe8` |

**验证组合**　从 Modrinth 查询 1.21.5，按发布文件的 SHA-512 校验。下表用版本链接和 SHA-1 标识实测文件。运行时完整版本由 **ProfileHub 的平台查询** 实读。数值依次为初始、应用后重启、撤销后重启。

| 平台 | ID 与完整版本 | 实测值 | 下载文件 SHA-1 |
| --- | --- | --- | --- |
| Fabric | [`sodium` 0.6.13+mc1.21.5](https://modrinth.com/mod/sodium/version/DA250htH) | 区块构建线程 0 → 2 → 0 | `6a7132ea86653541fa53ef88c764c8ac0cde81cc` |
| Fabric | [`sodium-extra` 0.6.3+mc1.21.5](https://modrinth.com/mod/sodium-extra/version/E5w6eZNE) | 水动画 开 → 关 → 开 | `f791686c1af393dd8931540f38b5aab8e28f2b5c` |
| Fabric | [`modmenu` 14.0.2](https://modrinth.com/mod/modmenu/version/2ZvBR7XI) | 紧凑列表 关 → 开 → 关 | `37de7f1496d379a7df98f4b400a790ecafc005ff` |
| NeoForge | [`sodium` 0.6.13+mc1.21.5](https://modrinth.com/mod/sodium/version/dfyNHRhw) | 区块构建线程 0 → 2 → 0 | `8e46bbbc115724bb830ca786a756f730d5b85a48` |
| NeoForge | [`sodium_extra` 0.6.3+mc1.21.5](https://modrinth.com/mod/sodium-extra/version/vPAuJaoq) | 水动画 开 → 关 → 开 | `3fe9463beea9261d174528385aa32aae440d27d4` |

**客户端**　Fabric 用官方 Loader 启动配置，NeoForge 用官方安装器。演示模式，独立 Xorg 虚拟显示、Mesa llvmpipe、OpenAL 空驱动，800×560、GUI 缩放 2，JVM 可用处理器数 2。每个实例使用独立游戏目录、HOME 与 JVM `-Duser.home`，核对实际装入的成品。先让模组自行生成文件，再加入 ProfileHub。每端通过窗口输入在真实菜单完成保存、详情、取消、勾选、应用退出、重启、重新导出、撤销退出、再次重启及查看结果。临时观察工具从已加载类只读查询 `SodiumClientMod.options().performance.chunkBuilderThreads`、`SodiumExtraClientMod.options().animationSettings.water` 和 `ModMenuConfig.COMPACT_LIST.getValue()`，未修改游戏或模组字节码。装入 ProfileHub 后每端三次实装运行及一次未安装残留测试均以 0 退出。详见[输入、文件摘要及故障记录](smart-import-testing.md#si-5-验收记录)。

**交付**　276 项 JUnit（新增 62 项，失败、错误、跳过均为 0）、18 项 Python 交付测试、三端构建、静态检查、`--stage`、严格 SHA-256 和 `--check-dir` 通过。按[交付手册](build-and-delivery.md#本地构建)在当前目录和 `git archive 7f803c8` 导出的干净源码中分别 `--offline --rerun-tasks`，两轮均执行 24 项任务，逐端用 `cmp` 对照首轮 JAR 与 `SHA256SUMS`，全部逐字节一致。

**边界**　Forge 三个候选、NeoForge Mod Menu 未找到对应 1.21.5 构建，不支持。Forge 本阶段只构建和静态检查。其他版本、其他字段、完整整合包、实际画面和性能、实体音频、联机与断电未验证。仅准备菜单相关资源，日志中有缺少可选资源包、账号服务、公钥、Realms、更新检查失败和映射警告，未阻止上述操作。SI-5 当时未开始 SI-6。

### SI-6 前的验收目标

以下为[后续验收计划](smart-import-testing.md)，保留上文 1.0 和 P6、P7 的实测结论。按当次操作区分预期。

| 场景 | 既有全量加载记录 | 智能导入验收目标 |
| --- | --- | --- |
| 初始视距 8，旧样例为 12 | 应用后为 12 | 推荐选择保留 8，手动勾选并确认后为 12。另用[最小场景](smart-import-testing.md#最小场景)测 8 与 24 |
| 目标缺少原版键或模组文件 | 可能追加键或新建文件 | 标明原因并跳过，不创建缺失项 |
| 非空模组分类 | P6 验证过整份覆盖和部分真实模组读数 | 按适配版本逐个验证叶子合并，保留本地独有字段 |
| 应用与重启 | P6 确认后才写入并退出，重启再保存通过 | 继续复测取消、Esc、失败与重启后保存。71 项按实际选择逐一比对 |
| 多文件故障及撤销 | P6 覆盖写前预检，未验证跨文件恢复 | 注入替换中途失败、回滚失败和恢复冲突，检查实例隔离及字节还原 |

### SI-6 三端成品回归

2026-12-26 从 `d2dc917` 接手，先核对交接 JAR 与 [SI-5](#si-5-可选模组适配) 一致。运行代码为 [4df5aa5](https://github.com/IsNotChangchengY/ProfileHub/commit/4df5aa5)，双向选择性互通测试为 [664679c](https://github.com/IsNotChangchengY/ProfileHub/commit/664679c)。后续文档提交不改运行代码。仅限 ProfileHub 2.0.0、Minecraft 1.21.5 的分支测试包。

| 加载器与必要依赖 | 最终 JAR | SHA-256 |
| --- | --- | --- |
| Fabric Loader 0.19.3、Fabric API 0.128.2+1.21.5 | `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `77eeba18c507ffff9c98954b07cc3f35558d4944884345d0ae9eb47d173d3bf7` |
| Forge 55.1.18 | `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `2d34c5b0d058184c4fde3dac33b87f1ec2c248d5233bca84f0e8e9f5c4db5c6a` |
| NeoForge 21.5.101 | `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `fea5455185e7e9abbd6adbf97cd81eb71a80638bfd9b3a6a078ce0ca4038f919` |

**环境与取证**　Debian 13 x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Python 3.12.14。官方加载器启动配置或安装器，演示模式、独立 Xorg 虚拟显示、Mesa llvmpipe、OpenAL 空驱动、JVM 可用处理器数 2。每次比对实例 `mods/` 与成品，使用窗口输入、截图、只读 Java 观察工具和磁盘比对。观察工具从已加载的类读取控件、原版选项、模组版本和运行值，不改游戏或模组字节码。各实例隔离游戏目录、HOME 与 JVM `-Duser.home`。每条互通链独用一份临时 ProfileHub 目录，发送端退出后才移到下一实例的临时主目录。不链接或共享其他目录。

**修复与回归**　交接代码在预览后按名称删除，会误删另一实例刚替换的同名文件。共享库经目录链接指向备份时，同名保存也能截断清单。现按预览原文摘要复核删除，来源不可读时禁用，内容变化需重新核对。保存和删除检查目录归属与链接，同名保存经同目录临时文件替换，避免截断硬链接的另一端。三端均实测确认删除前替换测试文件，页面提示失败，保留新内容。重新打开后确认删除只移除选中的测试项。链接、路径重叠和硬链接使用临时文件测试。跨进程重验与文件操作之间仍有竞争窗口，避免多个进程并发改写同一文件。

| 核验内容 | Fabric | Forge | NeoForge |
| --- | --- | --- | --- |
| 欢迎页、首次引导与跳过、唯一标题入口、分页、保存、非空预览、详情、删除 | 通过 | 通过 | 通过 |
| 800×560 和 640×480 缩放 2、560×420 实际缩放 1，筛选、折叠、滚轮、键盘与选择保留 | 通过 | 通过 | 通过 |
| 预览取消、Esc、来源变化、只读目标 | 未退出，未写入 | 未退出，未写入 | 未退出，未写入 |
| 1.0 样例手动加入视距，应用退出、重启、原版保存、另存、查看结果、撤销和再次重启 | 8 → 12 → 8 | 8 → 12 → 8，另测冲突 | 8 → 12 → 8 |
| 最小场景手动加入视距，应用退出后重启并保存 | 8 → 24 | 8 → 24 | 8 → 24 |
| 未安装的三份真实配置残留 | 均保留 | 均保留 | 均保留 |
| 真实模组、临时移走目标、多文件中途失败与重试、重启读数、撤销 | 三项通过 | 无已验证组合，保持禁用 | 两项通过，Mod Menu 禁用 |

**跨加载器**　使用四个独立实例形成一条链，首尾为不同 Fabric 实例，确保末跳也有选中差异。每次只推荐音乐音量，接收端原值 100%，视距保留本地，另有 66 项相同、3 项跳过。每一跳都核对本地按键、资源包、无关文件、引导标记、来源与前序实例备份。重启后点原版「完成」，另存并逐项验证 71 键，下一跳读取该次另存。

| 传递顺序 | 发送端 | 第一跳 | 第二跳 | 第三跳 |
| --- | --- | --- | --- | --- |
| Fabric → NeoForge → Forge → Fabric | 25% / 8 | 25% / 10 | 25% / 14 | 25% / 16 |
| Fabric → Forge → NeoForge → Fabric | 75% / 8 | 75% / 10 | 75% / 14 | 75% / 16 |

表中为音乐音量 / 视距。第二条链中，NeoForge 首次创建窗口时退出 255。首个相关异常为 FML 7.0.13 的 `GlDebug.setCapabilities` 调用 `FMLConfig.getBoolConfigValue` 时出现空值，未到标题，未建引导标记或事务。保留失败日志，核对共享文件摘要及实例状态，未改 JAR 或配置，同实例重新启动完成导入及重启复测。该次启动失败单独计入，根因未定。

**真实模组**　沿用 [SI-5 五个文件及版本](#si-5-可选模组适配)，核对 Modrinth SHA-512 和表中 SHA-1。Fabric、NeoForge 实测区块构建线程 0 → 2 → 0、水动画开 → 关 → 开，Fabric 紧凑列表关 → 开 → 关。两端启动后均检查内存与重新导出的文件，未选相邻项不变。详见[故障、计数和恢复记录](smart-import-testing.md#si-6-验收记录)。

**未验证项**　演示模式未联机，不能证明能连入未装 ProfileHub 的服务器。仅准备菜单相关资源，账号、公钥、Realms 和版本检查请求出现失败，可选模组有映射警告。未验证真实整合包、物理音频设备、触屏、实际画面或性能、断电、其他系统和版本。未使用旧版游戏客户端复测。仅在上述边界内评价 SI-6 和 P8，发布仍需维护者另行决定。

**证据汇总**　只计装有上表 ProfileHub 成品的运行。Fabric 14 次、Forge 12 次、NeoForge 12 次正常退出，另有上述 1 次失败。共核对 15 次成功导入、5 次成功撤销、2 次实际回滚，另建 1 份模拟中断副本。前向末跳和 NeoForge 模组撤销后另存时，窗口测试脚本各有一次在文件生成前检查路径。待实际文件出现后，在原进程复核内容、清单、受保护文件和退出结果。原始解析器在仓库外编译，未修改旧工程。用它与三个成品解析器分别读写 1 份旧样例和 36 份新导出，148 次输出均与输入逐字节一致。

**交付复核**　以 `664679c` 为代码与测试基线，依次执行联网构建、本地离线重建、`git archive 664679c` 干净源码离线重建。各轮均执行 24 项 Gradle 任务，282 项 JUnit 失败、错误、跳过均为 0，18 项 Python 交付测试通过。三端 `--stage` 静态检查、严格 SHA-256 及 `--check-dir` 通过。逐轮用 `cmp` 比对三个成品和 `SHA256SUMS`，全部与实测包逐字节一致。远端按[交付手册](build-and-delivery.md)核对本分支对应提交的 push 工作流及其产物。

## P9 多版本调研与验收

### MV-0 技术可行性

2026-12-26 至 27 日，在 `refactor/architectury-1.21.5` 以 `d69e7a9` 为交接基线。探针提交 [cbc94f6](https://github.com/IsNotChangchengY/ProfileHub/commit/cbc94f6d4b1623f00ff7d888adf2927dacce163c) 和 [bea1780](https://github.com/IsNotChangchengY/ProfileHub/commit/bea1780195d5120981c3575d3cc0c432e6215515)。[运行环境、精确依赖及未测组合](mv-0.md#27-组依赖核对) · [各包摘要与实测](mv-0.md#构建与启动对象) · [复现命令](../scripts/mv0/README.md) · [逐键差异](mv-0-options.md)。

| 验收对象 | 结果与限制 |
| --- | --- |
| 1.21.5 已有三端 | 联网构建与离线重跑各执行 24 个 Gradle 任务。282 项 JUnit、18 项 Python 测试、归档、暂存及严格 SHA-256 通过。离线重跑另过 `--check-dir`。摘要与 [SI-6](#si-6-三端成品回归)一致，本次未重跑三端成品客户端 |
| 首个新增目标 26.3 Forge | 官方 MDK 仅编译打包。javac、Loom no-remap 及 ForgeGradle 的同源只读探针分别加载，均显示唯一标题入口、样例列表、带边框的非空详情，返回后退出 0。Loom 产物另经独立目录离线重建比对 |
| 26.3 其余两端，1.21.1 及 1.21.11 各三端 | 八组探针完成同一流程。合计九组、11 次完整运行。1.21.1、1.21.11 的 Forge 与 NeoForge 共四组只验安装器类路径与 javac，未验 Gradle。其余 15 组未构建、未启动 |
| 四版原版选项 | 隔离游戏目录、HOME 与 JVM 主目录。首次保存、修改自动跳跃、再次保存。仅自动跳跃变化，后两份逐字节相同。按 1.21.1、1.21.5、1.21.11、26.3 顺序分别命中 71、71、70、68 键 |
| 公共核心 | Java 21、25 各自运行同一批 268 项测试。Gson 2.10.1 直接编译失败，重定位 2.11.0 后独立测试通过，加载器共存与成品打包未测 |

[首轮失败和复测](mv-0.md#263-forge-对照实验)包括反编译内存不足、Mixin 版本声明、图形后端及[启动器模块和类路径问题](mv-0.md#其余客户端及接口差异)。探针仅消费内嵌的旧七分类样例，未接入玩家共享库、引导、备份或事务。**没有新增成品兼容结论。** 互通、重启、导入、撤销、失败恢复均未在新增版本上验证。下一步按 [MV-1 交接](multi-version.md#mv-1-交接)构建 1.21.5 与 26.3 各三端。

### MV-1 公共核心与双版本构建

2026-12-26（UTC），`refactor/architectury-1.21.5` 从 [25d9057](https://github.com/IsNotChangchengY/ProfileHub/commit/25d905766a4966c0e33a7dd4bd40b9be2003a348) 接手。[aa9667c](https://github.com/IsNotChangchengY/ProfileHub/commit/aa9667c23f2771b30421ec6b5e870e662222e74f) 加入独立公共核心测试，[e122a29](https://github.com/IsNotChangchengY/ProfileHub/commit/e122a29a3a3962b6058ca253a4fb722963acc150) 加入 26.3 独立构建和试验界面，[2b10794](https://github.com/IsNotChangchengY/ProfileHub/commit/2b107944d97e0495e934bcd05a9883a1cf8c41bf) 增加归档检查及反例。下表按同一代码提交 `2b10794` 复核，保留 ProfileHub 2.0.0。**26.3 仅验收到导出和只读比较，未增加玩家支持声明。**

Debian 13 x86_64，2 个可用处理器，8 GiB，Python 3.12.14。[双版本复核命令](build-and-delivery.md#mv-1-双版本复核) · [27 组依赖记录](mv-0.md#27-组依赖核对) · [候选范围与后续任务](multi-version.md#mv-2-交接)。

| 目标与运行依赖 | JAR | SHA-256 | 客户端证据 |
| --- | --- | --- | --- |
| 1.21.5 Fabric Loader 0.19.3、API 0.128.2+1.21.5 | `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `77eeba18c507ffff9c98954b07cc3f35558d4944884345d0ae9eb47d173d3bf7` | 与 [SI-6](#si-6-三端成品回归) 一致，本轮未重启 |
| 1.21.5 Forge 55.1.18 | `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `2d34c5b0d058184c4fde3dac33b87f1ec2c248d5233bca84f0e8e9f5c4db5c6a` | 同 SI-6，本轮未重启 |
| 1.21.5 NeoForge 21.5.101 | `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `fea5455185e7e9abbd6adbf97cd81eb71a80638bfd9b3a6a078ce0ca4038f919` | 同 SI-6，本轮未重启 |
| 26.3 Forge 66.1.13 | `ProfileHub-2.0.0+mc26.3-forge.jar` | `d3d2ac8f988dbb5c44cb360129e1b69761f11a9105309a63933347a5aef75114` | 首次缺资源退出 255，补资源复测菜单通过，退出 0 |
| 26.3 Fabric Loader 0.20.1、API 0.170.0+26.3 | `ProfileHub-2.0.0+mc26.3-fabric.jar` | `7ab59a80f6ba1dfb44ffd1ec19d960865640f308950067c56560d891e661b21a` | 菜单通过，退出 0 |
| 26.3 NeoForge 26.3.0.119 | `ProfileHub-2.0.0+mc26.3-neoforge.jar` | `0d114e767ef4997821f47cb80e09b7654d9a3534bd27d911bd0e394620ca4ed8` | 菜单通过，退出 0 |

**工具链与构建**

- 1.21.5 使用 OpenJDK 21.0.13、Gradle 9.6.1、Architectury Plugin 3.5.170、Loom 1.17.495、Mojang 映射和 Gson 2.11.0。原四模块 282 项 JUnit、18 项 Python 测试和三包交付检查通过。Fabric 生产名为 intermediary。三包与交接提交逐字节相同。
- 26.3 使用 Temurin 25.0.5.1+2、Gradle 9.7.1、Architectury Loom no-remap 1.17.495、官方名称和宿主 Gson 2.14.0。首次 `-Ploader=forge :forge:build` 在 `ProfileHubForge` 报缺 `ModList.get()`。按实际类签名改用静态查询，结束事件使用 `ClientTickEvent.Post.BUS`。离线重试通过。再分别构建 Fabric 和 NeoForge，沿用各自现有入口。Forge 包按客户端格式限定 97.1。三端无额外 Architectury API 依赖，未使用 ForgeGradle。试验包检查和 7 项 Python 测试通过，覆盖串包、过宽声明、探针、类版本、错误报告目录及越权写入等反例。
- 核心使用 Java 21 API，同一批 268 项测试在 JDK 21 与 25 各通过一次，失败、错误、跳过均为 0。这些用例包含于原 282 项中。保留原严格解析和七分类样例，未解决 1.21 至 1.21.3 的旧 Gson 共存问题。

**隔离与复现**

- 在 `git archive 2b10794` 的空目录按 NeoForge、Fabric、Forge 顺序构建 26.3，随后跑 JDK 21 核心测试和原 1.21.5 四模块命令。工作区按 1.21.5、26.3 正序复核。两轮使用已预热的独立缓存、`--offline --rerun-tasks --max-workers=2`。两套检查分别运行 `--stage`、`--check-dir`、`sha256sum --strict --check SHA256SUMS` 和对应 Python 测试。六包与表内摘要一致。两次比对中另一版本的 JAR、测试报告和交付暂存文件内容及修改时间均未变。26.3 三端各有 38 个核心类，逐个与独立编译输出比对，字节一致。
- 第二个空目录按 Forge、Fabric、NeoForge 顺序，每端先 26.3 后 1.21.5 单独离线构建。26.3 用 `-Ploader=<平台>` 和单端检查，1.21.5 用 `:平台:build`，最后跑原三端检查。每两次构建后最终包依次有 2、4、6 个，已有平台的包修改时间不变。逐包与首轮比对，六个 JAR 字节一致。另在临时副本将同加载器两版 JAR 互换并改成目标文件名，两套脚本分别拒绝三次。

**26.3 菜单复现与限制**

1. 使用对应的官方 Forge、NeoForge 客户端安装器或 Fabric 启动配置，演示模式。只放上表对应试验包和必要依赖，逐实例核对装入 JAR。测试使用专用 Xorg、Mesa 25.0.7 软件渲染、OpenGL 4.5、`SDL_VIDEO_FORCE_EGL=1`、`ALSOFT_DRIVERS=null`。分别隔离游戏目录、HOME 和 JVM `-Duser.home`。首次 Forge 缺少 `minecraft/textures/gui/title/background/panorama_1.png`，资源加载抛出 `NoSuchFileException`，未进入标题。按官方资源索引 34 补齐标题全景等菜单资源，使用新实例和原 JAR 重试。没有导入事务或待恢复的玩家原件。
2. 各实例的临时 `~/ProfileHub/Legacy.json` 放同一份 [1.0 样例](../common/src/test/resources/profile-1.0.json)，初始选项设为英语、视距 8、自动跳跃开、缩放 2、帧率上限 30、跳过原版辅助功能欢迎页。实际窗口 800×560，逻辑 400×280。用窗口输入与截图核对首次引导、跳过、唯一 Profiles 按钮、输入 `trial`、保存、打开旧样例和新导出、End 与 Home、Esc 返回和从标题退出。旧样例显示来源未知，视距当前值 8、配置值 12，因规则未验证而跳过。未安装的模组字段显示跳过。
3. 引导标记位于各实例的 `config/profilehub_init`。分别比对菜单操作前和退出后的 194 行 `options.txt`，逐字节未变，旧样例未变。三份 `trial.json` 均为七分类，视频 24、音频 13、语言 1、辅助功能 30、三个模组分类为空。逐键核对 68 个原版值与本实例文件一致，三份 SHA-256 均为 `a7e47aa32f5f4eda73181f372b5be5d15050e463e2adcb378412512ff9274882`。三实例独立生成文件，未做互通。
4. 仅准备菜单所需的部分资源。日志中有外部资源索引的 `pack.mcmeta`、`realms/lang/en_us.json` 缺失，以及账号或 Realms 请求失败。试验包内 Forge 的 `pack.mcmeta` 已另行核对。未测联机、真实整合包、实体音频、触屏、其他系统、不同缩放或开发启动任务。26.3 未开放删除、智能应用、旧版全量加载及撤销，未验收重启持久化、跨版本恢复、故障回滚或真实模组。保留 SI-6 的 NeoForge 早期窗口异常记录。下一步按 [MV-2](multi-version.md#mv-2-交接)验证版本、规则和双向迁移。

### MV-2 版本识别与配置规则

2026-12-27（UTC），从 [9935533](https://github.com/IsNotChangchengY/ProfileHub/commit/9935533a628692a928c9060d9dc576307bb7b132) 接手，核对 [Actions #17](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/51978245446) 成功。[cd70e37](https://github.com/IsNotChangchengY/ProfileHub/commit/cd70e37734b961903204afde439cd43eaf1971f5) 增加目标版本规则与恢复保护，[3d4966e](https://github.com/IsNotChangchengY/ProfileHub/commit/3d4966e15974bdd30326d561a5951eae201ce62b) 接入 26.3 试验界面和交付检查。以下为后一个提交的 ProfileHub 2.0.0。**本阶段只用 Fabric 代表实例验收双向迁移。** 26.3 仍为隔离试验包，不进入分支常规交付与发布清单。

| 目标与运行依赖 | JAR | SHA-256 | 本轮客户端 |
| --- | --- | --- | --- |
| 1.21.5 Fabric Loader 0.19.3、API 0.128.2+1.21.5 | `ProfileHub-2.0.0+mc1.21.5-fabric.jar` | `996825ae4ae0509271aef92a8c7f482496058a27a83449e09d27b13b62975c30` | 代表实例 A |
| 1.21.5 Forge 55.1.18 | `ProfileHub-2.0.0+mc1.21.5-forge.jar` | `94f85c127e9075e172c5935f9a5f342eec1b26ae20a5ba36a28f9171aa39febb` | 未测 |
| 1.21.5 NeoForge 21.5.101 | `ProfileHub-2.0.0+mc1.21.5-neoforge.jar` | `5116406c8906dda95756c06aa6a9ef86d15fe4c77819de5166919fdefd59aa85` | 未测 |
| 26.3 Fabric Loader 0.20.1、API 0.170.0+26.3 | `ProfileHub-2.0.0+mc26.3-fabric.jar` | `4376d23c12d5cca79e4b1f0a1ba4201e05a372ed33792c531b19befd5f2f5f40` | 代表实例 B |
| 26.3 Forge 66.1.13 | `ProfileHub-2.0.0+mc26.3-forge.jar` | `b790f30eab4fe4541c14492eef95aebaa0d5e619832cf7232ae13bf38dc3acca` | 未测 |
| 26.3 NeoForge 26.3.0.119 | `ProfileHub-2.0.0+mc26.3-neoforge.jar` | `0376d26d0bdaa1e2e67f40c593638ea3f0fa58ffcceba0f8e97ffb9544012880` | 未测 |

**复现与反例**

- Debian 13 x86_64、2 个可用处理器、8 GiB、Python 3.12.14。沿用 MV-1 的插件、映射和 Gson。1.21.5 用 OpenJDK 21.0.13、Gradle 9.6.1、Architectury Plugin 3.5.170、Loom 1.17.495。26.3 用 Temurin 25.0.5.1+2、Gradle 9.7.1、Architectury Loom no-remap 1.17.495。先按[双版本复核](build-and-delivery.md#mv-1-双版本复核)重跑交接版本，六个 JAR 摘要均符合 MV-1。改动后两套 JDK 各通过 354 项核心测试，1.21.5 全套 368 项 JUnit（含核心），Python 交付测试分别为 18、8 项。两版分别执行 `--stage`、`sha256sum --strict --check SHA256SUMS`、`--check-dir`。另用 `git archive 3d4966e` 导出到空目录，先 26.3 后 1.21.5，追加 `--offline --rerun-tasks`，重新执行全部检查。六个 JAR 与两份校验清单逐一用 `cmp` 比对，字节一致。
- [逐键测试](../common/src/test/java/org/profilehub/importer/VanillaRulesTest.java)保留 1.21.5 的 71 键独立基准。26.3 仅启用[20 个原版键](import-rules.md#mv-2-双版本规则)。[双向反例](../common/src/test/java/org/profilehub/importer/MultiVersionTest.java)覆盖来源未知、目标未验证、缺键、旧键残留、改名与语义变化、设备上限、旧清单、混合版本和未完成事务。无版本的成功历史仍可查看，无法生成撤销计划。即使允许覆盖冲突，旧计划也不能跨版本复用。未完成记录继续阻止写入，不回退到更早的导入。
- 首次 1.21.5 客户端单测在初始化时抛出 `Game version not set`。改为使用时读取版本，复测通过。试验中 26.3 鼠标点击详情只聚焦，原因是主键编号与旧端不同。改用 `InputConstants.MOUSE_BUTTON_LEFT`，复测鼠标打开详情、勾选与确认。两次问题均发生在写入前。
- 26.3 原版选项设 `graphicsPreset:"fancy"`，手改视距 14、模拟距离 10 并重启，实际变回 16、12。用 `"custom"` 对照，重启和原版保存均保留 14、10。导入时只允许内存和磁盘均为自定义预设的 26.3 实例选择距离，禁止连带修改预设。缺失、重复、格式错误、非自定义及内存不符的反例均跳过。

**双向迁移步骤**

1. 分别使用 Fabric 演示客户端，只装表中 API 和核对过摘要的成品。独立游戏目录、HOME、JVM `-Duser.home` 和临时库。只复制指定 JSON。使用独立 Xorg、Mesa 软件渲染、`SDL_VIDEO_FORCE_EGL=1`、`ALSOFT_DRIVERS=null`，窗口 800×560、缩放 2，菜单资源索引 24、34。用窗口输入核对首次引导、标题入口、保存、非空详情与选择。临时观察器只在客户端线程读取屏幕和选项，不改游戏类，不随包交付。
2. 英语、帧率上限 30。A 设视距/模拟距离 8/12、亮度 0.5、自动跳跃开、音乐 0.25、跳跃键 J、资源包 `["fabric"]`。B 用自定义预设、14/10、0.65、关、0.75、K、`[]`。B 先保存 `modern`，A 读取时来源版本未知，仅勾选音乐。确认页 Esc 后无事务，重新确认后退出。A 重启时音乐 0.75，其他上述值未变。原版选项「完成」后另存为 `classic`。
3. 将这次的 `classic` 交给 B。一次在确认前给来源追加换行，客户端拒绝写入，保持运行，原件未变、未建事务。还原来源后重新预览，仅勾选视距及自动跳跃。确认后退出，B 重启时视距 8、自动跳跃开，模拟距离 10、亮度 0.65。原版保存后另存为 `back`。
4. 两端均核对运行时读数、磁盘全文和重新导出的每个字段。七分类的三个模组分类为空，跳跃键、资源包等未导出。各在撤销前保留一份实例快照。进入「上次结果」，撤销确认页 Esc 后核对文件，重新确认后退出。核对 `IMPORT` 和 `UNDO` 均为 `SUCCESS`，仅涉及 `options.txt`。两份清单的游戏版本相同，`undoOf` 指向原导入。两份备份分别逐字节等于导入前和撤销前的文件，原件、引导标记与无关配置受保护。
5. 撤销后再启动并用原版「完成」保存。A 的音乐回到 0.25，B 的视距回到 14、自动跳跃关闭。「上次结果」显示已撤销。两端再次退出后 `options.txt` 仍逐字节等于各自原件。测试中的正常退出和确认退出均返回 0。

| 目标 | 选中 / 保留差异 / 相同 / 跳过 | 原件及撤销后 SHA-256 | 应用及重启保存后 SHA-256 |
| --- | --- | --- | --- |
| A，143 行 | 1 / 5 / 60 / 2 | `ef80bf1cc466cfa6159de3bba3310b5b7bcd3afa82443efcd07979ee7fe4e394` | `be4dbda60c35650f043526ab1ad59293963d689845d95375ab203b1e73f562c6` |
| B，194 行 | 2 / 2 / 16 / 51 | `686615ce919519b19c1f5bf0ea2a9cef7d1570841f2394983b60e4f1c1f0a182` | `caf1ab43a5df78f055a3624bf8c9101e8b889710adbb220659e1e69923f1b90d` |

| 七分类传递顺序 | 原版字段 | JSON SHA-256 |
| --- | --- | --- |
| B 导出 `modern` → A | 68 | `6ac7115e9f510fc00594686e89597d348f194f338045c10bc78831c9398e57d2` |
| A 导出 `classic` → B | 71 | `d0edbf9946b61632643cdcfbd56295085c1e559af9aa786ebe1d65c2ede1c19c` |
| B 再导出 `back` | 68 | `f9a4a6faf433956b04deaab7fbd1b55ece60a08eab4d747c1ae8c4d3a0d4c6d8` |

**原路径副本恢复保护**

- 客户端停止后将各临时实例移到一旁，分别在原绝对路径放入撤销前快照，保留实例摘要、清单及备份。切换游戏、Java、Fabric、API 和 ProfileHub 包。A 升至 26.3，B 降至 1.21.5。原版启动时会改写配置，抵达标题后分别为 `version:5023`、`version:4325`。以此时文件为比较起点。
- 两端撤销按钮禁用。「上次结果」仍能看到原导入的游戏版本、操作摘要与备份路径，提示「游戏版本不同或未知，无法撤销。请保留原件并手动核对。」退出后与标题时的选项字节一致。原备份目录和共享库与快照逐文件相同，标记及无关配置未变，无新事务。
- 另取 A 的撤销前副本，仅从副本清单中移除 `minecraftVersion` 字段以模拟旧格式，同路径仍运行 1.21.5。即使当前文件与导入后摘要一致，结果页也显示「Minecraft 未知」，撤销禁用。原件、清单、选项和配置库逐字节未变。三次试验后分别放回临时原实例，复核撤销结果。

**未测与后续**　只覆盖上述菜单流程和具体选择，未逐项实测全部 20 键。七分类未记录来源游戏版本，1.21.5 仍按自己的既有规则判断，不能由同名键推定跨版效果相同。26.3 未开放删除、旧版全量加载或模组应用。仅准备部分菜单资源，日志中有可选资源包元数据缺失、账号服务及 Realms 请求失败。未测联机、Windows、真实整合包、实体音频、触屏、其他缩放及本轮真实模组。只读目标、回滚和未完成事务沿用自动化覆盖。本轮未重跑四个 Forge、NeoForge 客户端。保留 SI-6 早期窗口异常记录。下一步按 [MV-3](multi-version.md#mv-3-交接)从 1.21.1 的严格解析隔离开始，26.3 三端完整适配留在 MV-5。

### MV-3 较早的 1.21 版本

**2026-12-28，2.0.0 分支开发验证。** 从 [a7df792](https://github.com/IsNotChangchengY/ProfileHub/commit/a7df792) 和 [Actions #18](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/52046400654) 开始。先在 [2e28237](https://github.com/IsNotChangchengY/ProfileHub/commit/2e28237) 隔离严格 JSON。仅 1.21 至 1.21.3 使用重定位的 Gson 2.11.0，游戏保留 2.10.1。未经核实的模组、旧版全量加载和跨版本恢复仍被拦截。逐个成品的 SHA-256、依赖、操作、故障、原件摘要与重建差异见 [MV-3 实测明细](mv-3.md)。

| 验证顺序 | 环境与数据版本 | 结论 |
| --- | --- | --- |
| [1c28fea](https://github.com/IsNotChangchengY/ProfileHub/commit/1c28fea) | 1.21.1，3955 | Fabric、Forge、NeoForge 三端通过。旧滚动接口独立适配，Forge 一次观察工具超时，原包重试通过 |
| [5d9c0d1](https://github.com/IsNotChangchengY/ProfileHub/commit/5d9c0d1) | 1.21.4，4189 | 三端通过。使用宿主 Gson 2.11.0，Forge 资源格式 46 |
| [dcd16c3](https://github.com/IsNotChangchengY/ProfileHub/commit/dcd16c3) | 1.21、1.21.2、1.21.3，3953、4080、4082 | 各自 Fabric 通过。1.21.2、1.21.3 试编译发现仍需早期滚动接口。1.21.2 同名保存的首次核对过早，等待实际写完重跑通过 |

**复现**　Debian 13 x86_64、OpenJDK 21.0.13、Gradle 9.6.1、Loom 1.17.495。按[构建手册](build-and-delivery.md#mv-3-早期版本复核)逐版运行 `-Pearly=<精确版本>`、`python3 scripts/verify_early.py <版本>`、严格 SHA-256 和目录复核。9 组各做七分类互读、引导、唯一标题入口、三种窗口与缩放、分页、详情、保存、删除、来源变化和只读故障。分阶段实测九端从 1.21.5 接收配置，推荐音乐和自动跳跃并加选亮度，保留视距与帧率。重启、原版保存、重新导出、冲突撤销、再重启后原件一致。九组各在首次替换后注入历史变化，均回滚到原件且未退出，另测未完成事务阻断。五版 Fabric 各回传至独立的 1.21.5 Fabric，只改帧率，保留视距。升级、降级、旧清单共 15 份副本均阻止整份恢复。真实 Mod Menu 五组、Sodium 两组均发现模组差异且未写入。

**复核与边界**　该代码提交上六个 1.21 版本各 502 项 JUnit，两套 JDK 各 488 项核心测试。1.21.5、早期隔离和 26.3 的 Python 测试分别通过 18、3、8 项。26.3 三端仍为试验构建。分支 Actions 只检查 1.21.5，未扩大常规交付。尚未实测 Windows、联机、完整整合包、实体音频和触屏。SI-6 的 NeoForge 早期窗口异常继续追踪。下一步按 [MV-4](multi-version.md#mv-4-交接)先做 1.21.8 三端，再做 1.21.11 三端。

### MV-4 较新的 1.21 版本

**2026-12-29，2.0.0 分支开发验证。** 从 [d32d0cb](https://github.com/IsNotChangchengY/ProfileHub/commit/d32d0cb) 和 [Actions #19](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/52300781958) 接手。先完成 [1.21.8 三端](https://github.com/IsNotChangchengY/ProfileHub/commit/17926e6)，再完成 [1.21.11 三端](https://github.com/IsNotChangchengY/ProfileHub/commit/0bd8dee)。详见[逐组原件、摘要、异常与复测](mv-4.md)、[构建复现](build-and-delivery.md#mv-4-较新版本复核)和[规则](import-rules.md#mv-4-较新目标)。

| 游戏版本 | 精确依赖 | 分支成品实测 | 导入边界 |
| --- | --- | --- | --- |
| 1.21.8 | Fabric Loader 0.19.3 + API 0.136.1+1.21.8、Forge 58.1.26、NeoForge 21.8.57 | 三端通过 | 71 键导出。遵循原版逐键校验和本机能力限制 |
| 1.21.11 | Fabric Loader 0.19.3 + API 0.141.7+1.21.11、Forge 61.2.6、NeoForge 21.11.48 | 三端通过 | 70 键导出，仅开放 20 键。两种距离均要求内存与磁盘预设为自定义 |

- 两版分别与 1.21.5 Fabric 实测双向七分类传递。六端覆盖标题注入、缩放、分页、键鼠、滚动、边框与文字、非空详情、损坏来源、选择、取消、确认时重验、退出、原版保存、再导出、冲突撤销、未完成记录和失败回滚。旧清单、升级和降级均阻断整份撤销。保留按键、资源包、标记与无关文件。
- 旧版全量加载与模组写入在这六组禁用。真实 Mod Menu 和 Sodium 测试均保留原模组文件。1.21.11 原版输入 14 / 10，两次以 `fancy` 启动均变为 16 / 12，`custom` 均保留 14 / 10。六组单独选择视距 8 → 12、8 → 24 后重启、保存与重新导出通过。
- 1.21.5 常规交付保持三端。历史 1.0 在新版本上的失败结论仍然有效。分阶段开发验证不扩大正式发布范围。26.3 三端接下来按 [MV-5](multi-version.md#mv-5-交接)验收，完整矩阵和多版本工作流分别在 MV-7、MV-8 验收。

### MV-5 26.3 三端适配

**2026-12-30 至 31，ProfileHub 2.0.0 分支开发验证。** 从 `7ddbde6` 和 [Actions #20](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/52513237723) 接手。成品代码 `11b3d3a`。详见[逐端记录和 SHA-256](mv-5.md)、[Forge 单端及三端构建](build-and-delivery.md#mv-5-263-成品复核)及[字段边界](import-rules.md#mv-5-263-目标)。

| 26.3 加载器 | UI、导入、原版保存、撤销、回滚 | 可选模组 |
| --- | --- | --- |
| Fabric 0.20.1 + API 0.170.0+26.3 | 通过，另与 1.21.5 Fabric 双向传递 | Mod Menu 21.0.3 的配置保持原件 |
| Forge 66.1.13 | 通过，另核对 Forge 单端离线重建 | 无对应 SI-5 组合 |
| NeoForge 26.3.0.119 | 通过 | Sodium 0.9.4+mc26.3 的配置保持原件 |

- 26.3 数据版本 5023，七分类导出 68 键，只开放 20 个原版键。三端逐端复测预览、删除确认、同名替换、来源变化、只读、冲突取消与覆盖、未完成记录和首次替换后的回滚。运行时与磁盘预设都为自定义时验证距离重启保存。保持模组写入和旧版全量加载关闭。
- 在 Linux 虚拟显示器中直接启动 800×560、640×480 及缩到 560×420 时可见完整界面。动态放大到 800×560 的底部黑屏也在无 ProfileHub 的原版选项页复现。暂停中断启动后，游戏曾自行改用 OpenGL，受影响流程已用同一成品从新实例重跑。详见[异常与未测项](mv-5.md#异常与边界)。
- 常规交付仍只有 1.21.5。下一步按 [MV-6](multi-version.md#mv-6-交接)验证 26.1.2 和 26.2。未扩大正式发布范围。

### MV-6 26.1.2 和 26.2 三端适配

**2027-01-01 UTC，ProfileHub 2.0.0 分支开发验证。** 从 [ca15f1d](https://github.com/IsNotChangchengY/ProfileHub/commit/ca15f1d) 和 [Actions #21](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/53110609313) 接手。成品代码 `f500386`。按[分版构建步骤](build-and-delivery.md#mv-6-两个-26x-目标)先验证 26.1.2，再验证 26.2。详见[逐端实测与 SHA-256](mv-6.md)及[目标规则](import-rules.md#mv-6-目标规则)。

| 游戏 | 实测加载器与依赖 | 数据版本 | 七分类导出 / 允许写入 | 三端成品 |
| --- | --- | --- | --- | --- |
| 26.1.2 | Fabric Loader 0.20.1 + API 0.155.5+26.1.2、Forge 64.1.8、NeoForge 26.1.2.130 | 4790 | 70 / 20 | 通过 |
| 26.2 | Fabric Loader 0.20.1 + API 0.161.2+26.2、Forge 65.1.10、NeoForge 26.2.0.95 | 4903 | 69 / 20 | 通过 |

- 六端均从 1.21.5 Fabric 接收七分类，验证预览、取消与 Esc、删除确认、导入退出、重启后原版保存、重新导出和冲突撤销。同名内容被替换后，旧预览两次删除均被拒绝。来源变化、只读目标和未完成事务均阻止写入。首次替换后注入故障，六端均回滚并保留原件。干净源码离线重建的六包与装入实例的成品逐字节一致。
- 两版分别用 Fabric 回传至独立的 1.21.5，撤销后恢复原件。另用 Fabric 验证图形预设、真实 Mod Menu、升级、降级和旧清单。距离只有在内存和磁盘预设均为自定义时才可写入，重启保存后保持 24 / 9。模组配置未变，跨版和未知版本均不能整份撤销。六端继续关闭旧版全量加载及模组写入。
- 26.3 本轮复核构建、核心测试及静态检查。保留 [MV-5 的窗口异常](mv-5.md#异常与边界)与 [MV-6 的未测项](mv-6.md#异常与未测范围)。常规分支工作流仍只交付 1.21.5。全部 27 组的同提交验收和多跳互通留在 [MV-7](multi-version.md#mv-7-交接)。

### MV-7 同提交全矩阵回归

**2027-01-02 UTC，ProfileHub 2.0.0。** 在 [0559f9f](https://github.com/IsNotChangchengY/ProfileHub/commit/0559f9f8f249ddb96215df569ef4a492dd1006d4) 上用 JDK 21、25 重建[全部 27 组](mv-7.sha256)。[构建与环境](mv-7.md#环境与成品)列出精确依赖、命令及报告。每份 JUnit 报告覆盖 110 个有向版本对，Python 共 42 项。常规 [Actions #22](https://github.com/IsNotChangchengY/ProfileHub/actions/runs/53145901875) 仅覆盖 1.21.5，三包及校验文件与本地逐字节一致。

- **[成品回归](mv-7.md#逐端操作)**　1.21.x 的 18 组和 26.x 的 9 组分别在隔离的 Linux 演示客户端通过。逐组核对旧样例、输入和删除、推荐与手选、退出与重启、原版保存、重新导出、冲突撤销、来源变化、只读目标、未完成事务和首次替换后的回滚。[逐端摘要](mv-7.md#文件与事务)记录原件、应用结果、冲突备份和两次导出。
- **[互通与隔离](mv-7.md#多跳互通)**　1.21.5 三端正反两条链，另有三条跨版链，共 17 跳。只传递上次另存，核对选中音乐、保留视距、各端缺键和前序实例隔离。其余十版另由 Fabric 回传 1.21.5。1.0 与 27 个成品的解析器各核对 116 份输入，按字节一致。
- **[恢复](mv-7.md#升级与降级)与[可选模组](mv-7.md#真实模组)**　Fabric 副本实测 1.21.1 ↔ 1.21.5、1.21.5 ↔ 26.3、26.1.2 ↔ 26.2，真实跨版记录和缺失版本的旧清单均不能撤销。1.21.5 Fabric 三项、NeoForge 两项模组组合重新实测通过，未扩充白名单。
- 保留 [1.21.5 NeoForge 早期窗口异常与虚拟显示器限制](mv-7.md#异常与边界)。未测 Windows、实体音频、触屏、联机和完整整合包。下一步为 [MV-8 多版本构建与交付](multi-version.md#mv-8-交接)，仍限分支测试及本地演练。
