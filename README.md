# ProfileHub

ProfileHub 是一个纯客户端 Minecraft 模组。它把常用设置保存为 JSON，方便玩家在不同整合包之间复用语言、音量、画面和辅助功能等个人偏好。服务端无需安装。

**玩家请下载 [Fabric 1.0](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21)。** 已验证核心流程的游戏版本为 **Minecraft 1.21 至 1.21.5**。原发布包在 1.21.6 至 1.21.11 会出现界面崩溃，详见[兼容性记录](docs/compatibility.md)。

**ProfileHub 2.0.0** 的分支下载和下方智能导入说明仅面向 Minecraft 1.21.5。[1.21.8 和 1.21.11](docs/mv-4.md)、[26.3](docs/mv-5.md) 以及 [26.1.2 和 26.2](docs/mv-6.md) 已完成三端分阶段开发测试，仅供隔离复核，尚未发布。这三个 26.x 版本只允许选择性导入 20 个原版设置，不提供旧版全量加载和模组写入。正式发布后，请从 [Releases](https://github.com/IsNotChangchengY/ProfileHub/releases) 选择与游戏版本和加载器匹配的一个 JAR。各实例共享配置库，首次引导分别显示。跳过后仍可从标题界面点击 Profiles，详见[开发包下载、安装和校验方法](docs/build-and-delivery.md#下载复核与安装)及 [2.0 更新说明](.github/release-notes/v2.0.0.md)。

## 2.0.0 测试包的智能导入

1. 在标题界面点 **Profiles**，选择要导入的配置。支持 Fabric 1.0 导出的七分类 JSON。先看差异，按分类或单项调整勾选。推荐选择会保留本地视距。目标缺键、模组缺席、值或设备无法验证时会标明原因并跳过。按键绑定和资源包选择留在本实例。
2. 点「应用 N 项」核对清单。取消或按 Esc 不写入。点「应用并退出」后会再次核对来源和目标，备份本次涉及的原件。成功后请从启动器手动重启。
3. 重启后从 Profiles 查看「上次结果」。要回退时选择「撤销上次导入」。原版会恢复整份 `options.txt`，模组只还原导入的字段。若提示冲突，先取消并另存本地修改，再决定是否覆盖。撤销成功也需要重启。游戏版本不同或旧备份缺少版本记录时，无法自动撤销。请保留原件，手动核对差异。
4. 可选模组默认不勾选。Fabric 和 NeoForge 仅支持 Sodium 区块构建线程和 Sodium Extra 水动画，Fabric 另支持 Mod Menu 紧凑列表。仅限[已验证版本和字段](docs/import-rules.md#模组适配候选)。Forge 不启用这三项。

**试用前请备份共享库和实例配置。** 同名保存会覆盖共享文件。确认删除会影响所有实例，预览后文件内容发生变化时需重新核对。独立的「旧版加载」仍可能补写缺键、整份覆盖模组文件，不支持智能撤销。遇到未完成操作，请先退出并另存当前文件，保留实例内 `profilehub/backups/` 的清单和原件，按[恢复说明](docs/smart-import.md#15-下次开发从这里开始)逐份核对。

## 安装 Fabric 1.0

1. 使用 Java 21 和 Fabric Loader 0.19.3 或以上版本。
2. 将 `ProfileHub-1.0.jar` 和与当前游戏版本匹配的 Fabric API 放入实例的 `mods/` 目录。
3. 启动游戏。首次引导可以进入配置管理，也可以跳过。此后可从标题界面的「Profiles」按钮进入。

## Fabric 1.0 的保存、加载与删除

- **保存**　输入配置名称，点击「保存该客户端的配置」。多个实例通过同一系统用户的 `~/ProfileHub/<名称>.json` 共享配置。Windows 下目录为 `%USERPROFILE%\ProfileHub`。
- **加载**　从列表选择配置，在详情页点击「加载配置」。点击「确定」会退出游戏，之后需要从启动器手动启动。
- **删除**　在详情页点击「删除配置」并确认。删除的是共享文件，其他实例也将无法再使用它。

原版 `options.txt` 按白名单导出，包含视频、音频、语言和辅助功能等选项。使用模组正常导出的配置时，按键绑定和资源包选择保留在本地。

**导入前建议备份目标实例的 `options.txt` 和相关模组配置。** 1.0 会将视距等设置一起导入，并可能整份覆盖 Sodium、Sodium Extra 和 Mod Menu 的配置文件。写入失败时仍可能出现重启提示。差异预览、逐项选择和撤销功能见[智能导入计划](docs/smart-import.md)。

## 从源码构建

使用带 `javac` 的 JDK 21 和仓库中的 Gradle Wrapper。在仓库根目录执行以下命令，Windows 下将 `sh gradlew` 换为 `.\gradlew.bat`。

### 保留完整功能的 Fabric 工程

```sh
sh gradlew -p legacy-fabric build
```

产物为 `legacy-fabric/build/libs/ProfileHub-1.0+compat.jar`。修订版将游戏版本声明收紧到 `>=1.21 <1.21.6`，保留 1.0 的 Java 代码。原发布包和标签保持不变。

### 三加载器迁移工程

```sh
sh gradlew :common:test :fabric:build :forge:build :neoforge:build
```

各端测试包位于对应模块的 `build/libs/`。每个包已包含 `common` 代码，单个实例只使用对应平台的一个 JAR。使用 Python 3.11+ 和 JDK 的 `javap` 校验成品，生成只含三个 JAR 和 `SHA256SUMS` 的 `build/delivery/`。

```sh
python3 scripts/verify_jars.py --stage
python3 -m unittest discover -s scripts -v
```

具体版本与验收步骤见[开发进度](docs/README.md)和[迁移方案](docs/architectury-migration.md)。1.21 至 1.21.4 的[分版构建](docs/build-and-delivery.md#mv-3-早期版本复核)和[实测范围](docs/mv-3.md)仅供开发验证。26.3 的 JDK 25 独立构建、Forge 路径和检查见[成品复核](docs/build-and-delivery.md#mv-5-263-成品复核)，26.1.2 与 26.2 见[分版命令](docs/build-and-delivery.md#mv-6-两个-26x-目标)，后续计划见 [P9 多版本开发路线](docs/multi-version.md)。

## 许可证

[MIT](LICENSE)
