"""只改临时副本，核对每版三端的元数据和映射。"""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

import verify_jars as jars
import verify_recent as recent


class RecentTest(unittest.TestCase):
    def setUp(self):
        work = TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.folder = Path(work.name)

    def reject(self, mc, platform, entry, old, new, reason):
        forge, neo = recent.TARGETS[mc]
        props = jars.read_properties() | dict(minecraft_version=mc, forge_version=forge, neoforge_version=neo)
        target = self.folder / jars.filename_for(platform, props)
        source = jars.ROOT / platform / "build/recent" / mc / "libs" / target.name
        with ZipFile(source) as jar, ZipFile(target, "w") as dest:
            self.assertIn(old, jar.read(entry))
            for name in jar.namelist():
                raw = jar.read(name)
                dest.writestr(name, raw.replace(old, new) if name == entry else raw)
        with self.assertRaisesRegex(ValueError, reason):
            jars.verify(platform, props, target)

    def test_exact_target(self):
        for mc in recent.TARGETS:
            for platform, (_, entry, _) in jars.PLATFORMS.items():
                with self.subTest(mc=mc, loader=platform):
                    self.reject(mc, platform, entry, mc.encode(), b"1.21.6", "游戏版本")

    def test_reject_stale_render_calls(self):
        for mc in recent.TARGETS:
            with self.subTest(mc=mc):
                self.reject(mc, "fabric", jars.GUI + "/PreviewList$Entry.class",
                            b"Ljava/lang/String;III)V", b"Ljava/lang/String;III)I", "预览文字")
                self.reject(mc, "neoforge", jars.GUI + "/ProfileMenu.class",
                            b"renderOutline", b"brokenOutline", "列表边框")

    def test_forge_pack_and_event(self):
        for mc in recent.TARGETS:
            with self.subTest(mc=mc):
                self.reject(mc, "forge", "pack.mcmeta", b"64", b"55", "资源包声明")
                self.reject(mc, "forge", "org/profilehub/forge/ProfileHubForge$Client.class",
                            b"BUS", b"BAD", "总线")


if __name__ == "__main__":
    unittest.main()
