"""对指定 MV-6 成品做反例测试。仅操作临时副本。"""

import argparse
import shutil
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

import verify_26_3 as modern
import verify_jars as jars


class ModernDeliveryTest(unittest.TestCase):
    def test_reject_unknown_and_prerelease_targets(self):
        for version in ("26", self.mc + "-rc1", self.mc + ".0", "../26.3"):
            with self.subTest(version=version), self.assertRaises(ValueError):
                modern.properties(version)

    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.project = Path(tmp.name) / self.mc
        self.props = modern.properties(self.mc)
        self.sources = jars.build_paths(modern.PROJECT / "build" / self.mc, self.props)
        self.paths = jars.build_paths(self.project, self.props)

    def test_per_target_reports(self):
        for p, src in self.sources.items():
            self.paths[p].parent.mkdir(parents=True)
            shutil.copyfile(src, self.paths[p])
        for wrong in ("jdk21", "jdk25"):
            report = self.project / f"core/build/{wrong}/test-results/test"
            report.mkdir(parents=True)
            (report / "TEST-sample.xml").write_text('<testsuite tests="600" failures="0" errors="0" skipped="0"/>')
        with self.assertRaisesRegex(ValueError, "JUnit"):
            jars.stage(self.project, self.props, verifier=modern.verify, reports=modern.core_report)
        self.assertFalse((self.project / "build/delivery").exists())

    def test_exact_loader_and_pack(self):
        api, forge, neo, fmt = modern.TARGETS[self.mc]
        for platform, item, old, new in [
                ("fabric", "fabric.mod.json", f'"{self.mc}"', f'">={self.mc}"'),
                ("fabric", "fabric.mod.json", api, "*"),
                ("forge", "META-INF/mods.toml", f"[{forge}]", f"[{forge},)"),
                ("neoforge", "META-INF/neoforge.mods.toml", f"[{neo}]", f"[{neo},)"),
                ("forge", "pack.mcmeta", str(fmt), "[97, 1]"),
                ("neoforge", "META-INF/MANIFEST.MF", self.mc, "26.3")]:
            with self.subTest(platform=platform, item=item, old=old):
                target = self.paths[platform]
                target.parent.mkdir(parents=True, exist_ok=True)
                with ZipFile(self.sources[platform]) as src, ZipFile(target, "w") as dst:
                    for name in src.namelist():
                        data = src.read(name)
                        if name == item:
                            self.assertIn(old.encode(), data)
                            data = data.replace(old.encode(), new.encode(), 1)
                        dst.writestr(name, data)
                with self.assertRaises(ValueError):
                    modern.verify(platform, self.props, target)

    def test_screen_api_and_confirmation_boundary(self):
        path = self.sources["fabric"]
        with ZipFile(path) as jar:
            classes = [name[:-6] for name in jar.namelist() if name.endswith(".class")]
        blocks = jars.inspect_classes(path, classes)
        entry = "org/profilehub/fabric/ProfileHubFabric"
        modern.check_client("fabric", entry, blocks, self.mc)
        for cls, call in [(modern.GAME_API, "setScreen:"), (jars.CLIENT, "GameApi.current:"),
                          (f"{jars.GUI}/ImportPreviewScreen", "Comparison.sourceHash:"),
                          (modern.DELETE_CONFIRM, "Field sourceHash:"),
                          (jars.CONFIRM, "ClientCapabilities.capture:"), (jars.RESTORE_CONFIRM, "ifeq")]:
            self.assertIn(call, blocks[cls])
            with self.subTest(cls=cls, call=call), self.assertRaises(ValueError):
                modified = {**blocks, cls: blocks[cls].replace(call, "missing")}
                modern.check_client("fabric", entry, modified, self.mc)
        for cls, call in [(modern.GAME_API, "ProfileFiles.apply:"), (modern.GAME_API, "ProfileFiles.delete:"),
                          (modern.DELETE_CONFIRM, "ProfileFiles.sourceHash:"),
                          (modern.DELETE_CONFIRM, "ProfileFiles.compare:")]:
            with self.subTest(cls=cls, call=call), self.assertRaises(ValueError):
                modern.check_client("fabric", entry, {**blocks, cls: blocks[cls] + call}, self.mc)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mc", choices=modern.TARGETS.keys() - {"26.3"})
    arguments, remaining = parser.parse_known_args()
    ModernDeliveryTest.mc = arguments.mc
    unittest.main(argv=[__file__, *remaining])
