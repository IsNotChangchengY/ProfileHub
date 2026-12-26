# MV-0 只读菜单探针

仅用于[可行性调研](../../docs/mv-0.md)。模组 ID 为 `mv0probe`，显示名与 ProfileHub 区分。探针只复用 `OptionsCategory` 和内嵌的 1.0 七分类样例，使用 Gson 读取固定资源。没有玩家文件路径、应用、撤销或退出代码。禁止把探针加入根构建或交付清单。

## 准备

从仓库根目录运行，使用 Python 3.11+。目标目录必须不存在。生成器固定三个游戏版本各三端的依赖，不读取用户配置。每次都用全新的游戏目录、HOME 与 JVM 主目录。不要链接玩家目录或复用真实启动器的资料。

```sh
lab=$(mktemp -d)
export HOME="$lab/home"
mkdir "$HOME"
export JAVA_TOOL_OPTIONS="-Duser.home=$HOME"
python3 scripts/mv0/prepare.py "$lab/fg26" 26.3 forge
python3 scripts/mv0/prepare.py "$lab/loomfg" 26.3 forge --loom-forge
python3 scripts/mv0/prepare.py "$lab/fab26" 26.3 fabric
python3 scripts/mv0/prepare.py "$lab/neo26" 26.3 neoforge
```

按测试机设置保留必要的代理和证书选项。26.3 使用 JDK 25 和 [Forge 66.1.13 MDK](https://maven.minecraftforge.net/net/minecraftforge/forge/26.3-66.1.13/forge-26.3-66.1.13-mdk.zip) 的 Gradle 9.7.1 Wrapper。在独立目录解压 MDK，令 `mdk` 指向该目录。核对 Wrapper JAR 与发行 ZIP 的[官方校验值](https://gradle.org/release-checksums/)，在临时 Wrapper 配置写入对应 `distributionSha256Sum`。先单独构建 Forge，避免与其他版本的反编译争用内存。

```sh
sh "$mdk/gradlew" -p "$lab/fg26" --no-daemon --max-workers=1 -Dorg.gradle.jvmargs=-Xmx512m jar
sh "$mdk/gradlew" -p "$lab/loomfg" --no-daemon --max-workers=1 jar
sh "$mdk/gradlew" -p "$lab/fab26" --no-daemon --max-workers=2 jar
sh "$mdk/gradlew" -p "$lab/neo26" --no-daemon --max-workers=2 jar
```

`fg26` 使用 ForgeGradle 7.0.42，`loomfg` 使用 Architectury Loom no-remap 1.17.495。生成的源码相同，两个目录的 `build/libs/mv0-26.3-forge.jar` 需要分别校验、分别启动。官方示例另用 `sh "$mdk/gradlew" -p "$mdk" --no-configuration-cache --no-daemon --max-workers=1 compileJava jar`，不要装入探针实例。

1.21.1 和 1.21.11 使用 JDK 21。Fabric 使用本仓库 Wrapper 9.6.1，选 `build/libs/` 下的 remapJar。另两个加载器的 Gradle 模板供后续试验，本轮实测用下文的安装器路径。

```sh
for game in 1.21.1 1.21.11; do
    for loader in fabric forge neoforge; do
        python3 scripts/mv0/prepare.py "$lab/$game-$loader" "$game" "$loader"
    done
    sh gradlew -p "$lab/$game-fabric" --no-daemon --max-workers=2 remapJar
done
```

## 对照安装器路径

使用与目标完全匹配的官方 installer 在专用空启动器目录安装客户端。设置 `project` 为生成的目录，`cp` 为安装后当前平台的命名客户端与库的类路径，`loader` 为 `forge` 或 `neoforge`。先取安装器生成的补丁 JAR，再按加载器 JSON、原版 JSON 顺序加入本平台库。不能把多个游戏版本或不同平台的库混在一起。NeoForge 21.1.268 安装器的 JVM 参数中，`${version_name}` 需要与原版客户端 JAR 的文件名（不含扩展名）一致，避免重复加载客户端模块。

- Forge 取对应的 `forge-*-client.jar`、universal、FML 和 Mixin 等。26.3 另可直接用未混淆的官方客户端加 Forge 库。
- NeoForge 21.1.268 还需加入安装器生成的 `client-*-srg.jar` 和 `neoforge-*-client.jar`。21.11.48 使用 `minecraft-client-patched-21.11.48.jar`。仅使用 universal 会缺游戏类。

在 Linux 的新目录中执行。示例用 1.21.x，26.3 换用 JDK 25 和 `--release 25`。原生入口和 Mixin 均须通过实际加载验证。

```sh
(
    set -eu
    cd "$project"
    mkdir classes
    find src/main/java -name '*.java' > sources
    javac --release 21 -proc:none -cp "$cp" -d classes @sources
    set --
    if [ "$loader" = forge ]; then
        echo 'MixinConfigs: mv0.mixins.json' > probe.mf
        set -- --manifest probe.mf
    fi
    jar --create --file probe.jar --date=2026-12-26T00:00:00Z "$@" -C classes . -C src/main/resources .
    sha256sum probe.jar
)
```

## 观察

只将一个对应的探针装入该次空实例的 `mods/`。Fabric 另装表内 Fabric API。核对实际 JAR 摘要。按官方版本 JSON 的主类、游戏参数及 JVM 参数启动演示客户端，给每次启动单独指定 `--gameDir`、`HOME` 和 `-Duser.home`。基准为 800×560，选项预置 `onboardAccessibility:false`、`guiScale:2`、`maxFps:30`。Linux 虚拟显示器上的 26.3 可用 `SDL_VIDEO_FORCE_EGL=1`。

等加载遮罩消失。检查原生入口日志 `MV0 <loader>` 和每个标题画面的唯一按钮。点击左上角 MV-0 Profiles，再点 profile-1.0.json，核对 `MV0 list`、`MV0 renderDistance = 12 / 7 categories`、可见文字、边框。两次 Esc 后从标题正常退出。分别记录首个错误、复测环境、退出码和未测项。遮罩消失前后可能重复初始化，日志条数不能代替可见按钮计数。

## 归档核对

用 `python3 scripts/mv0/check.py <探针.jar> <游戏版本> <加载器>` 对照固定样例、元数据和资源，检查四个类的字节码版本、Forge 清单、重名和意外条目，输出 SHA-256。对文件接口的字节串检查只能发现部分误引用。工具只检查本实验的包，不能替代源码审查、客户端实测或成品交付检查。
