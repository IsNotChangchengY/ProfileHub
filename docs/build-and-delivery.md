# 三加载器构建与 GitHub 发布

[开发进度](README.md) · [P7 验收记录](compatibility.md#p7-构建与交付) · [工作流](../.github/workflows/build.yml)

开发包用于 Minecraft 1.21.5 的隔离测试。原有 [Fabric 1.0 下载](https://github.com/IsNotChangchengY/ProfileHub/releases/tag/ph1.0%2Bmc1.21)和标签保持不变。P1 至 P9 统一面向 `2.0.0`。分支推送、PR 和手动构建只生成测试产物。只有维护者确认后推送的新版本标签会触发[公开发布](#按标签发布)。工作流不创建标签，也不上传到模组平台。

**适用范围**　常规交付和标签流程只对应 1.21.5 三端。26.3 开发包的构建、检查和独立暂存见 [MV-1 双版本复核](#mv-1-双版本复核)和 [MV-5 成品复核](#mv-5-263-成品复核)。当前工作流只收集一个游戏版本的三个 JAR，尚未实现多版本发布。

## 构建前

1. 在迁移分支检查 `git status -sb` 和 `git rev-parse HEAD`。普通构建使用根 [gradle.properties](../gradle.properties) 中的 `mod_version`。标签构建从标签取版本并只在当次 Gradle 命令中覆盖该属性。文件名和三端元数据须通过同一版本的检查。不要改动 `legacy-fabric` 的版本。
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

SI-1 起，`scripts/verify_jars.py` 的 `CONFIG_CLASSES` 还包含 `org/profilehub/importer` 下的全部类和内部类。新增比较模型时同步清单。三端均检查这些类不引用 Minecraft 和加载器类。公共层的[比较器测试](../common/src/test/java/org/profilehub/importer)只使用临时文件与模拟能力，不能代替客户端验收。

SI-2 起，`PREVIEW_CLASSES` 列出环境采集、界面及其内部类，`PREVIEW_MODELS` 额外检查选择和展示模型不依赖游戏。检查三端初始化方法的加载器参数、列表到预览的入口和 `ProfileFiles.compare` 调用。预览类直接调用保存、删除、全量应用或引用旧版加载流程时检查失败。用 `test_delivery.py` 的反例测试和实际客户端文件对照验证边界。

SI-3 起，`ImportConfirmScreen` 独立于只读预览和旧版全量确认。检查三端成品的勾选入口、确认按钮、能力重采、选择性导入和成功分支。失败分支必须跳过唯一的选择性退出调用。保留旧版确认回调的独立检查。文件事务、清单和快照类继续按 `CONFIG_CLASSES` 检查平台隔离。

SI-4 起，另查 `ProfileMenu` 到上次结果和 `RestoreConfirmScreen` 的入口。只有该确认页可以调用 `ImportService.restore`，且仅在成功分支退出。检查脚本拒绝界面直接执行文件事务。交付反例覆盖缺少入口、绕过确认、混用全量加载、失败后退出和重复调用退出。

SI-5 增加 `ModAdapter` 和 `ProfileReader$Input`。检查平台版本查询、公共层模组检测、处理器上限和撤销确认的环境重采。反例包括移除适配器、叶子定位类或撤销环境重采。真实模组只放在隔离客户端，不加入构建依赖和成品。参见[验收记录](compatibility.md#si-5-可选模组适配)。

要复查可复现性，保留首轮交付目录副本，执行同一 Gradle 命令并追加 `--offline --rerun-tasks`，重新整理成品。再用 `git archive <完整提交> | tar -x -C <空目录>` 导出源码，复用已准备好的 Gradle 依赖缓存，在新目录重复离线重建与检查。逐端使用 `cmp` 比较三轮成品和对应 CI 包。差异排查先比 JDK 版本、依赖与映射，再看 `zipinfo -v`、清单、条目顺序、时间戳、换行和各条目内容。

## MV-1 双版本复核

在同一提交、同一检出中分开运行两套 Gradle 构建。每次把 `JAVA_HOME` 和 PATH 中的 `java`、`javac`、`javap` 切到指定的完整 JDK。用独立的临时 HOME 和 JVM `user.home`，可将 `GRADLE_USER_HOME` 指向专用的依赖缓存。两套构建共用根 `mod_version`，26.3 入口不处理发布标签。

**JDK 21**　先运行 `sh gradlew -p core test`，再执行上面的[本地构建](#本地构建)。公共核心单测的 XML 和 HTML 在 `core/build/jdk21/` 下。原四模块的完整报告仍在 `common/build/`，原三端成品和 `build/delivery/` 的选取规则不变。

**JDK 25**　[26.3 独立工程](../versions/26.3/build.gradle)使用 Gradle 9.7.1、Architectury Loom no-remap 1.17.495 和官方名称。直接运行 [Wrapper JAR](../versions/26.3/gradle/wrapper/gradle-wrapper.jar)，其 SHA-256 为 `7a9ce74cff467ca1bf60a4fcd9f05185acceda4d0f382434d393e17864262c5d`。[发行包校验值](../versions/26.3/gradle/wrapper/gradle-wrapper.properties)已固定。可对照 [Gradle 官方记录](https://gradle.org/release-checksums/)。以下从仓库根目录运行。

```sh
java -version
javap -version
(cd versions/26.3 && java -jar gradle/wrapper/gradle-wrapper.jar --version)
(cd versions/26.3 && java -jar gradle/wrapper/gradle-wrapper.jar --max-workers=2 :forge:build :fabric:build :neoforge:build)
python3 scripts/verify_26_3_test.py -v
python3 scripts/verify_26_3.py --stage
python3 scripts/verify_26_3.py --check-dir versions/26.3/build/delivery
(cd versions/26.3/build/delivery && sha256sum --strict --check SHA256SUMS)
```

- [公共核心](../core/build.gradle)只纳入 `common/src` 中的 `file`、`parser`、`importer`、对应测试和测试资源，编译使用 `--release 21` 和 Gson 2.11.0。JDK 25 测试运行使用 Gson 2.14.0。26.3 各端的 `build` 依赖同一个 `:core:test`，报告在 `core/build/jdk25/`。只复核核心时可在 JDK 25 下运行 `java -jar versions/26.3/gradle/wrapper/gradle-wrapper.jar -p core test`，无需游戏依赖。
- 单端示例为 `(cd versions/26.3 && java -jar gradle/wrapper/gradle-wrapper.jar -Ploader=forge :forge:build)` 和 `python3 scripts/verify_26_3.py --loader forge`。将三处 `forge` 同步替换为 `fabric` 或 `neoforge`。单端检查不整理目录。1.21.5 单端仍用根 Wrapper 和对应的 `:平台:build` 任务。
- 26.3 单端输出在 `versions/26.3/<平台>/build/libs/`。三端都完成后才能暂存。[检查脚本](../scripts/verify_26_3.py)检查核心与客户端的字节码主版本 65 和 69、官方名称、事件、客户端入口、资源和归档白名单。Forge 所用 Mixin 0.8.7 的配置保留 `JAVA_21`。暂存只替换 `versions/26.3/build/delivery/`。此目录及其 JAR 不加入 1.21.5 的 Actions 上传或发布清单。
- 依赖齐备后对两套构建均追加 `--offline --rerun-tasks`，交换版本顺序和三端任务顺序重跑。另用 `git archive <提交>` 导出到空目录复测。每次保存前一版本的 JAR、测试报告和暂存目录的摘要及修改时间，执行另一版本后对比。单端重建也须检查其他端产物。结合[实测记录](compatibility.md#mv-1-公共核心与双版本构建)逐个比对同目标 JAR。

MV-2 起，26.3 复用选择模型和两份确认页。试验包检查验证比较、勾选、环境重采与成功退出分支，拒绝从预览直接写入、旧版全量加载及绕过确认页执行事务。MV-5 增加独立的删除确认页，使用预览快照的来源摘要。运行 `python3 scripts/verify_26_3_test.py -v` 复核键鼠、绘制、预设读取、越权删除和重新取摘要等反例。

## MV-5 26.3 成品复核

**Forge 66.1.13** 使用上面的 JDK 25 和 Wrapper。从仓库根目录单独复核 Forge 时执行以下命令。

```sh
(cd versions/26.3 && java -jar gradle/wrapper/gradle-wrapper.jar --max-workers=2 -Ploader=forge :forge:build)
python3 scripts/verify_26_3.py --loader forge
sha256sum versions/26.3/forge/build/libs/ProfileHub-2.0.0+mc26.3-forge.jar
```

1. [独立工程](../versions/26.3/build.gradle)使用 Loom no-remap 和官方名称。[Forge 子工程](../versions/26.3/forge/build.gradle)使用 `loom.platform=forge` 和 `forge` 依赖，入口在客户端注册 `ClientTickEvent.Post.BUS`。共同的 Java 21 核心由 `:core` 编译。无需手工合包、ForgeGradle 或额外安装 Architectury API。
2. 检查 `META-INF/mods.toml` 的 `clientSideOnly` 和两个精确版本，`MANIFEST.MF` 的 `MixinConfigs: profilehub.client.mixins.json`，以及 `pack.mcmeta` 的资源格式 97.1。三端齐备后执行[双版本复核](#mv-1-双版本复核)中的整组命令。单端检查不能代替三端暂存、目录和摘要检查。
3. 使用官方安装器创建独立的 26.3 Forge 客户端。把 `versions/26.3/build/delivery/ProfileHub-2.0.0+mc26.3-forge.jar` 放在该实例的 `mods/`。核对实际装入的副本与暂存包字节相同。另两端分别安装 [26.3 固定依赖](../versions/26.3/gradle.properties)及对应成品。按[成品回归](multi-version.md#成品回归)执行，隔离游戏目录、HOME 和 JVM `user.home`。26.3 仍不参与常规分支上传或标签发布。

## MV-3 早期版本复核

在根目录用 JDK 21 和原 Wrapper。精确选择目标，勿与标签命令混用。依赖和实测边界见 [MV-3 记录](mv-3.md)。保留原 1.21.5 四模块命令及 26.3 独立工程。

```sh
sh gradlew -p core test
sh gradlew :common:test :fabric:build :forge:build :neoforge:build
python3 scripts/verify_jars.py --stage
python3 -m unittest discover -s scripts -v
for mc in 1.21.1 1.21.4 1.21 1.21.2 1.21.3; do
    set -- :common:test :fabric:build
    case "$mc" in
        1.21.1|1.21.4) set -- "$@" :forge:build :neoforge:build ;;
    esac
    sh gradlew --max-workers=2 -Pearly="$mc" "$@" || exit 1
    python3 scripts/verify_early.py "$mc" || exit 1
    delivery="build/early/$mc/delivery"
    (cd "$delivery" && sha256sum --strict --check SHA256SUMS) || exit 1
    python3 scripts/verify_early.py "$mc" --check-dir "$delivery" || exit 1
done
python3 scripts/verify_early_test.py -v
```

- [目标参数](../versions/early)只在指定 `-Pearly` 时生效。三端目标可用 `-PearlyFabricOnly` 配合 `:common:test :fabric:build` 只配置 Fabric。该轮不能代替三端交付检查。不要加 `--configure-on-demand`。缓存齐备可加 `--offline --rerun-tasks`。
- 原始产物在 `<平台>/build/early/<游戏版本>/libs/`，JUnit 在 `common/build/early/<游戏版本>/test-results/test/`。[专用检查](../scripts/verify_early.py)核对该版本的报告、游戏版本、平台、元数据、资源格式、字节码和归档，再替换该目标的专用暂存目录。复核目录时要求精确文件集合和严格摘要。单独运行[反例](../scripts/verify_early_test.py)需先有 1.21.5 与 1.21.1 的 Forge 包。
- 1.21 至 1.21.3 使用私有 Gson。确认最终包包含归档白名单内的 `org/profilehub/internal/gson/`、`LICENSE-Gson` 和 `NOTICE-Gson`，不应有 `com/google/gson/` 或独立依赖包。1.21.4 不需要私有副本。试验目标不加入原 Actions 的标签或分支交付。

## MV-4 较新版本复核

使用 JDK 21 和根目录 Gradle Wrapper。选择一个精确游戏版本，一次构建四模块。不得与 `-Pearly` 混用。常规命令仍只整理 1.21.5 三端，单独的目标产物和测试报告位于各模块的 `build/recent/<游戏版本>/`。

```sh
set -e
sh gradlew -p core test
for mc in 1.21.8 1.21.11; do
    sh gradlew --max-workers=2 -Precent="$mc" :common:test :fabric:build :forge:build :neoforge:build
    python3 scripts/verify_recent.py "$mc"
    delivery="build/recent/$mc/delivery"
    (cd "$delivery" && sha256sum --strict --check SHA256SUMS)
    python3 scripts/verify_recent.py "$mc" --check-dir "$delivery"
done
python3 scripts/verify_recent_test.py -v
```

[目标配置](../versions/recent)固定游戏和依赖。按目标映射编译版本读取、提示与 Forge 结束事件。沿用宿主严格 Gson。专用检查复核三端元数据、事件总线、标题注入、列表边框和非空预览文字的实际调用描述符。1.21.8 使用旧式按键参数和资源包 64，1.21.11 使用事件对象、行内容坐标和资源包 75.0 的上下界。反例只改临时副本。依赖缓存齐备后可追加 `--offline --rerun-tasks`。不要把这些包放入常规交付目录或标签流程。

**共享缓存时逐版串行执行。** Loom 的多版官方映射会使用同名的 `loom/mappings/layered+hash.40545` 坐标。若多个工作树并发构建不同游戏版本，须分别设置 `GRADLE_USER_HOME`。出现 `Minecraft.getInstance()` 缺失时，先对照同目标各平台 `mappings-base.tiny` 和实际命名包。若已串版，用空的专用 Gradle 用户目录重新构建。不要修改调用为混淆名。

## MV-6 两个 26.x 目标

从仓库根目录运行。先用 JDK 21 执行 `sh gradlew -p core test`，再切换至 JDK 25。使用 Gradle 9.7.1 和 Architectury Loom no-remap 1.17.495。两个目标共享 `versions/26.3` 的 Wrapper、入口与界面。未提供 `-Pmodern` 时仍构建 26.3。用同一 Gradle 用户目录时串行执行。命令中的 `--stage` 只整理本地测试包。

```sh
set -eu
for mc in 26.1.2 26.2; do
  (
    cd versions/26.3
    java -jar gradle/wrapper/gradle-wrapper.jar -Pmodern="$mc" :forge:build :fabric:build :neoforge:build
  )
  python3 scripts/verify_modern_test.py "$mc" -v
  python3 scripts/verify_26_3.py --mc "$mc" --stage
  delivery="versions/26.3/build/$mc/build/delivery"
  (cd "$delivery" && sha256sum --strict --check SHA256SUMS)
  python3 scripts/verify_26_3.py --mc "$mc" --check-dir "$delivery"
done
```

单端开发在 Gradle 命令中使用 `-Ploader=forge :forge:build` 替换三个任务，复核使用 `--mc 26.1.2 --loader forge`。其他加载器用对应名称。Forge 使用同一 no-remap 构建的 `jar`，无需运行 ForgeGradle 或再次映射。各目标的 `<加载器>/build/libs` 和 `core/build/test-results/test` 都在 `versions/26.3/build/<游戏版本>/` 下，不借用其他版本的测试报告。常规交付和工作流保持 1.21.5。详见 [MV-6 分阶段验证](mv-6.md)。

复核前保留完整的根工程目录。Fabric 与 NeoForge 复用根目录下的平台入口。只导出 `versions/26.3`、`common` 和 `core` 会缺少两个入口。按 [MV-5 的 Forge 路径](#mv-5-263-成品复核)检查目标精确依赖，并按 [MV-6 实测](mv-6.md)验证删除、重启与恢复。

## GitHub Actions

[ProfileHub build](https://github.com/IsNotChangchengY/ProfileHub/actions/workflows/build.yml) 监听推送到 `refactor/architectury-1.21.5`、`main` 及以它们为目标的 `pull_request`。只有包含该工作流的版本才能执行。PR 默认检出 GitHub 的合并测试提交。支持 [`workflow_dispatch`](https://docs.github.com/actions/managing-workflow-runs-and-deployments/managing-workflow-runs/manually-running-a-workflow)，但 GitHub 要求工作流已存在于默认分支，届时可在 Actions 页面选择分支手动运行。

- 同一事件和分支有新运行时取消旧运行。标签运行不自动取消。Ubuntu 24.04 构建任务限时 45 分钟，一次 Gradle 调用共用四模块依赖解析。Temurin 21 和 Python 3.12，输出实际提交与工具版本。
- 官方 Action 按完整提交固定，行尾标明版本。更新前核对对应发行说明、`action.yml` 和 runner 兼容性，用 actionlint 检查工作流。构建任务只给 `contents: read`，检出后不保留凭据，不使用 `pull_request_target` 或私有密钥。
- Gradle 官方 setup-gradle 在执行 Wrapper 前验证 JAR。使用 basic 缓存，只有目标分支的 push 写入缓存。PR、标签和手动运行只读。测试、编译、静态检查或交付测试失败都会阻止后续成品上传。非发布构建的 Gradle 任务失败时仍尝试保留已有 JUnit 报告。

下列官方 Action 使用 Node.js 24。发布任务专用的下载步骤需在首次推送版本标签时做线上验收。

| 用途 | 固定版本 |
| --- | --- |
| 检出 | [actions/checkout v7.0.1](https://github.com/actions/checkout/releases/tag/v7.0.1) |
| JDK | [actions/setup-java v6.3.0](https://github.com/actions/setup-java/releases/tag/v6.3.0) |
| Python | [actions/setup-python v7.1.0](https://github.com/actions/setup-python/releases/tag/v7.1.0) |
| Wrapper 校验与缓存 | [gradle/actions/setup-gradle v6.5.0](https://github.com/gradle/actions/releases/tag/v6.5.0) |
| 归档 | [actions/upload-artifact v7.0.2](https://github.com/actions/upload-artifact/releases/tag/v7.0.2) |
| 发布任务下载 | [actions/download-artifact v8.0.2](https://github.com/actions/download-artifact/releases/tag/v8.0.2) |

## 按标签发布

1. 在准备打标签的提交中加入 `.github/release-notes/<完整标签>.md`，例如 [v2.0.0.md](../.github/release-notes/v2.0.0.md)。使用非空 UTF-8 Markdown。下一版如 `v2.1.0` 使用独立的 `v2.1.0.md`。正文原样读取，不自动拼接提交记录。
2. 先运行下方本地演练和[正式发布前检查](#正式发布前)。**只有维护者明确确认后**，才向 GitHub 推送指向已验收提交的新标签。标签须为小写 `v` 加三段数字，例如 `v2.0.0`。推送此标签会公开发布。禁止用正式标签测试工作流。
3. 构建任务核对标签、说明、公共层测试、三端版本、归档和交付测试。只传递一个名为 `ProfileHub-release` 的内部 Artifact，其中只有三个 JAR。无独立校验文件、测试报告或说明附件。
4. 独立的 `publish` 任务限时 10 分钟，只有此任务拥有 `contents: write`。它只检出说明目录，核对当前标签提交与构建提交一致，下载同次运行的三个 JAR，并以 `ProfileHub v2.0.0` 这样的标题创建 GitHub Release。三个 JAR 直接作为附件，GitHub 自带的源码 ZIP 和 TAR.GZ 下载链接由平台生成。
5. 说明缺失、构建失败、标签移动、附件缺失或多余时停止。标签删除、更新以及手动运行不会触发新发布。工作流不覆盖已有 Release。若网络异常，先检查对应运行、草稿和已上传的附件。只有原标签和已验收代码仍一致、没有冲突的 Release 或草稿时才重跑失败任务。需要修改源码或说明时，准备新提交和新的版本标签，保留已发布的标签。

在仓库根目录执行以下命令可演练标签构建。不会创建标签或访问发布接口。会替换 `build/delivery/` 的内容。

```sh
(
    set -eu
    export PROFILEHUB_RELEASE_TAG=v2.0.0
    version=$(python3 scripts/verify_jars.py --release-version "$PROFILEHUB_RELEASE_TAG")
    sh gradlew :common:test :fabric:build :forge:build :neoforge:build "-Pmod_version=$version"
    python3 -m unittest discover -s scripts -v
    python3 scripts/verify_jars.py --stage-release "$PROFILEHUB_RELEASE_TAG"
)
```

## 下载、复核与安装

以下校验文件和测试报告来自普通 CI。使用 Release 时只需下载一个与加载器对应的 JAR。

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
- 维护者另行决定合并、标签和正式发布。保留旧版下载与校验值。回退时先退出游戏，移除新包，换回对应平台的已知可用版本并从备份恢复配置。Fabric 1.0 只适用于 Fabric，切勿把它放进 Forge 或 NeoForge。智能导入只在能够核实本实例及游戏版本时允许撤销最近一次成功导入。旧清单缺版本或版本不符时保留原件并手动核对。旧版全量加载没有该保护。
