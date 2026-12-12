# ProfileHub

一个 Minecraft Fabric 模组，用于**保存、管理和加载你的游戏设置（options）配置**。

当你拥有多个客户端、或经常切换整合包、或想让朋友的设置快速同步到你电脑上时，ProfileHub 可以让你一键保存/加载配置，免去每次手动调整的麻烦。

---

## 功能

- **保存配置**：将当前客户端的游戏设置（视频、音频、语言、辅助功能等）保存为一份 JSON 配置文件
- **加载配置**：一键将之前保存的配置应用到当前客户端，应用后重启游戏即可生效
- **配置管理**：支持保存多份配置，可随时切换不同的设置方案
- **首次引导**：首次安装模组后，进入游戏时会弹出引导界面，帮助快速上手
- **标题界面入口**：主标题界面增加「Profiles」按钮，方便随时进入配置管理

原版设置按白名单保存，按键绑定和资源包选择保留在本地。下列模组配置在加载时会整份覆盖，建议先备份目标实例的配置。

- Minecraft 原版 `options.txt`（视频、音频、语言、辅助功能等白名单选项）
- Sodium 模组的 `sodium-options.json`
- Sodium Extra 模组的 `sodium-extra-options.json`
- Mod Menu 模组的 `modmenu.json`

---

## 安装

### 前置要求

- Minecraft **1.21 至 1.21.5**（含两端），Java 21
- Fabric Loader **>= 0.19.3**
- 与当前游戏版本匹配的 Fabric API

[Fabric 1.0 原发布包](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21) 在 1.21.6 至 1.21.11 有已知界面崩溃问题。源码修订版 `1.0+compat` 已收紧版本声明，原下载文件保持不变。详见[兼容性记录](docs/compatibility.md)。

### 安装步骤

1. 下载本模组的 `.jar` 文件
2. 将其放入 Minecraft 游戏目录下的 `mods` 文件夹
3. 确保已安装 Fabric API
4. 启动游戏

---

## 使用说明

### 首次使用

第一次安装 ProfileHub 后进入游戏，会自动弹出引导界面，你可以选择：

- **「保存/加载配置」**：进入配置管理主界面
- **「跳过」**：关闭引导，稍后可通过标题界面的「Profiles」按钮进入

### 保存配置

1. 在主标题界面点击「Profiles」按钮，或在引导界面点击「保存/加载配置」
2. 在输入框中输入配置名称（如"我的设置"、"生存配置"）
3. 点击「保存该客户端的配置」
4. 配置将以 JSON 格式保存在 `用户目录/ProfileHub/` 下

### 加载配置

1. 进入 Profiles 主菜单
2. 点击你想加载的配置名称
3. 在配置详情页点击「加载配置」
4. 弹出重启确认界面，点击「确定」退出游戏，再从启动器手动启动使配置生效

### 删除配置

1. 进入配置详情页
2. 点击「删除配置」
3. 二次确认后即可删除

---

## 配置文件存储位置

所有配置保存在用户主目录下的 `ProfileHub` 文件夹中：

- **Windows**：`C:\Users\你的用户名\ProfileHub\`
- **Linux**：`/home/你的用户名/ProfileHub/`
- **macOS**：`/Users/你的用户名/ProfileHub/`

由于配置存储在用户目录而非 `.minecraft` 目录下，即使切换客户端或版本，配置文件也能被统一访问。

---

## 构建

如果你想从源码构建本模组：

```bash
# 克隆仓库
git clone https://github.com/IsNotChangchengY/ProfileHub.git
cd ProfileHub

# 使用 Gradle 构建
sh gradlew build
```

构建产物位于 `build/libs/` 目录下。

---

## 技术栈

- **语言**：Java 21
- **构建工具**：Gradle + Fabric Loom
- **模组框架**：Fabric
- **Mixin**：用于向标题界面注入按钮
- **JSON 解析**：Gson

---

## 许可证

本项目采用 MIT 许可证。详见 LICENSE 文件。
