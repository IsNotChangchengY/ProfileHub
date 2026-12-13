# Minecraft 兼容性记录与回归方法

[返回路线图](README.md) · [三加载器迁移](architectury-migration.md)

## Fabric 1.0 发布包

**2026-12-12 实测，核心流程通过范围为 Minecraft 1.21 至 1.21.5，含两端。** 这份结论限定于下列 Fabric 发布包。Forge 与 NeoForge 仅完成了 [P1 最小包验证](#p1-三端测试包)。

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

2026-12-12 至 2026-12-13，在 Linux x86_64 上使用 OpenJDK 21.0.13 和 Gradle Wrapper 9.6.1 验证构建。上面的客户端实测结果只适用于原发布包。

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

以下内容均待在移植后的各平台发行包上执行。每次记录提交、JAR 校验值、游戏和加载器版本、依赖版本、测试步骤与结果。

- 每个平台使用自己的游戏目录。首次安装时在没有标记的情况下检查引导、跳过、再次启动。切换窗口大小后标题入口只有一个，按钮和悬停提示可用。
- 除上述最小样例外，再用 1.0 完整 JSON 测试保存、列表、详情滚动、应用、取消删除、确认删除、退出并手动重启。核对按键、资源包和不相关配置未改变。
- 互通测试仅共享一个临时主目录。分别走 Fabric → NeoForge → Forge → Fabric 和反向流程。每端保存一份、读取上一端生成的一份，验证引导标记仍然按实例隔离。
- 对可选模组覆盖已安装、未安装和目标配置缺失三种状态。使用临时数据复现损坏 JSON、缺少 `options.txt`、写入失败，按[智能导入验收条件](smart-import.md)追踪已知问题和修复。
- 验证客户端能连接未安装 ProfileHub 的服务器。发布说明按实际通过的组合填写，单独列出未测项。
