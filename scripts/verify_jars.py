"""用 Python 3.11+ 和 JDK 21 检查三个最终 JAR。先执行三端 build。"""

import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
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
PREVIEW_MODELS = {
    f"{GUI}/{name}" for name in (
        "PreviewSelection", "PreviewSelection$Counts", "PreviewSelection$Row", "PreviewText", "PreviewText$1",
    )
}
PREVIEW_CLASSES = PREVIEW_MODELS | {
    f"{GUI}/{name}" for name in (
        "ClientCapabilities", "ImportPreviewScreen", "PreviewList", "PreviewList$Entry",
        "PreviewTextScreen",
    )
}
CONFIRM = f"{GUI}/ImportConfirmScreen"
RESTORE_CONFIRM = f"{GUI}/RestoreConfirmScreen"
RESTORE = "org/profilehub/importer/ImportService.restore:"
SELECTIVE = "org/profilehub/importer/ImportService.apply:"
GAME_API = "org/profilehub/client/GameApi"
RECENT = {"1.21.8", "1.21.11"}
SCREENS = PREVIEW_CLASSES | {GAME_API, CONFIRM, CONFIRM + "$1", RESTORE_CONFIRM, RESTORE_CONFIRM + "$1"} | {
    f"{GUI}/{name}" for name in (
        "ListInput", "ListInput$Row", "TextInputScreen", "GraphicsCapabilities",
        "ScrollText", "ProfileScreen", "InitScreen", "ProfileMenu", "SubMenu", "SubMenu$Line",
        "DeleteConfirmScreen", "RestartConfirmScreen",
    )
}
CONFIG_CLASSES = {
    "org/profilehub/file/ProfileFiles",
    "org/profilehub/file/RootFileGenerator",
    "org/profilehub/parser/OptionsCategory",
    "org/profilehub/parser/OptionsParser",
    "org/profilehub/parser/OptionsParser$Result",
    *(f"org/profilehub/importer/{name}" for name in (
        "Comparison", "Comparison$FileError", "Comparison$Snapshot", "DiffStatus", "ImportEnvironment",
        "BackupManifest", "BackupManifest$Entry", "BackupManifest$History", "LastImport", "LastImport$Plan",
        "ImportFiles", "ImportPlan", "ImportService", "ModAdapter", "ProfileReader$Input",
        "ImportResult", "ImportResult$FileState", "ImportResult$Status", "ImportTransaction",
        "ImportTransaction$Change", "ImportTransaction$SourceCheck", "ImportTransaction$Validator",
        "OptionDiff", "OptionDiff$Risk", "ProfileComparator", "ProfileReader",
        "ProfileReader$Field", "ProfileReader$ModTarget", "ProfileReader$Section",
        "ProfileReader$Target", "ProfileValidator", "ProfileValidator$Value", "SkipReason",
    )),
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
            formats = {"1.21.1": 34, "1.21.4": 46, "1.21.5": 55, "1.21.8": 64}
            if mc == "1.21.11":
                expected = {"min_format": [75, 0], "max_format": [75, 0]}
            else:
                expected = {"pack_format": formats[mc]}
            check(pack == {"description": "ProfileHub", **expected}, f"Forge {mc} 资源包声明")
            manifest = jar.read("META-INF/MANIFEST.MF").decode().splitlines()
            check(f"MixinConfigs: {MIXINS}" in manifest, "Forge Mixin 清单")
        else:
            check(data["mixins"] == [{"config": MIXINS}], "NeoForge Mixin 注册")
    check(mod["version"] == props["mod_version"] and license_id == "MIT", f"{path} 版本或许可")


def verify_client(platform, output, recent=False):
    # 只统计指令，避免 javap -v 中常量池与实际调用重复计数。
    calls = [line for line in output.splitlines() if ": invoke" in line]

    def once(method):
        count = sum(method in line for line in calls)
        check(count == 1, f"{platform} 应调用一次 {method}，实际 {count} 次")

    once(f"{CLIENT}.initialize:(Ljava/nio/file/Path;Ljava/lang/String;Ljava/util/function/Predicate;Ljava/util/function/Function;Ljava/lang/Runnable;)V")
    once("java/lang/Runnable.run:()V")
    if platform == "fabric":
        once("net/fabricmc/loader/api/FabricLoader.getModContainer:")
        once("net/fabricmc/loader/api/Version.getFriendlyString:")
    elif platform == "neoforge":
        once("net/neoforged/fml/ModList.getModContainerById:")
        once("getVersion:()Lorg/apache/maven/artifact/versioning/ArtifactVersion;")
    if platform == "fabric":
        check("ClientTickEvents.END_CLIENT_TICK:" in output, "Fabric 缺少客户端结束事件")
        once("net/fabricmc/fabric/api/event/Event.register:")
        check(f"{CLIENT}.onEndTick:(Lnet/minecraft/class_310;)V" in output, "Fabric 回调映射")
        lookup = "net/fabricmc/loader/api/FabricLoader.isModLoaded"
    else:
        loader = PLATFORMS[platform][2]
        if platform == "forge":
            event = "net/minecraftforge/event/TickEvent$ClientTickEvent$Post"
            bus = event + ".BUS" if recent else "net/minecraftforge/common/MinecraftForge.EVENT_BUS"
        else:
            bus = "net/neoforged/neoforge/common/NeoForge.EVENT_BUS"
            event = "net/neoforged/neoforge/client/event/ClientTickEvent$Post"
        check(f"{bus}:" in output and f"descriptor: (L{event};)V" in output,
              f"{platform} 客户端结束事件或总线错误")
        once("net/minecraftforge/eventbus/api/bus/EventBus.addListener:"
             if recent and platform == "forge" else "IEventBus.addListener:")
        once("net/minecraft/client/Minecraft.getInstance:()Lnet/minecraft/client/Minecraft;")
        once(f"{CLIENT}.onEndTick:(Lnet/minecraft/client/Minecraft;)V")
        lookup = f"{loader}fml/ModList.isLoaded"
    check(f"{lookup}:(Ljava/lang/String;)Z" in output, f"{platform} 未接入模组检测")


def filename_for(platform, props):
    for key in ("mod_version", "minecraft_version"):
        check(re.fullmatch(r"[0-9A-Za-z][0-9A-Za-z.+_-]*", props[key]), f"无效版本号 {key}")
    return f"ProfileHub-{props['mod_version']}+mc{props['minecraft_version']}-{platform}.jar"


def check_contents(files, platform, metadata, entry, *, screens=SCREENS, extra_files=()):
    classes = {CLIENT, GUIDE, TITLE, entry} | CONFIG_CLASSES | screens
    allowed = {"META-INF/MANIFEST.MF", "LICENSE", ICON, MIXINS, metadata}
    if platform == "forge":
        classes.add(entry + "$Client")
        allowed.add("pack.mcmeta")
    allowed.update(extra_files)
    allowed.update(cls + ".class" for cls in classes)
    # 只允许上述文件及其父目录，避免把日志、嵌套 JAR 或测试类一起交付。
    directories = {str(d) + "/" for f in allowed for d in PurePosixPath(f).parents if d.parts}
    extra = set(files) - allowed - directories
    check(not extra, f"{platform} 含未授权的归档条目 {sorted(extra)}")
    missing = allowed - set(files)
    check(not missing, f"{platform} 缺少归档条目 {sorted(missing)}")
    return classes


def inspect_classes(path, classes):
    # 一次解析全部类，按内部类名核对路径。只把相关类交给后续调用点计数。
    names = sorted(classes)
    result = subprocess.run(
        ["javap", "-classpath", str(path), "-p", "-v", *(n.replace("/", ".") for n in names)],
        capture_output=True, text=True,
    )
    # javap 批量解析时，中间某一项失败仍可能返回 0。
    blocks = re.split(r"(?m)^Classfile ", result.stdout)[1:]
    check(result.returncode == 0 and len(blocks) == len(names) and not re.search(r"(?m)^Error:", result.stdout),
          f"{path.name} 类解析失败：{result.stderr.strip() or '输出不完整'}")
    for name, block in zip(names, blocks):
        identity = re.search(r"(?m)^\s*this_class:\s+#[0-9]+\s+// (\S+)", block)
        check(identity and identity[1] == name, f"类名与路径不符：{name}")
    return dict(zip(names, blocks))


def verify_preview(inspected):
    preview = f"{GUI}/ImportPreviewScreen"
    check(preview in inspected[f"{GUI}/ProfileMenu"], "配置列表未接入智能预览")
    check("org/profilehub/file/ProfileFiles.compare:" in inspected[preview], "预览未接入只读比较器")
    # 预览可以打开确认页，不能直接写入、退出或绑定到旧版全量加载。
    for cls in PREVIEW_CLASSES:
        for forbidden in (SELECTIVE, RESTORE, "ImportTransaction.run:", "ImportTransaction.undo:", "OptionsParser.applyToOptions:",
                          "Minecraft.stop:", "class_310.method_1592:", "ProfileFiles.apply:", "ProfileFiles.save:", "ProfileFiles.delete:",
                          f"{GUI}/SubMenu", f"{GUI}/RestartConfirmScreen"):
            check(forbidden not in inspected[cls], f"{cls} 预览不得接入写入或全量加载 {forbidden}")


def verify_confirmation(inspected, stop, *, screens=SCREENS):
    preview = inspected[f"{GUI}/ImportPreviewScreen"]
    check(CONFIRM in preview and "PreviewSelection.selectedItems:" in preview, "未将勾选清单交给独立确认页")
    menu = inspected[f"{GUI}/ProfileMenu"]
    check(RESTORE_CONFIRM in menu and "ProfileFiles.lastImport:" in menu, "配置列表缺少导入结果或撤销入口")
    for cls in screens:
        if cls != CONFIRM:
            check(SELECTIVE not in inspected[cls], f"{cls} 不能绕过确认页写入")
        if cls != RESTORE_CONFIRM:
            check(RESTORE not in inspected[cls], f"{cls} 不能绕过确认页撤销")
        if cls not in (CONFIRM, RESTORE_CONFIRM, f"{GUI}/SubMenu"):
            check(stop not in inspected[cls], f"{cls} 不能直接退出")
        for call in ("ImportTransaction.run:", "ImportTransaction.undo:", "LastImport$Plan.execute:"):
            check(call not in inspected[cls], f"{cls} 不能直接执行文件事务")

    verify_exit(inspected[CONFIRM], CONFIRM, "applyAndExit", "ClientCapabilities.capture:", SELECTIVE, stop)
    check("ClientCapabilities.capture:" in inspected[RESTORE_CONFIRM], "撤销前必须重新核对模组环境")
    verify_exit(inspected[RESTORE_CONFIRM], RESTORE_CONFIRM, "restoreAndExit", "LastImport.plan:", RESTORE, stop)


def verify_exit(confirm, cls, callback, preparation, operation, stop):
    check(f"REF_invokeVirtual {cls}.{callback}:()V" in confirm, f"{cls} 未绑定确认按钮")
    for forbidden in ("ProfileFiles.apply:", "OptionsParser.applyToOptions:", "ProfileFiles.save:",
                      "ProfileFiles.delete:", f"{GUI}/SubMenu", f"{GUI}/RestartConfirmScreen"):
        check(forbidden not in confirm, f"确认页不得接入其他写入或全量加载 {forbidden}")
    # 匹配实际指令。successful() 的失败分支必须跳过唯一的 stop()。
    body = confirm.partition(f"void {callback}();")[2].split("LineNumberTable:", 1)[0]
    calls = [line for line in confirm.splitlines() if ": invoke" in line]
    for method in (operation, stop):
        check(sum(method in line for line in calls) == 1, f"确认页应只有一个调用点 {method}")
    guard = re.search(r"ImportResult\.successful:\(\)Z\s+\d+:\s+ifeq\s+(\d+)", body)
    exit_call = re.search(r"(\d+):\s+invokevirtual[^\n]*" + re.escape(stop), body)
    check(0 <= body.find("ClientCapabilities.capture:") < body.find(operation), f"{cls} 必须在操作前重新采集环境")
    check(guard and exit_call and 0 <= body.find(preparation) < body.find(operation) < guard.start() < exit_call.start()
          and int(guard[1]) > int(exit_call[1]), f"{cls} 必须核对计划且仅在写入成功后退出")


def verify_private_gson(jar):
    # 锁定 Shadow 9.4.3 重定位并经 Loom 处理的 Gson 2.11.0。顺序、压缩和时间戳不影响结果。
    names = sorted(n for n in jar.namelist() if n.startswith("org/profilehub/internal/gson/") and n.endswith(".class"))
    digest = hashlib.sha256()
    for name in names:
        digest.update(name.encode() + b"\0" + hashlib.sha256(jar.read(name)).digest())
    check(digest.hexdigest() == "1ebe0b21dbbcba8c496c0c9f2ce845e56a5e27d14a66d4fbea70615b395ccd6c",
          "私有 Gson 缺失、被修改或包含额外类")
    for name in ("LICENSE", "NOTICE"):
        entry = name + "-Gson"
        check(jar.read(entry) == (ROOT / "versions/early/gson" / name).read_bytes(), f"{entry} 不一致")
        names.append(entry)
    return names


def verify(platform, props, path, *, private_gson=False):
    name, metadata, loader = PLATFORMS[platform]
    entry = f"org/profilehub/{platform}/ProfileHub{name}"
    filename = filename_for(platform, props)
    check(path.name == filename and path.is_file() and not path.is_symlink(), f"缺少或无效的成品 {path}")
    with ZipFile(path) as jar:
        files = jar.namelist()
        check(jar.testzip() is None, f"{filename} CRC 校验失败")
        check(len(files) == len(set(files)), f"{filename} 含重复文件")
        check("architectury.common.json" not in files, "含公共模块元数据")
        check(not any(f.startswith("architectury_inject_") for f in files), "含随机命名的平台注入类")
        check([m for _, m, _ in PLATFORMS.values() if m in files] == [metadata], "平台元数据混用")
        extras = verify_private_gson(jar) if private_gson else ()
        expected = check_contents(files, platform, metadata, entry, extra_files=extras)
        verify_metadata(jar, platform, entry, props)
        check(jar.read("LICENSE") == (ROOT / "LICENSE").read_bytes(), "许可文件不一致")
        check(jar.read(ICON).startswith(b"\x89PNG\r\n\x1a\n"), "无效图标")
        mixin = json.loads(jar.read(MIXINS))
        check(mixin["client"] == ["TitleScreenMixin"] and not mixin.get("mixins"), "标题 Mixin 声明")
        check(mixin["package"] == "org.profilehub.mixin.client", "Mixin 包名")
        classes = {cls: jar.read(cls + ".class") for cls in expected}
        for cls, bytecode in classes.items():
            check(bytecode.startswith(b"\xca\xfe\xba\xbe\x00\x00\x00\x41"), f"{cls} 不是 Java 21 类文件")
            if private_gson:
                check(b"com/google/gson" not in bytecode and b"com.google.gson" not in bytecode,
                      f"{cls} 仍引用宿主 Gson")
            check(b"dev/architectury/" not in bytecode, f"{cls} 不应引用 Architectury API")
            if cls in CONFIG_CLASSES or cls in PREVIEW_MODELS or cls == GUIDE:
                check(b"net/minecraft/" not in bytecode, f"{cls} 不应引用游戏类")
            for other, (_, _, prefix) in PLATFORMS.items():
                if other != platform:
                    check(not cls.startswith(f"org/profilehub/{other}/"), f"多余的平台类 {cls}")
                if other != platform or not cls.startswith(f"org/profilehub/{platform}/"):
                    check(prefix.encode() not in bytecode, f"{cls} 不应引用 {prefix}")

    # 同时查看私有注入方法和调用指令，避免只检查开发环境的映射。
    platform_classes = sorted(cls for cls in classes if cls.startswith(f"org/profilehub/{platform}/"))
    targets = (*platform_classes, CLIENT, TITLE, GAME_API, f"{GUI}/ProfileMenu", f"{GUI}/SubMenu", f"{GUI}/RestartConfirmScreen")
    if platform == "forge":
        check(b"net/minecraft/client/" not in classes[entry], "Forge 入口直接引用客户端游戏类")
    inspected = inspect_classes(path, classes)
    verify_preview(inspected)
    capabilities = inspected[f"{GUI}/ClientCapabilities"]
    for call in (f"{CLIENT}.isModLoaded:", f"{CLIENT}.modVersion:", "java/lang/Runtime.availableProcessors:"):
        check(call in capabilities, f"缺少模组环境检查 {call}")
    # 锁定的 TinyRemapper 会为这些公共类补全方法参数表。Forge 两端的
    # 开发包与成品使用相同的游戏类名，不能靠映射名称或 ZIP 顺序区分。
    for cls in (GUIDE, CLIENT, TITLE):
        check("    MethodParameters:" in inspected[cls], f"{cls} 缺少 remapJar 方法参数表")
    output = "\n".join(inspected[cls] for cls in targets)
    recent = props["minecraft_version"] in RECENT
    verify_client(platform, output, recent)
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
    if recent:
        events = props["minecraft_version"] == "1.21.11"
        if platform == "fabric" and events:
            outline = "method_73198:(IIIII)V"
        if events:
            key = "net/minecraft/class_11908" if platform == "fabric" else "net/minecraft/client/input/KeyEvent"
            mouse = "net/minecraft/class_11909" if platform == "fabric" else "net/minecraft/client/input/MouseButtonEvent"
            key_type, mouse_type = f"(L{key};)Z", f"(L{mouse};Z)Z"
        else:
            key_type, mouse_type = "(III)Z", "(DDI)Z"
        for cls in ("ListInput", "TextInputScreen"):
            check(f"descriptor: {key_type}" in inspected[f"{GUI}/{cls}"], f"{cls} 键盘输入映射不符")
        check(f"descriptor: {mouse_type}" in inspected[f"{GUI}/ListInput"], "列表鼠标输入映射不符")
        row = "IIZF" if events else "IIIIIIIZF"
        check(f"descriptor: (L{gui};{row})V" in inspected[f"{GUI}/ListInput$Row"], "列表行绘制映射不符")
        draw = draw.removesuffix("I") + "V"
        tooltip = tooltip.replace("renderTooltip:", "setTooltipForNextFrame:")
        for cls in (TITLE, CLIENT, f"{GUI}/ClientCapabilities", f"{GUI}/ProfileMenu"):
            method = "tooltip" if cls == TITLE else "version"
            check(f"{GAME_API}.{method}:" in inspected[cls], f"{cls} 未接入目标接口 {method}")
        check(f"{gui}.{draw}" in inspected[f"{GUI}/PreviewList$Entry"], "非空预览文字映射不符")
        centered = ("method_35719:(Lnet/minecraft/class_327;Lnet/minecraft/class_5481;III)V"
                    if platform == "fabric" else
                    "drawCenteredString:(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V")
        check(f"{gui}.{centered}" in inspected[f"{GUI}/PreviewTextScreen"], "非空详情文字映射不符")
        check(f"{gui}.{outline}" in inspected[f"{GUI}/ProfileMenu"], "配置列表边框映射不符")
    verify_confirmation(inspected, stop)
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


def release_version(root, tag):
    check(re.fullmatch(r"v[0-9]+\.[0-9]+\.[0-9]+", tag), "发布标签必须为 vX.Y.Z")
    notes = root / ".github/release-notes" / f"{tag}.md"
    check(notes.is_file() and not notes.is_symlink() and notes.read_text(encoding="utf-8").strip(),
          f"缺少有效发布说明 {notes}")
    return tag[1:]


def read_properties(tag=None):
    props = dict(
        line.split("=", 1)
        for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
        if "=" in line and not line.startswith("#")
    )
    if tag is not None:
        props["mod_version"] = release_version(ROOT, tag)
    return props


def build_paths(root, props):
    return {p: root / p / "build/libs" / filename_for(p, props) for p in PLATFORMS}


def checksums(paths, props, verifier=verify):
    # 固定平台顺序、两个空格和 LF，兼容 sha256sum --strict --check。
    return "".join(f"{verifier(p, props, paths[p])}  {paths[p].name}\n" for p in PLATFORMS)


def check_tests(directory):
    suites = [ElementTree.parse(f).getroot() for f in directory.glob("TEST-*.xml")]
    totals = {k: sum(int(s.attrib[k]) for s in suites) for k in ("tests", "failures", "errors", "skipped")}
    check(totals["tests"] > totals["skipped"] and not totals["failures"] and not totals["errors"],
          "没有成功执行的 JUnit 测试或存在失败")
    return totals


def stage(root, props, *, jars_only=False, verifier=verify, reports=None):
    output = root / "build/delivery"
    check(not output.parent.is_symlink() and not output.is_symlink(), "交付目录不能是符号链接")
    if output.exists():
        shutil.rmtree(output)
    totals = reports(root) if reports else check_tests(root / "common/build/test-results/test")
    output.parent.mkdir(exist_ok=True)
    # 仅复制预期文件。在副本上完成全部检查后，再一次性移入交付目录。
    with TemporaryDirectory(dir=output.parent) as tmp:
        paths = {}
        for platform, src in build_paths(root, props).items():
            check(src.is_file() and not src.is_symlink(), f"缺少或无效的成品 {src}")
            paths[platform] = Path(tmp) / src.name
            shutil.copyfile(src, paths[platform])
        if jars_only:
            for platform, path in paths.items():
                verify(platform, props, path)
            result = "".join(f"{path.name}\n" for path in paths.values())
        else:
            result = checksums(paths, props, verifier)
            (Path(tmp) / "SHA256SUMS").write_bytes(result.encode())
        Path(tmp).rename(output)
    return result, totals


def check_delivery(directory, props, verifier=verify):
    paths = {p: directory / filename_for(p, props) for p in PLATFORMS}
    manifest = directory / "SHA256SUMS"
    expected = {*paths.values(), manifest}
    check(set(directory.iterdir()) == expected, "交付目录应仅包含三个成品和 SHA256SUMS")
    check(manifest.is_file() and not manifest.is_symlink(), "无效的 SHA256SUMS")
    sums = checksums(paths, props, verifier)
    check(manifest.read_bytes() == sums.encode(), "SHA256SUMS 内容或格式不符")
    return sums


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--stage", action="store_true", help="检查 JUnit 报告并重新生成 build/delivery")
    mode.add_argument("--release-version", metavar="TAG", help="检查版本标签和说明，输出 Gradle 构建版本")
    mode.add_argument("--stage-release", metavar="TAG", help="按标签校验版本，只整理三个 JAR")
    mode.add_argument("--check-dir", type=Path, help="复核解压到同一目录的成品和 SHA256SUMS")
    args = parser.parse_args()
    if args.release_version is not None:
        print(release_version(ROOT, args.release_version))
        parser.exit()
    properties = read_properties(args.stage_release)
    if args.stage or args.stage_release:
        result, totals = stage(ROOT, properties, jars_only=args.stage_release is not None)
        print("JUnit", totals)
    elif args.check_dir:
        result = check_delivery(args.check_dir, properties)
    else:
        result = checksums(build_paths(ROOT, properties), properties)
    print(result, end="")
