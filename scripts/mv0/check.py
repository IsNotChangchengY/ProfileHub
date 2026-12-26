"""检查此次实验的探针归档。成品必须另走 scripts/verify_jars.py。"""
import argparse
from hashlib import sha256
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from prepare import TARGETS, prepare

CLASSES = {
    "org/profilehub/parser/OptionsCategory.class",
    "org/profilehub/probe/Entry.class",
    "org/profilehub/probe/ProbeScreen.class",
    "org/profilehub/probe/mixin/TitleProbe.class",
}
MANIFEST = "META-INF/MANIFEST.MF"


def check(jar, game, loader):
    major = 69 if game == "26.3" else 65
    with TemporaryDirectory() as temp, ZipFile(jar) as archive:
        project = Path(temp) / "probe"
        prepare(project, game, loader)
        base = project / "src/main/resources"
        resources = {p.relative_to(base).as_posix(): p for p in base.rglob("*") if p.is_file()}
        names = [item.filename for item in archive.infolist() if not item.is_dir()]
        expected = CLASSES | resources.keys() | {MANIFEST}
        if set(names) != expected or len(names) != len(expected):
            raise ValueError(f"条目重复或清单不符 {set(names) ^ expected}")
        for name, path in resources.items():
            if archive.read(name) != path.read_bytes():
                raise ValueError(f"资源不符 {name}")
        manifest = archive.read(MANIFEST).splitlines()
        if loader == "forge" and b"MixinConfigs: mv0.mixins.json" not in manifest:
            raise ValueError("Forge 未注册标题 Mixin")
        for name in CLASSES:
            data = archive.read(name)
            if data[:4] != bytes.fromhex("cafebabe") or int.from_bytes(data[6:8], "big") != major:
                raise ValueError(f"字节码版本不符 {name}")
            if any(token in data for token in (b"java/nio/file", b"java/io/File", b"ImportService", b"ProfileFiles")):
                raise ValueError(f"出现文件或导入接口 {name}")
    return sha256(jar.read_bytes()).hexdigest()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("game", choices=TARGETS)
    parser.add_argument("loader", choices=["fabric", "forge", "neoforge"])
    args = parser.parse_args()
    print(check(**vars(args)), args.jar.name)
