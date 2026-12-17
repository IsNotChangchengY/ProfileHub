# ProfileHub

ProfileHub 是一个纯客户端 Minecraft 模组。它把常用设置保存为 JSON，方便玩家在不同整合包之间复用语言、音量、画面和辅助功能等个人偏好。服务端无需安装。

**玩家请下载 [Fabric 1.0](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21)。** 已验证核心流程的游戏版本为 **Minecraft 1.21 至 1.21.5**。原发布包在 1.21.6 至 1.21.11 会出现界面崩溃，详见[兼容性记录](docs/compatibility.md)。

**ProfileHub 2.0.0** 面向 Minecraft 1.21.5，分支构建仅供测试。正式发布后，请从 [Releases](https://github.com/IsNotChangchengY/ProfileHub/releases) 选择与 Fabric、Forge 或 NeoForge 对应的一个 JAR。各实例共享配置库，首次引导分别显示。跳过后仍可从标题界面点击 Profiles，详见[开发包下载、安装和校验方法](docs/build-and-delivery.md#下载复核与安装)及 [2.0 更新说明](.github/release-notes/v2.0.0.md)。

**测试包的加载方式有变化。** 在详情页点击「加载配置」，再点「应用并退出」才会写入设置。取消或按 Esc 可返回详情。成功后请从启动器手动重启。同名保存仍会覆盖原文件，导入时可能整份替换 Sodium、Sodium Extra 和 Mod Menu 的配置，包括未安装模组的残留文件。试用前请备份。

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

具体版本、验收步骤和下一阶段见[开发进度](docs/README.md)和[迁移方案](docs/architectury-migration.md)。

## 许可证

[MIT](LICENSE)
