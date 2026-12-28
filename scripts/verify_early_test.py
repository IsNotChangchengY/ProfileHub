"""先构建 1.21.1 三端，检查隔离依赖和交付反例。"""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

import verify_jars as jars


class IsolationTest(unittest.TestCase):
    def setUp(self):
        self.props = jars.read_properties() | {"minecraft_version": "1.21.1", "forge_version": "52.1.22"}
        name = jars.filename_for("forge", self.props)
        self.original = jars.ROOT / "forge/build/early/1.21.1/libs" / name
        work = TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.target = Path(work.name) / name

    def reject(self, change):
        with ZipFile(self.original) as jar, ZipFile(self.target, "w") as dest:
            entries = {name: jar.read(name) for name in jar.namelist()}
            change(entries)
            for name, value in entries.items():
                dest.writestr(name, value)
        with self.assertRaises((KeyError, ValueError)):
            jars.verify("forge", self.props, self.target, private_gson=True)

    def test_requires_exact_private_classes_and_notices(self):
        strict = "org/profilehub/internal/gson/Strictness.class"
        for key in [strict, "LICENSE-Gson", "NOTICE-Gson"]:
            with self.subTest(entry=key):
                self.reject(lambda entries: entries.pop(key))
        self.reject(lambda entries: entries.update({strict: b"changed"}))
        self.reject(lambda entries: entries.update({"org/profilehub/internal/gson/Probe.class": entries[strict]}))

    def test_rejects_host_gson_and_overbroad_versions(self):
        self.reject(lambda entries: entries.update({"com/google/gson/Gson.class": b"host"}))
        name = "META-INF/mods.toml"
        self.reject(lambda entries: entries.update({name: entries[name].replace(b"[1.21.1]", b"[1.21.1,)")}))
        self.reject(lambda entries: entries.update({"pack.mcmeta": entries["pack.mcmeta"].replace(b"34", b"55")}))

    def test_rejects_unrelocated_parser(self):
        key = "org/profilehub/parser/OptionsParser.class"
        with ZipFile(jars.build_paths(jars.ROOT, jars.read_properties())["forge"]) as baseline:
            self.reject(lambda entries: entries.update({key: baseline.read(key)}))


if __name__ == "__main__":
    unittest.main()
