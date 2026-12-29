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
                self.reject(mc, "fabric", jars.GUI + "/PreviewTextScreen.class",
                            b"method_35719", b"method_35718", "详情文字")
                self.reject(mc, "neoforge", jars.GUI + "/ProfileMenu.class",
                            b"renderOutline", b"brokenOutline", "列表边框")

    def test_input_descriptors(self):
        self.reject("1.21.11", "fabric", jars.GUI + "/ListInput.class",
                    b"class_11909", b"class_11908", "鼠标输入")
        self.reject("1.21.11", "neoforge", jars.GUI + "/TextInputScreen.class",
                    b"KeyEvent", b"BadEvent", "键盘输入")
        self.reject("1.21.8", "forge", jars.GUI + "/ListInput$Row.class",
                    b"IIIIIIIZF", b"IIIIIIIFZ", "列表行绘制")

    def test_forge_pack_and_event(self):
        for mc in recent.TARGETS:
            with self.subTest(mc=mc):
                pack = b"64" if mc == "1.21.8" else b"75"
                self.reject(mc, "forge", "pack.mcmeta", pack, b"55", "资源包声明")
                self.reject(mc, "forge", "org/profilehub/forge/ProfileHubForge$Client.class",
                            b"BUS", b"BAD", "总线")


if __name__ == "__main__":
    unittest.main()
