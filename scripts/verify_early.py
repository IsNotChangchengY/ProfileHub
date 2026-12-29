"""单独检查 MV-3 的精确版本和平台，不改变 1.21.5 的交付清单。"""

import argparse
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory

import verify_jars as jars

TARGETS = {
    "1.21.1": ("52.1.22", "21.1.268"), "1.21.4": ("54.1.22", "21.4.161"),
    "1.21": None, "1.21.2": None, "1.21.3": None,
}


def inspect(mc, output=None):
    return inspect_target(mc, TARGETS[mc], "early", mc != "1.21.4", output)


def inspect_target(mc, versions, group, private_gson, output):
    props = jars.read_properties() | {"minecraft_version": mc}
    loaders = ["fabric"]
    if versions:
        loaders.extend(["forge", "neoforge"])
        props["forge_version"], props["neoforge_version"] = versions
    build = Path("build") / group / mc
    expected = [jars.filename_for(loader, props) for loader in loaders]
    if output:
        jars.check(output.is_dir() and not output.is_symlink(), "无效的暂存目录")
        jars.check({p.name for p in output.iterdir()} == {*expected, "SHA256SUMS"}, "缺少或存在多余文件")
    else:
        totals = jars.check_tests(jars.ROOT / "common" / build / "test-results/test")
        jars.check(totals["skipped"] == 0, "存在跳过的测试")
        print(mc, totals)
    paths = []
    sums = ""
    for platform, name in zip(loaders, expected):
        path = (output or jars.ROOT / platform / build / "libs") / name
        digest = jars.verify(platform, props, path, private_gson=private_gson)
        sums += f"{digest}  {name}\n"
        paths.append(path)
    if output:
        manifest = output / "SHA256SUMS"
        jars.check(not manifest.is_symlink() and manifest.read_bytes() == sums.encode(), "校验清单不匹配")
    else:
        dest = jars.ROOT / build / "delivery"
        dest.parent.mkdir(parents=True, exist_ok=True)
        jars.check(not dest.is_symlink() and not dest.parent.is_symlink(), "暂存目录不能是链接")
        with TemporaryDirectory(dir=dest.parent) as tmp:
            for path in paths:
                shutil.copyfile(path, Path(tmp) / path.name)
            (Path(tmp) / "SHA256SUMS").write_bytes(sums.encode())
            if dest.exists():
                shutil.rmtree(dest)
            Path(tmp).rename(dest)
    return sums


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mc", choices=TARGETS)
    parser.add_argument("--check-dir", type=Path)
    args = parser.parse_args()
    print(inspect(args.mc, args.check_dir), end="")
