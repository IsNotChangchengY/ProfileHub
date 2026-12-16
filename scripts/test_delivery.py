"""用实际构建的三端成品测试交付流程。所有故障仅在临时副本中构造。"""

import hashlib
from pathlib import Path
import shutil
import tempfile
import unittest
from zipfile import BadZipFile, ZipFile

import verify_jars as jars


class DeliveryTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.props = jars.read_properties()
        self.sources = jars.build_paths(self.root, self.props)
        self.output = self.root / "build/delivery"
        self.report = self.root / "common/build/test-results/test/TEST-example.xml"
        self.report.parent.mkdir(parents=True)
        self.report.write_text('<testsuite tests="1" failures="0" errors="0" skipped="0"/>')
        for platform, source in jars.build_paths(jars.ROOT, self.props).items():
            dest = self.sources[platform]
            dest.parent.mkdir(parents=True)
            shutil.copyfile(source, dest)

    def test_only_current_finals_and_strict_manifest(self):
        self.output.mkdir(parents=True)
        (self.output / "old.jar").touch()
        for source in self.sources.values():
            for name in ("common.jar", "old.jar", "dev.jar", "sources.jar", "shadow.jar"):
                (source.parent / name).touch()
        jars.stage(self.root, self.props)
        expected = b""
        for source in self.sources.values():
            data = source.read_bytes()
            self.assertEqual((self.output / source.name).read_bytes(), data)
            expected += f"{hashlib.sha256(data).hexdigest()}  {source.name}\n".encode()
        self.assertEqual((self.output / "SHA256SUMS").read_bytes(), expected)
        self.assertEqual(jars.check_delivery(self.output, self.props).encode(), expected)

    def test_missing_jar_does_not_reuse_previous_output(self):
        self.output.mkdir(parents=True)
        (self.output / "SHA256SUMS").touch()
        self.sources["neoforge"].unlink()
        with self.assertRaisesRegex(ValueError, "无效的成品"):
            jars.stage(self.root, self.props)
        self.assertFalse(self.output.exists())

    def test_wrong_loader(self):
        shutil.copyfile(self.sources["forge"], self.sources["fabric"])
        with self.assertRaisesRegex(ValueError, "平台元数据"):
            jars.stage(self.root, self.props)
        self.assertFalse(self.output.exists())

    def test_renamed_dev_jar(self):
        # 两个 Forge 平台开发和发行映射相同，单靠类引用无法识别开发包。
        for platform in jars.PLATFORMS:
            with self.subTest(platform=platform):
                dev = jars.ROOT / platform / "build/devlibs" / f"{platform}-{self.props['mod_version']}-dev.jar"
                shutil.copyfile(dev, self.sources[platform])
                with self.assertRaisesRegex(ValueError, "首项清单"):
                    jars.verify(platform, self.props, self.sources[platform])

    def test_wrong_internal_versions(self):
        fabric = self.sources["fabric"]
        original = fabric.with_suffix(".orig")
        fabric.rename(original)
        for key in ("mod_version", "minecraft_version"):
            with self.subTest(key=key), ZipFile(original) as before:
                with ZipFile(fabric, "w") as after:
                    for name in before.namelist():
                        data = before.read(name)
                        if name == "fabric.mod.json":
                            data = data.replace(self.props[key].encode(), b"0.0.0")
                        after.writestr(name, data)
                with self.assertRaisesRegex(ValueError, "版本"):
                    jars.stage(self.root, self.props)

    def test_corrupt_jar(self):
        self.sources["fabric"].write_bytes(b"broken")
        with self.assertRaises(BadZipFile):
            jars.stage(self.root, self.props)

    def test_failed_or_missing_tests(self):
        for report in (None, '<testsuite tests="1" failures="1" errors="0" skipped="0"/>',
                       '<testsuite tests="1" failures="0" errors="0" skipped="1"/>'):
            with self.subTest(report=report):
                if report is None:
                    self.report.unlink()
                else:
                    self.report.write_text(report)
                with self.assertRaisesRegex(ValueError, "JUnit"):
                    jars.stage(self.root, self.props)
                self.assertFalse(self.output.exists())

    def test_unexpected_file(self):
        self.output.mkdir(parents=True)
        for source in self.sources.values():
            shutil.copyfile(source, self.output / source.name)
        (self.output / "SHA256SUMS").touch()
        (self.output / ".hidden").touch()
        with self.assertRaisesRegex(ValueError, "仅包含"):
            jars.check_delivery(self.output, self.props)

    def test_wrong_checksum(self):
        self.output.mkdir(parents=True)
        lines = []
        for source in self.sources.values():
            shutil.copyfile(source, self.output / source.name)
            lines.append(f"{'0' * 64}  {source.name}\n")
        (self.output / "SHA256SUMS").write_bytes("".join(lines).encode())
        with self.assertRaisesRegex(ValueError, "SHA256SUMS"):
            jars.check_delivery(self.output, self.props)
