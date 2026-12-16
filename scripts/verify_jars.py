"""用 Python 3.11+ 和 JDK 21 检查三个最终 JAR。先执行三端 build。"""

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
from tempfile import TemporaryDirectory
import tomllib
from xml.etree import ElementTree
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
MIXINS = "profilehub.client.mixins.json"
ICON = "assets/profilehub/icon.png"
CLIENT = "org/profilehub/client/ProfileHubClient"
GUIDE = "org/profilehub/client/FirstRunGuide"
TITLE = "org/profilehub/mixin/client/TitleScreenMixin"
GUI = "org/profilehub/client/gui"
SCREENS = {
    f"{GUI}/{name}" for name in (
        "ProfileScreen", "InitScreen", "ProfileMenu", "SubMenu", "SubMenu$Line",
        "DeleteConfirmScreen", "RestartConfirmScreen",
    )
}
CONFIG_CLASSES = {
    "org/profilehub/file/ProfileFiles",
    "org/profilehub/file/RootFileGenerator",
    "org/profilehub/parser/OptionsCategory",
    "org/profilehub/parser/OptionsParser",
    "org/profilehub/parser/OptionsParser$Result",
}
PLATFORMS = {
    "fabric": ("Fabric", "fabric.mod.json", "net/fabricmc/"),
    "forge": ("Forge", "META-INF/mods.toml", "net/minecraftforge/"),
    "neoforge": ("NeoForge", "META-INF/neoforge.mods.toml", "net/neoforged/"),
}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def verify_metadata(jar, platform, entry, props):
    path = PLATFORMS[platform][1]
    raw = jar.read(path).decode()
    check("${" not in raw, f"{path} 中有未展开的变量")
    mc = props["minecraft_version"]
    if platform == "fabric":
        mod = json.loads(raw)
        check(mod["id"] == "profilehub" and mod["environment"] == "client", "Fabric 客户端声明")
        check(mod["entrypoints"] == {"client": [entry.replace("/", ".")]}, "Fabric 入口")
        check(mod["mixins"] == [MIXINS] and mod["icon"] == ICON, "Fabric Mixin 或图标")
        check(mod["depends"]["minecraft"] == mc, "Fabric 游戏版本")
        check(mod["depends"]["fabricloader"] == ">=" + props["fabric_loader_version"], "Fabric Loader 版本")
        check(mod["depends"]["java"] == ">=21" and "fabric-api" in mod["depends"], "Fabric 依赖")
        check("architectury" not in mod["depends"], "Fabric 不应要求 Architectury API")
        license_id = mod["license"]
    else:
        data = tomllib.loads(raw)
        mod, = data["mods"]
        license_id = data["license"]
        check(mod["modId"] == "profilehub" and mod["logoFile"] == ICON, f"{path} ID 或图标")
        dependencies = data["dependencies"]["profilehub"]
        check(all(d.get("side") == "CLIENT" for d in dependencies), f"{path} 存在非客户端依赖")
        deps = {d["modId"]: d["versionRange"] for d in dependencies}
        check("architectury" not in deps, f"{path} 不应要求 Architectury API")
        check(deps["minecraft"] == f"[{mc}]", f"{path} 游戏版本")
        check(deps[platform] == f"[{props[platform + '_version']},)", f"{path} 加载器版本")
        if platform == "forge":
            check(data["clientSideOnly"], "Forge 客户端声明")
            check("pack.mcmeta" in jar.namelist(), "Forge 缺少资源包元数据")
            pack = json.loads(jar.read("pack.mcmeta"))["pack"]
            check(pack.get("pack_format") == 55 and pack.get("description"), "Forge 1.21.5 资源包声明")
            manifest = jar.read("META-INF/MANIFEST.MF").decode().splitlines()
            check(f"MixinConfigs: {MIXINS}" in manifest, "Forge Mixin 清单")
        else:
            check(data["mixins"] == [{"config": MIXINS}], "NeoForge Mixin 注册")
    check(mod["version"] == props["mod_version"] and license_id == "MIT", f"{path} 版本或许可")


def verify_client(platform, output):
    # 只统计指令，避免 javap -v 中常量池与实际调用重复计数。
    calls = [line for line in output.splitlines() if ": invoke" in line]

    def once(method):
        count = sum(method in line for line in calls)
        check(count == 1, f"{platform} 应调用一次 {method}，实际 {count} 次")

    once(f"{CLIENT}.initialize:(Ljava/nio/file/Path;Ljava/util/function/Predicate;Ljava/lang/Runnable;)V")
    once("java/lang/Runnable.run:()V")
    if platform == "fabric":
        check("ClientTickEvents.END_CLIENT_TICK:" in output, "Fabric 缺少客户端结束事件")
        once("net/fabricmc/fabric/api/event/Event.register:")
        check(f"{CLIENT}.onEndTick:(Lnet/minecraft/class_310;)V" in output, "Fabric 回调映射")
        lookup = "net/fabricmc/loader/api/FabricLoader.isModLoaded"
    else:
        loader = PLATFORMS[platform][2]
        if platform == "forge":
            bus = "net/minecraftforge/common/MinecraftForge.EVENT_BUS"
            event = "net/minecraftforge/event/TickEvent$ClientTickEvent$Post"
        else:
            bus = "net/neoforged/neoforge/common/NeoForge.EVENT_BUS"
            event = "net/neoforged/neoforge/client/event/ClientTickEvent$Post"
        check(f"{bus}:" in output and f"descriptor: (L{event};)V" in output,
              f"{platform} 客户端结束事件或总线错误")
        once("IEventBus.addListener:")
        once("net/minecraft/client/Minecraft.getInstance:()Lnet/minecraft/client/Minecraft;")
        once(f"{CLIENT}.onEndTick:(Lnet/minecraft/client/Minecraft;)V")
        lookup = f"{loader}fml/ModList.isLoaded"
    check(f"{lookup}:(Ljava/lang/String;)Z" in output, f"{platform} 未接入模组检测")


def filename_for(platform, props):
    for key in ("mod_version", "minecraft_version"):
        check(re.fullmatch(r"[0-9A-Za-z][0-9A-Za-z.+_-]*", props[key]), f"无效版本号 {key}")
    return f"ProfileHub-{props['mod_version']}+mc{props['minecraft_version']}-{platform}.jar"


def verify(platform, props, path):
    name, metadata, loader = PLATFORMS[platform]
    entry = f"org/profilehub/{platform}/ProfileHub{name}"
    filename = filename_for(platform, props)
    check(path.name == filename and path.is_file() and not path.is_symlink(), f"缺少或无效的成品 {path}")
    with ZipFile(path) as jar:
        files = jar.namelist()
        # 当前 Loom remapJar 将清单置于首项，Gradle 的未重映射 dev 包则以目录开头。
        check(files[:1] == ["META-INF/MANIFEST.MF"], f"{filename} 缺少发行包首项清单")
        check(jar.testzip() is None, f"{filename} CRC 校验失败")
        check(len(files) == len(set(files)), f"{filename} 含重复文件")
        check("architectury.common.json" not in files, "含公共模块元数据")
        check(not any(f.startswith("architectury_inject_") for f in files), "含随机命名的平台注入类")
        check([m for _, m, _ in PLATFORMS.values() if m in files] == [metadata], "平台元数据混用")
        verify_metadata(jar, platform, entry, props)
        check(jar.read("LICENSE") == (ROOT / "LICENSE").read_bytes(), "许可文件不一致")
        check(jar.read(ICON).startswith(b"\x89PNG\r\n\x1a\n"), "无效图标")
        mixin = json.loads(jar.read(MIXINS))
        check(mixin["client"] == ["TitleScreenMixin"] and not mixin.get("mixins"), "标题 Mixin 声明")
        check(mixin["package"] == "org.profilehub.mixin.client", "Mixin 包名")
        classes = {f[:-6]: jar.read(f) for f in files if f.endswith(".class")}
        missing = ({CLIENT, GUIDE, TITLE, entry} | CONFIG_CLASSES | SCREENS) - classes.keys()
        check(not missing, f"{filename} 缺少类 {sorted(missing)}")
        for cls, bytecode in classes.items():
            check(b"dev/architectury/" not in bytecode, f"{cls} 不应引用 Architectury API")
            if cls in CONFIG_CLASSES or cls == GUIDE:
                check(b"net/minecraft/" not in bytecode, f"{cls} 不应引用游戏类")
            for other, (_, _, prefix) in PLATFORMS.items():
                if other != platform:
                    check(not cls.startswith(f"org/profilehub/{other}/"), f"多余的平台类 {cls}")
                if other != platform or not cls.startswith(f"org/profilehub/{platform}/"):
                    check(prefix.encode() not in bytecode, f"{cls} 不应引用 {prefix}")

    # 同时查看私有注入方法和调用指令，避免只检查开发环境的映射。
    platform_classes = sorted(cls for cls in classes if cls.startswith(f"org/profilehub/{platform}/"))
    targets = (*platform_classes, CLIENT, TITLE, f"{GUI}/ProfileMenu", f"{GUI}/SubMenu", f"{GUI}/RestartConfirmScreen")
    if platform == "forge":
        check(b"net/minecraft/client/" not in classes[entry], "Forge 入口直接引用客户端游戏类")
    output = subprocess.check_output(
        ["javap", "-classpath", str(path), "-p", "-v", *(cls.replace("/", ".") for cls in targets)],
        text=True,
    )
    verify_client(platform, output)
    check(f"{GUIDE}.tick:" in output and f"{GUI}/InitScreen".encode() in classes[CLIENT], "公共首次引导未接入")
    if platform == "fabric":
        check("implements net.fabricmc.api.ClientModInitializer" in output, "Fabric 入口接口")
        title = "net/minecraft/class_442"
        methods = ("method_25426", "method_25394")
        gui = "net/minecraft/class_332"
        tooltip = "method_51438:(Lnet/minecraft/class_327;Lnet/minecraft/class_2561;II)V"
        outline = "method_49601:(IIIII)V"
        draw = "method_25303:(Lnet/minecraft/class_327;Ljava/lang/String;III)I"
        stop = "net/minecraft/class_310.method_1592:()V"
    else:
        annotation = loader.replace("/", ".") + "fml.common.Mod("
        check(annotation in output and 'value="profilehub"' in output, "缺少 @Mod 入口")
        if platform == "forge":
            check("net/minecraftforge/api/distmarker/Dist.isClient:()Z" in output, "Forge 客户端检查")
        else:
            check("dist=[Lnet/neoforged/api/distmarker/Dist;.CLIENT]" in output, "NeoForge 客户端限制")
        title = "net/minecraft/client/gui/screens/TitleScreen"
        methods = ("init", "render")
        gui = "net/minecraft/client/gui/GuiGraphics"
        tooltip = "renderTooltip:(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;II)V"
        outline = "renderOutline:(IIIII)V"
        draw = "drawString:(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)I"
        stop = "net/minecraft/client/Minecraft.stop:()V"
    check(f"value=[class L{title};]" in output, "标题界面映射不符")
    for method in methods:
        check(f'method=["{method}"]' in output, f"缺少注入 {method}")
    check(f"{GUI}/ProfileMenu".encode() in classes[TITLE], "标题界面没有接入配置菜单")
    for call in (tooltip, outline, draw):
        check(f"{gui}.{call}" in output, f"界面调用映射不符 {call}")
    check(f"REF_invokeVirtual {GUI}/SubMenu.applyAndExit:()V" in output, "确认按钮未接入应用并退出")
    # 只统计调用指令，退出必须在确认回调中的写入之后。
    callback = output.partition("void applyAndExit();")[2].split("LineNumberTable:", 1)[0]
    apply = "org/profilehub/file/ProfileFiles.apply:"
    check(0 <= callback.find(apply) < callback.find(stop), "未在确认写入后调用退出")
    for method in (apply, stop):
        check(sum(": invoke" in line and method in line for line in output.splitlines()) == 1,
              f"界面应只有一个调用点 {method}")
    return hashlib.sha256(path.read_bytes()).hexdigest()


def read_properties():
    return dict(
        line.split("=", 1)
        for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
        if "=" in line and not line.startswith("#")
    )


def build_paths(root, props):
    return {p: root / p / "build/libs" / filename_for(p, props) for p in PLATFORMS}


def checksums(paths, props):
    # 固定平台顺序、两个空格和 LF，兼容 sha256sum --strict --check。
    return "".join(f"{verify(p, props, paths[p])}  {paths[p].name}\n" for p in PLATFORMS)


def check_tests(directory):
    suites = [ElementTree.parse(f).getroot() for f in directory.glob("TEST-*.xml")]
    totals = {k: sum(int(s.attrib[k]) for s in suites) for k in ("tests", "failures", "errors", "skipped")}
    check(totals["tests"] > totals["skipped"] and not totals["failures"] and not totals["errors"],
          "没有成功执行的 JUnit 测试或存在失败")
    return totals


def stage(root, props):
    output = root / "build/delivery"
    check(not output.parent.is_symlink() and not output.is_symlink(), "交付目录不能是符号链接")
    if output.exists():
        shutil.rmtree(output)
    totals = check_tests(root / "common/build/test-results/test")
    output.parent.mkdir(exist_ok=True)
    # 仅复制预期文件。在副本上完成全部检查后，再一次性移入交付目录。
    with TemporaryDirectory(dir=output.parent) as tmp:
        paths = {}
        for platform, src in build_paths(root, props).items():
            check(src.is_file() and not src.is_symlink(), f"缺少或无效的成品 {src}")
            paths[platform] = Path(tmp) / src.name
            shutil.copyfile(src, paths[platform])
        sums = checksums(paths, props)
        (Path(tmp) / "SHA256SUMS").write_bytes(sums.encode())
        Path(tmp).rename(output)
    return sums, totals


def check_delivery(directory, props):
    paths = {p: directory / filename_for(p, props) for p in PLATFORMS}
    manifest = directory / "SHA256SUMS"
    expected = {*paths.values(), manifest}
    check(set(directory.iterdir()) == expected, "交付目录应仅包含三个成品和 SHA256SUMS")
    check(manifest.is_file() and not manifest.is_symlink(), "无效的 SHA256SUMS")
    sums = checksums(paths, props)
    check(manifest.read_bytes() == sums.encode(), "SHA256SUMS 内容或格式不符")
    return sums


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--stage", action="store_true", help="检查 JUnit 报告并重新生成 build/delivery")
    mode.add_argument("--check-dir", type=Path, help="复核解压到同一目录的成品和 SHA256SUMS")
    args = parser.parse_args()
    properties = read_properties()
    if args.stage:
        result, totals = stage(ROOT, properties)
        print("JUnit", totals)
    elif args.check_dir:
        result = check_delivery(args.check_dir, properties)
    else:
        result = checksums(build_paths(ROOT, properties), properties)
    print(result, end="")
