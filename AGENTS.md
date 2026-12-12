# ProfileHub 开发指南

ProfileHub 是纯客户端 Minecraft 模组。玩家在不同整合包之间复用个人设置时，应能保留整合包原有的按键、资源包和专属配置。面向维护者的说明使用中文，类名、配置键和日志标识保留原文。

## 从这里接手

1. 先读 [开发路线与进度](docs/README.md)，再检查 `git status --short --branch` 和 `git log -1 --oneline`。若代码已推进，以当前分支的实现和可复现测试为准。
2. 最近发布的基线是 **Fabric 1.0**（`ph1.0+mc1.21`，`4a0bb94`）。三加载器已完成独立工程预研，仓库内迁移尚未开始。现有源码仍在 `src/main` 和 `src/client`。
3. 下一项开发任务是 [Architectury 迁移](docs/architectury-migration.md) 的 P1。在独立迁移分支上搭建 `common`、`fabric`、`forge`、`neoforge`，先跑通 Minecraft 1.21.5。保留原 Fabric 基线供回归。若本次任务仅涉及规划或文档，就按该范围交付。
4. 对外宣称支持某个游戏版本前，查阅 [兼容性记录与验收步骤](docs/compatibility.md)。[智能导入](docs/smart-import.md) 排在三端迁移之后。

## 构建与验证

- 使用 JDK 21（包含 `javac`）和仓库的 Gradle Wrapper。当前单模块在 Linux/macOS 执行 `sh gradlew build`，Windows 执行 `.\gradlew.bat build`。基线的 `gradlew` 未设置可执行位。产物在 `build/libs/`。
- 当前开发客户端任务为 `sh gradlew runClient`。测试时隔离游戏目录和客户端 JVM 的 `user.home`，防止改动玩家共享的配置。仅改变工作目录不能隔离配置库。
- 迁移后再用 `:fabric:build`、`:forge:build`、`:neoforge:build`。检查最终发行包中的入口、元数据、公共类和 Mixin。分别记录编译、静态检查、游戏内验证结果，指出尚未测试的部分。
- 1.0 没有自动化测试源码。改动解析器时补充临时目录下的读写测试。改动界面或映射时，至少走完标题按钮、保存、详情、加载、退出后核对文件的流程。

## 兼容约定

- 保留模组 ID `profilehub`、`org.profilehub` 包名、`~/ProfileHub/<名称>.json` 和旧配置读取能力。`config/profilehub_init` 留在每个游戏实例内。不要把用户配置、游戏文件、日志或构建缓存提交到仓库。
- 迁移时把解析、界面和通用客户端逻辑放进 `common`。加载器入口、事件注册、运行目录和模组检测由平台模块提供。保留客户端边界，避免要求服务器安装。
- 迁移与功能修改分开提交。使用 [Conventional Commits](https://www.conventionalcommits.org/zh-hans/v1.0.0/)，例如 `build: configure Architectury subprojects`、`fix(import): report failed writes`、`docs: update the compatibility matrix`。
- 完成一个阶段后，更新 `docs/README.md` 的进度、验证证据和下一步，并同步本页的接手说明。版本支持有变时同时核对加载器元数据、README 和兼容性文档。
