# ProfileHub

ProfileHub 是一个纯客户端 Minecraft 模组。它把常用设置保存为 JSON，方便玩家在不同整合包之间复用语言、音量、画面和辅助功能等个人偏好。服务端无需安装。

**玩家请下载 [Fabric 1.0](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21)。** 已验证核心流程的游戏版本为 **Minecraft 1.21 至 1.21.5**。原发布包在 1.21.6 至 1.21.11 会出现界面崩溃，详见[兼容性记录](docs/compatibility.md)。

本分支的 `1.0.0-dev.p5` 是 Minecraft 1.21.5 的三加载器迁移测试包。Fabric、Forge 和 NeoForge 都会在新实例首次进入标题界面后显示引导。选择「跳过」后，仍可从 Profiles 按钮进入。不同实例共享配置库，各自保留引导标记。Forge 和 NeoForge 已用演示客户端验证首次引导、重启和配置读写，三端完整互通测试留在 P6。详见[测试记录](docs/compatibility.md#p5-forge-与-neoforge)。

测试包仍会覆盖同名配置及部分模组的整份配置文件，试用前请备份。

## 安装 Fabric 1.0

1. 使用 Java 21 和 Fabric Loader 0.19.3 或以上版本。
2. 将 `ProfileHub-1.0.jar` 和与当前游戏版本匹配的 Fabric API 放入实例的 `mods/` 目录。
3. 启动游戏。首次引导可以进入配置管理，也可以跳过。此后可从标题界面的「Profiles」按钮进入。

## 保存、加载与删除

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

各端测试包位于对应模块的 `build/libs/`。每个包已包含 `common` 代码，单个实例只使用对应平台的一个 JAR。可选的静态检查使用 Python 3.11 以上版本和 JDK 的 `javap`。

```sh
python3 scripts/verify_jars.py
```

具体版本、验收步骤和下一阶段见[开发进度](docs/README.md)和[迁移方案](docs/architectury-migration.md)。

## 许可证

[MIT](LICENSE)
