# 三加载器开发包的构建与交付

[开发进度](README.md) · [P7 验收记录](compatibility.md#p7-构建与交付) · [工作流](../.github/workflows/build.yml)

开发包用于 Minecraft 1.21.5 的隔离测试。原有 [Fabric 1.0 下载](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21)和标签保持不变。这个流程没有创建标签、Release 或上传到模组平台的步骤。

## 构建前

1. 在迁移分支检查 `git status -sb` 和 `git rev-parse HEAD`。版本只改根 [gradle.properties](../gradle.properties) 中的 `mod_version`。文件名、三端元数据和检查脚本从同一组属性取值。不要改动 `legacy-fabric` 的版本。
2. 准备完整 JDK 21（含 `javac`、`javap`）和 Python 3.11+。使用仓库 Wrapper 9.6.1。其余[版本和映射](architectury-migration.md#p0-已验证的边界)保持锁定，首次构建需要联网。Windows 将 `sh gradlew` 换为 `.\gradlew.bat`。
3. 从 Gradle 官方核对 [Wrapper JAR](https://services.gradle.org/distributions/gradle-9.6.1-wrapper.jar.sha256) 和 [bin.zip](https://services.gradle.org/distributions/gradle-9.6.1-bin.zip.sha256)。本版 Wrapper JAR SHA-256 为 `497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7`。ZIP 的摘要见 [distributionSha256Sum](../gradle/wrapper/gradle-wrapper.properties)，仅在安装时校验下载。怀疑缓存异常时使用空的 Gradle 用户目录重试。保留 HTTPS 和证书验证。

## 本地构建

在根目录依次运行，任一步报错即停止交付。

```sh
java -version
javac -version
javap -version
sh gradlew --version
sh gradlew :common:test :fabric:build :forge:build :neoforge:build
python3 scripts/verify_jars.py --stage
(cd build/delivery && sha256sum --strict --check SHA256SUMS)
python3 -m unittest discover -s scripts -v
```

[verify_jars.py](../scripts/verify_jars.py) 不带参数时只检查各模块 `build/libs/` 下本版本的三个成品。加 `--stage` 会清空专用输出 `build/delivery/`，检查公共层 JUnit XML，在临时目录校验三个成品的归档、版本、入口、映射和客户端边界，全部成功后生成交付目录。勿在此目录手工存放文件。脚本不会重新编译源码，先用同一提交运行 Gradle。不要单独交付 common、开发包、源码包或中间包。测试脚本只改临时副本。

要复查可复现性，保留首轮交付目录副本，执行同一 Gradle 命令并追加 `--offline --rerun-tasks`，重新整理成品。再用 `git archive <完整提交> | tar -x -C <空目录>` 导出源码，复用已准备好的 Gradle 依赖缓存，在新目录重复离线重建与检查。逐端使用 `cmp` 比较三轮成品和对应 CI 包。差异排查先比 JDK 版本、依赖与映射，再看 `zipinfo -v`、清单、条目顺序、时间戳、换行和各条目内容。

## GitHub Actions

[ProfileHub build](https://github.com/IsNotChangchengY/ProfileHub/actions/workflows/build.yml) 监听推送到 `refactor/architectury-1.21.5`、`main` 及以它们为目标的 `pull_request`。只有包含该工作流的版本才能执行。PR 默认检出 GitHub 的合并测试提交。支持 [`workflow_dispatch`](https://docs.github.com/actions/managing-workflow-runs-and-deployments/managing-workflow-runs/manually-running-a-workflow)，但 GitHub 要求工作流已存在于默认分支，届时可在 Actions 页面选择分支手动运行。

- 同一事件、同一引用有新运行时取消旧运行。单个 Ubuntu 24.04 任务限时 45 分钟，一次 Gradle 调用共用四模块依赖解析。Temurin 21 和 Python 3.12，输出实际提交与工具版本。
- 官方 Action 按完整提交固定，行尾标明版本。更新前核对对应发行说明、`action.yml` 和 runner 兼容性，用 actionlint 检查工作流。只给 `contents: read`，检出后不保留凭据，不使用 `pull_request_target` 或私有密钥。
- Gradle 官方 setup-gradle 在执行 Wrapper 前验证 JAR。使用 basic 缓存，只有目标分支的 push 写入缓存。PR 和手动运行只读。测试、编译、静态检查或交付测试失败都会阻止后续成品上传。Gradle 失败时仍尝试保留已有 JUnit 报告。

P7 核对过以下官方发行版及对应的 Action 输入定义。它们使用 Node.js 24，首次运行已在 GitHub 托管 runner 上完成。

| 用途 | 固定版本 |
| --- | --- |
| 检出 | [actions/checkout v7.0.1](https://github.com/actions/checkout/releases/tag/v7.0.1) |
| JDK | [actions/setup-java v6.3.0](https://github.com/actions/setup-java/releases/tag/v6.3.0) |
| Python | [actions/setup-python v7.1.0](https://github.com/actions/setup-python/releases/tag/v7.1.0) |
| Wrapper 校验与缓存 | [gradle/actions/setup-gradle v6.5.0](https://github.com/gradle/actions/releases/tag/v6.5.0) |
| 归档 | [actions/upload-artifact v7.0.2](https://github.com/actions/upload-artifact/releases/tag/v7.0.2) |

## 下载、复核与安装

从[迁移分支的运行列表](https://github.com/IsNotChangchengY/ProfileHub/actions?query=branch%3Arefactor%2Farchitectury-1.21.5)进入对应运行，先确认事件、完整提交和最终状态。登录 GitHub，在成功运行的 Artifacts 区下载所需文件，保留期设为 14 天。PR 产物来自待审代码，安装前需审查来源。

| Artifact | 内容 | 运行条件 |
| --- | --- | --- |
| `ProfileHub-fabric` | 一个 `-fabric.jar` | Fabric Loader 0.19.3，另装 Fabric API `0.128.2+1.21.5` |
| `ProfileHub-forge` | 一个 `-forge.jar` | Forge 55.1.18 |
| `ProfileHub-neoforge` | 一个 `-neoforge.jar` | NeoForge 21.5.101 |
| `ProfileHub-checksums` | 三行 `SHA256SUMS` | 对应同一次运行解压后的三个 JAR |
| `common-tests` | 公共层 JUnit XML 和 HTML 报告 | 单独解压，不放入交付目录 |

也可在对应提交的源码根目录用 GitHub CLI 下载。用实际运行编号替换 `RUN_ID`，目标目录应为空。

```sh
for name in fabric forge neoforge checksums; do
    gh run download RUN_ID --name "ProfileHub-$name" --dir build/download || exit 1
done
python3 scripts/verify_jars.py --check-dir build/download
(cd build/download && sha256sum --strict --check SHA256SUMS)
```

只下载单个平台时，用 `sha256sum <文件>`、macOS 的 `shasum -a 256 <文件>` 或 PowerShell 的 `Get-FileHash <文件> -Algorithm SHA256` 对照同名行。外层 ZIP 的摘要与 JAR 的摘要不同。同一来源的校验文件可检测传输错误，不能代替对提交和构建来源的审查。

每个客户端只把匹配加载器的一个 ProfileHub JAR 放进实例 `mods/`，使用 Java 21 和 Minecraft 1.21.5。三端均不需要 Architectury API，服务端无需安装。试用前备份共享库、`options.txt` 和相关模组配置，确认退出后手动重启。

## 正式发布前

- 选定候选提交，复查游戏与加载器版本声明、CI 报告、三端摘要和干净源码重建。检查包内无调试文件、游戏资产或个人信息。变更版本后重新验收成品。
- 按[回归清单](compatibility.md#迁移后新增验收项)逐端测试首次引导、标题入口、保存、非空详情、取消、删除、应用并退出、重启、1.0 互读和双向互通。单独记录整合包、可选模组、系统及联机结果，只声明实际验证的组合。
- 维护者另行决定合并、标签和正式发布。保留旧版下载与校验值。回退时先退出游戏，移除新包，换回对应平台的已知可用版本并从备份恢复配置。Fabric 1.0 只适用于 Fabric，切勿把它放进 Forge 或 NeoForge。现阶段没有自动撤销。
