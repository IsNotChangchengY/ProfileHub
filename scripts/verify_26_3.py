"""使用 JDK 25 检查独立的 26.3 试验包。没有标签或发布入口。"""

import argparse
import hashlib
import json
from pathlib import Path
import tomllib
from zipfile import ZipFile

import verify_jars as jars
from verify_jars import CLIENT, CONFIG_CLASSES, GUI, GUIDE, ICON, MIXINS, PLATFORMS, ROOT, TITLE, check

PROJECT = ROOT / "versions/26.3"
DELETE_CONFIRM = f"{GUI}/DeleteConfirmScreen"
SCREENS = jars.PREVIEW_CLASSES | {
    jars.CONFIRM, jars.CONFIRM + "$1", jars.RESTORE_CONFIRM, jars.RESTORE_CONFIRM + "$1", DELETE_CONFIRM,
    f"{GUI}/InitScreen", f"{GUI}/ProfileMenu", f"{GUI}/ProfileScreen",
}


def properties():
    props = dict(line.split("=", 1) for line in (PROJECT / "gradle.properties").read_text(encoding="utf-8").splitlines()
                 if "=" in line and not line.startswith("#"))
    check(props["minecraft_version"] == "26.3", "此检查仅用于 26.3")
    props["mod_version"] = jars.read_properties()["mod_version"]
    return props


def check_metadata(jar, platform, entry, props):
    path = PLATFORMS[platform][1]
    raw = jar.read(path).decode()
    check("${" not in raw, f"{path} 中有未展开的变量")
    if platform == "fabric":
        mod = json.loads(raw)
        check(mod["id"] == "profilehub" and mod["environment"] == "client", "Fabric 客户端声明")
        check(mod["entrypoints"] == {"client": [entry.replace("/", ".")]}, "Fabric 入口")
        check(mod["mixins"] == [MIXINS] and mod["icon"] == ICON, "Fabric Mixin 或图标")
        check(mod["depends"] == {"minecraft": "26.3", "java": ">=25",
                                 "fabricloader": props["fabric_loader_version"],
                                 "fabric-api": props["fabric_api_version"]}, "Fabric 依赖")
        license_id = mod["license"]
    else:
        data = tomllib.loads(raw)
        mod, = data["mods"]
        license_id = data["license"]
        check(mod["modId"] == "profilehub" and mod["logoFile"] == ICON, f"{path} ID 或图标")
        forge = platform == "forge"
        check(data["modLoader"] == "javafml" and data["loaderVersion"] == ("[0,)" if forge else "[4,)"),
              f"{path} FML 声明")
        required = {"mandatory": True} if forge else {"type": "required"}
        deps = [{"modId": name, "versionRange": f"[{props[name + '_version']}]",
                 "ordering": "NONE", "side": "CLIENT", **required} for name in (platform, "minecraft")]
        check(data["dependencies"] == {"profilehub": deps}, f"{path} 依赖或客户端边界")
        if forge:
            check(data["clientSideOnly"] is True, "Forge 客户端声明")
            pack = json.loads(jar.read("pack.mcmeta"))
            check(pack == {"pack": {"description": "ProfileHub", "min_format": [97, 1],
                                    "max_format": [97, 1]}}, "Forge 客户端资源应为 97.1")
        else:
            check(data["mixins"] == [{"config": MIXINS}], "NeoForge Mixin 注册")
    check(mod["version"] == props["mod_version"] and license_id == "MIT", f"{path} 版本或许可")
    manifest = jar.read("META-INF/MANIFEST.MF").decode().splitlines()
    for key, value in (("Fabric-Mapping-Namespace", "official"), ("Fabric-Minecraft-Version", "26.3"),
                       ("Fabric-Loom-Version", props["architectury_loom_version"]), ("Fabric-Gradle-Version", "9.7.1")):
        check([s for s in manifest if s.startswith(key + ":")] == [f"{key}: {value}"], f"{key} 声明")
    configs = [s for s in manifest if s.startswith("MixinConfigs:")]
    check(configs == ([f"MixinConfigs: {MIXINS}"] if platform == "forge" else []), "清单 Mixin 注册")
    check(json.loads(jar.read(MIXINS)) == {
        "required": True, "minVersion": "0.8", "package": "org.profilehub.mixin.client",
        "compatibilityLevel": "JAVA_21", "client": ["TitleScreenMixin"],
        "injectors": {"defaultRequire": 1}, "overwrites": {"requireAnnotations": True},
    }, "标题 Mixin 声明")


def check_client(platform, entry, inspected):
    title = inspected[TITLE]
    check("value=[class Lnet/minecraft/client/gui/screens/TitleScreen;]" in title
          and 'method=["init"]' in title and 'value="TAIL"' in title
          and f"{GUI}/ProfileMenu" in title, "未从标题初始化进入试验菜单")
    menu = inspected[f"{GUI}/ProfileMenu"]
    for call in ("GuiGraphicsExtractor.outline:", "ProfileFiles.save:", "ProfileFiles.pendingImport:",
                 "ClientCapabilities.capture:", "ProfileFiles.lastImport:"):
        check(call in menu, f"菜单缺少 {call}")
    for cls, calls in {
        "PreviewTextScreen": ("net/minecraft/client/input/KeyEvent.key:", "FittingMultiLineTextWidget.setScrollAmount:",
                              "GuiGraphicsExtractor.centeredText:"),
        "PreviewList": ("net/minecraft/client/input/KeyEvent.key:", "net/minecraft/client/input/MouseButtonEvent.button:",
                        "getEntryAtPosition:"),
        "PreviewList$Entry": ("GuiGraphicsExtractor.text:", "GuiGraphicsExtractor.centeredText:",
                              "Checkbox.extractRenderState:", "Button.extractRenderState:"),
        "ClientCapabilities": ("Options.graphicsPreset:", "Options.renderDistance:", "Options.simulationDistance:"),
    }.items():
        for call in calls:
            check(call in inspected[f"{GUI}/{cls}"], f"{cls} 缺少 {call}")
    check("WorldVersion.name:" in inspected[f"{GUI}/ClientCapabilities"], "目标版本必须来自游戏")
    check(f"{GUIDE}.tick:" in inspected[CLIENT] and "gui/Gui.overlay:" in inspected[CLIENT], "首次引导未接入")
    jars.verify_preview(inspected)
    preview = inspected[f"{GUI}/ImportPreviewScreen"]
    check("ClientCapabilities.capture:" in preview, "预览必须采集当前能力")
    check(f'{DELETE_CONFIRM}."<init>":(L{GUI}/ImportPreviewScreen;Ljava/lang/String;Ljava/lang/String;)V' in preview
          and "Comparison.sourceHash:" in preview, "删除确认必须来自预览快照")
    delete = inspected[DELETE_CONFIRM]
    check(f"REF_invokeVirtual {DELETE_CONFIRM}.delete:()V" in delete, "未绑定删除确认按钮")
    body = delete.partition("void delete();")[2].split("LineNumberTable:", 1)[0]
    operation = "ProfileFiles.delete:(Ljava/lang/String;Ljava/lang/String;)V"
    check("ProfileFiles.compare:" not in delete and 0 <= body.find("Field sourceHash:") < body.find(operation)
          and sum(": invoke" in line and operation in line for line in delete.splitlines()) == 1,
          "必须用预览时的摘要确认删除，禁止自动重试")
    client_classes = inspected.keys() - CONFIG_CLASSES
    jars.verify_confirmation(inspected, "net/minecraft/client/Minecraft.stop:()V", screens=client_classes)
    for cls in client_classes:
        block = inspected[cls]
        for forbidden in ("ProfileFiles.apply:", "ProfileFiles.sourceHash:", "ImportService.sourceHash:", "ImportTransaction.",
                          "OptionsParser.applyToOptions:", "LastImport$Plan.execute:"):
            check(forbidden not in block, f"试验界面不能调用 {forbidden}")
        if cls != DELETE_CONFIRM:
            check("ProfileFiles.delete:" not in block, "仅允许在删除确认页删除配置")
        if cls not in (jars.CONFIRM, jars.RESTORE_CONFIRM):
            check("Minecraft.stop:" not in block, "仅允许确认成功后退出")
        if cls != f"{GUI}/ProfileMenu":
            check("ProfileFiles.save:" not in block, "仅允许在菜单明确保存")

    code = inspected[entry]
    if platform == "fabric":
        check("implements net.fabricmc.api.ClientModInitializer" in code, "Fabric 客户端入口")
        required = ["ClientTickEvents.END_CLIENT_TICK:", "api/event/Event.register:",
                    "FabricLoader.isModLoaded:", "FabricLoader.getModContainer:"]
    else:
        annotation = PLATFORMS[platform][2].replace("/", ".") + "fml.common.Mod("
        check(annotation in code and 'value="profilehub"' in code, "缺少 @Mod 入口")
        required = ["ModList.isLoaded:", "ModList.getModContainerById:", "EventBus.addListener:", "getVersion:"]
        if platform == "forge":
            check("net/minecraft/client/" not in code and "Dist.isClient:()Z" in code, "Forge 客户端边界")
            code += inspected[entry + "$Client"]
            required.append("TickEvent$ClientTickEvent$Post.BUS:")
        else:
            required.extend(["dist=[Lnet/neoforged/api/distmarker/Dist;.CLIENT]",
                             "NeoForge.EVENT_BUS:", "client/event/ClientTickEvent$Post;"])
    for call in [*required, f"{CLIENT}.initialize:", f"{CLIENT}.onEndTick:(Lnet/minecraft/client/Minecraft;)V"]:
        check(call in code, f"{platform} 入口缺少 {call}")


def verify(platform, props, path):
    name, metadata, _ = PLATFORMS[platform]
    entry = f"org/profilehub/{platform}/ProfileHub{name}"
    check(path.name == jars.filename_for(platform, props) and path.is_file() and not path.is_symlink(),
          f"缺少或无效的试验包 {path}")
    with ZipFile(path) as jar:
        files = jar.namelist()
        check(jar.testzip() is None and len(files) == len(set(files)), "CRC 失败或条目重复")
        classes = jars.check_contents(files, platform, metadata, entry, screens=SCREENS)
        check_metadata(jar, platform, entry, props)
        check(jar.read("LICENSE") == (ROOT / "LICENSE").read_bytes(), "许可文件不一致")
        check(jar.read(ICON) == (ROOT / "common/src/main/resources" / ICON).read_bytes(), "图标不一致")
        for cls in classes:
            data = jar.read(cls + ".class")
            major = 65 if cls in CONFIG_CLASSES else 69
            check(data[:8] == b"\xca\xfe\xba\xbe\0\0\0" + bytes([major]), f"{cls} 字节码版本应为 {major}")
            check(b"dev/architectury/" not in data and b"net/minecraft/class_" not in data, f"{cls} 非官方映射或依赖")
            if cls in CONFIG_CLASSES or cls in jars.PREVIEW_MODELS or cls == GUIDE:
                check(b"net/minecraft/" not in data, f"{cls} 不应引用游戏类")
            for other, (_, _, prefix) in PLATFORMS.items():
                if other != platform or cls not in {entry, entry + "$Client"}:
                    check(prefix.encode() not in data, f"{cls} 不应引用 {prefix}")
    check_client(platform, entry, jars.inspect_classes(path, classes))
    return hashlib.sha256(path.read_bytes()).hexdigest()


def core_report(project):
    totals = jars.check_tests(project.parents[1] / "core/build/jdk25/test-results/test")
    check(totals["tests"] >= 268 and not totals["skipped"], "JDK 25 核心测试不完整")
    return totals


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument("--stage", action="store_true", help="验证核心报告并整理 26.3 三端试验包")
    modes.add_argument("--check-dir", type=Path, help="复核 26.3 的三端试验包和 SHA256SUMS")
    modes.add_argument("--loader", choices=PLATFORMS, help="只检查一个加载器，不改暂存目录")
    args = parser.parse_args()
    props = properties()
    if args.stage:
        result, totals = jars.stage(PROJECT, props, verifier=verify, reports=core_report)
        print("JUnit", totals)
    elif args.check_dir:
        result = jars.check_delivery(args.check_dir, props, verify)
    elif args.loader:
        jar = jars.build_paths(PROJECT, props)[args.loader]
        result = f"{verify(args.loader, props, jar)}  {jar.name}\n"
    else:
        result = jars.checksums(jars.build_paths(PROJECT, props), props, verify)
    print(result, end="")
