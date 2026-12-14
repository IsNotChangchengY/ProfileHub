"""用 Python 3.11+ 和 JDK 21 检查三个最终 JAR。先执行三端 build。"""

import hashlib
import json
from pathlib import Path
import subprocess
import tomllib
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
        license_id = mod["license"]
    else:
        data = tomllib.loads(raw)
        mod, = data["mods"]
        license_id = data["license"]
        check(mod["modId"] == "profilehub" and mod["logoFile"] == ICON, f"{path} ID 或图标")
        deps = {d["modId"]: d["versionRange"] for d in data["dependencies"]["profilehub"]}
        check(deps["minecraft"] == f"[{mc}]", f"{path} 游戏版本")
        check(deps[platform] == f"[{props[platform + '_version']},)", f"{path} 加载器版本")
        if platform == "forge":
            check(data["clientSideOnly"], "Forge 客户端声明")
            manifest = jar.read("META-INF/MANIFEST.MF").decode().splitlines()
            check(f"MixinConfigs: {MIXINS}" in manifest, "Forge Mixin 清单")
        else:
            check(data["mixins"] == [{"config": MIXINS}], "NeoForge Mixin 注册")
    check(mod["version"] == props["mod_version"] and license_id == "MIT", f"{path} 版本或许可")


def verify(platform, props):
    name, metadata, loader = PLATFORMS[platform]
    entry = f"org/profilehub/{platform}/ProfileHub{name}"
    filename = f"ProfileHub-{props['mod_version']}+mc{props['minecraft_version']}-{platform}.jar"
    path = ROOT / platform / "build/libs" / filename
    with ZipFile(path) as jar:
        files = jar.namelist()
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
            if cls in CONFIG_CLASSES or cls == GUIDE:
                check(b"net/minecraft/" not in bytecode, f"{cls} 不应引用游戏类")
            for other, (_, _, prefix) in PLATFORMS.items():
                if other != platform:
                    check(not cls.startswith(f"org/profilehub/{other}/"), f"多余的平台类 {cls}")
                if other != platform or not cls.startswith(f"org/profilehub/{platform}/"):
                    check(prefix.encode() not in bytecode, f"{cls} 不应引用 {prefix}")

    # 同时查看私有注入方法和调用指令，避免只检查开发环境的映射。
    targets = (entry, CLIENT, TITLE, f"{GUI}/ProfileMenu", f"{GUI}/SubMenu", f"{GUI}/RestartConfirmScreen")
    output = subprocess.check_output(
        ["javap", "-classpath", str(path), "-p", "-v", *(cls.replace("/", ".") for cls in targets)],
        text=True,
    )
    check(f"{CLIENT}.initialize:(Ljava/nio/file/Path;)V" in output, "入口未调用公共初始化")
    check(f"{GUIDE}.tick:" in output and f"{GUI}/InitScreen".encode() in classes[CLIENT], "公共首次引导未接入")
    if platform == "fabric":
        check("implements net.fabricmc.api.ClientModInitializer" in output, "Fabric 入口接口")
        check("ClientTickEvents.END_CLIENT_TICK:" in output
              and f"{CLIENT}.onEndTick:(Lnet/minecraft/class_310;)V" in output,
              "Fabric 客户端 tick 未连接公共引导")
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
    check(stop in output, "退出游戏调用映射不符")
    print(filename, hashlib.sha256(path.read_bytes()).hexdigest())


if __name__ == "__main__":
    properties = dict(
        line.split("=", 1)
        for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
        if "=" in line and not line.startswith("#")
    )
    for loader_id in PLATFORMS:
        verify(loader_id, properties)
