"""在新的临时目录生成只读菜单探针，独立于交付构建。"""
import argparse
import json
from pathlib import Path
from shutil import copyfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
COMMON = ROOT / "common/src"
# 故意只接受实际探测目标，避免产生无证据的版本组合。
TARGETS = {
    "1.21.1": dict(fabric="0.19.3", api="0.116.19+1.21.1", forge="52.1.22", neoforge="21.1.268", pack=34),
    "1.21.11": dict(fabric="0.19.3", api="0.141.7+1.21.11", forge="61.2.6", neoforge="21.11.48", pack=[75, 0]),
    "26.3": dict(fabric="0.20.1", api="0.170.0+26.3", forge="66.1.13", neoforge="26.3.0.119", pack=[97, 1]),
}
UI = {
    "26.3": ("GuiGraphicsExtractor", "gui.setScreen", "extractRenderState", "outline", "text"),
    "1.21.1": ("GuiGraphics", "setScreen", "render", "renderOutline", "drawString"),
    "1.21.11": ("GuiGraphics", "setScreen", "render", "renderOutline", "drawString"),
}


def prepare(out, game, loader, loom_forge=False):
    if loom_forge and (game, loader) != ("26.3", "forge"):
        raise ValueError("--loom-forge 仅用于 26.3 Forge")
    target = TARGETS[game]
    version = target[loader]
    api = target["api"] if loader == "fabric" else None
    out.mkdir(parents=True, exist_ok=False)
    java = out / "src/main/java/org/profilehub"
    probe = java / "probe"
    resources = out / "src/main/resources"
    for directory in [probe / "mixin", java / "parser", resources / "META-INF"]:
        directory.mkdir(parents=True)
    copyfile(ROOT / "LICENSE", resources / "LICENSE")
    copyfile(COMMON / "main/java/org/profilehub/parser/OptionsCategory.java",
             java / "parser/OptionsCategory.java")
    copyfile(COMMON / "test/resources/profile-1.0.json", resources / "profile-1.0.json")
    copyfile(HERE / "TitleProbe.java", probe / "mixin/TitleProbe.java")
    source = (HERE / "ProbeScreen.java.in").read_text(encoding="utf-8")
    for token, value in zip(["GRAPHICS", "SET_SCREEN", "RENDER", "BORDER", "TEXT"], UI[game], strict=True):
        source = source.replace(f"@{token}@", value)
    (probe / "ProbeScreen.java").write_text(source, encoding="utf-8")

    # Forge 66.1.13 随附的 Mixin 0.8.7 最高只认识 JAVA_21。实际字节码另验。
    mixins = dict(required=True, minVersion="0.8", package="org.profilehub.probe.mixin", compatibilityLevel="JAVA_21",
                  client=["TitleProbe"], injectors=dict(defaultRequire=1))
    (resources / "mv0.mixins.json").write_text(json.dumps(mixins))
    write_entry(probe, resources, game, loader, version, api)
    write_build(out, game, loader, version, api, loom_forge)


def write_entry(probe, resources, game, loader, version, api):
    if loader == "fabric":
        entry = """public final class Entry implements net.fabricmc.api.ClientModInitializer {
    public void onInitializeClient() { System.out.println("MV0 fabric"); }
}"""
        meta = {"schemaVersion": 1, "id": "mv0probe", "version": "2.0.0", "environment": "client",
                "entrypoints": {"client": ["org.profilehub.probe.Entry"]}, "mixins": ["mv0.mixins.json"],
                "depends": {"minecraft": game, "fabricloader": version, "fabric-api": api}}
        (resources / "fabric.mod.json").write_text(json.dumps(meta))
    else:
        forge = loader == "forge"
        mod = ('net.minecraftforge.fml.common.Mod("mv0probe")' if forge else
               'net.neoforged.fml.common.Mod(value="mv0probe", dist=net.neoforged.api.distmarker.Dist.CLIENT)')
        entry = f'''@{mod}
public final class Entry {{
    public Entry() {{ System.out.println("MV0 {loader}"); }}
}}'''
        filename = "mods.toml" if forge else "neoforge.mods.toml"
        extra = "clientSideOnly=true" if forge else '[[mixins]]\nconfig="mv0.mixins.json"'
        required = "mandatory=true" if forge else 'type="required"'
        toml = f'''modLoader="javafml"
loaderVersion="[{"0" if forge else "4"},)"
license="MIT"
{extra}
[[mods]]
modId="mv0probe"
version="2.0.0"
displayName="MV-0 Probe"
description="Read-only UI probe"
'''
        for key, num in ((loader, version), ("minecraft", game)):
            toml += f'''[[dependencies.mv0probe]]
modId="{key}"
{required}
versionRange="[{num}]"
ordering="NONE"
side="CLIENT"
'''
        (resources / "META-INF" / filename).write_text(toml)
        if forge:
            fmt = TARGETS[game]["pack"]
            data = dict(min_format=fmt, max_format=fmt) if isinstance(fmt, list) else dict(pack_format=fmt)
            (resources / "pack.mcmeta").write_text(json.dumps({"pack": {"description": "MV-0", **data}}))
    (probe / "Entry.java").write_text(f"package org.profilehub.probe;\n\n{entry}\n")


def write_build(out, game, loader, version, api, loom_forge):
    name = f"mv0-{game}-{loader}"
    fg = game == "26.3" and loader == "forge" and not loom_forge
    settings = "" if fg else (ROOT / "settings.gradle").read_text().split("rootProject.name")[0]
    (out / "settings.gradle").write_text(settings + f"rootProject.name = '{name}'\n")
    (out / "gradle.properties").write_text(
        f"game={game}\nloaderVersion={version}\napi={api}\nloom.platform={loader}\norg.gradle.jvmargs=-Xmx2G\n")
    if loom_forge:
        script = "loom-forge"
    elif fg:
        script = "forge"
    else:
        script = "modern" if game == "26.3" else "classic"
    copyfile(HERE / f"{script}.gradle", out / "build.gradle")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path)
    parser.add_argument("game", choices=UI)
    parser.add_argument("loader", choices=["fabric", "forge", "neoforge"])
    parser.add_argument("--loom-forge", action="store_true", help="26.3 Forge 对照组使用 Architectury Loom")
    prepare(**vars(parser.parse_args()))
