"""使用实际 26.3 三端试验包的独立测试，所有改写均在临时副本上进行。"""

from pathlib import Path
import shutil
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

import verify_26_3 as modern
import verify_jars as jars


class ExperimentalDeliveryTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.project = self.root / "versions/26.3"
        self.props = modern.properties()
        self.paths = jars.build_paths(self.project, self.props)
        for platform, source in jars.build_paths(modern.PROJECT, self.props).items():
            target = self.paths[platform]
            target.parent.mkdir(parents=True)
            shutil.copyfile(source, target)
        self.report = self.root / "core/build/jdk25/test-results/test/TEST-core.xml"
        self.report.parent.mkdir(parents=True)
        self.report.write_text('<testsuite tests="268" failures="0" errors="0" skipped="0"/>')
        self.output = self.project / "build/delivery"

    def stage(self):
        return jars.stage(self.project, self.props, verifier=modern.verify, reports=modern.core_report)

    def corrupt(self, platform, item, old, new):
        path = self.paths[platform]
        with ZipFile(jars.build_paths(modern.PROJECT, self.props)[platform]) as src, ZipFile(path, "w") as dst:
            for name in src.namelist():
                data = src.read(name)
                if name == item:
                    self.assertIn(old, data)
                    data = data.replace(old, new, 1)
                dst.writestr(name, data)
        with self.assertRaises(ValueError):
            modern.verify(platform, self.props, path)

    def test_strict_stage_leaves_other_version_unchanged(self):
        baseline = self.root / "build/delivery/SHA256SUMS"
        baseline.parent.mkdir(parents=True)
        baseline.write_bytes(b"baseline")
        sums, totals = self.stage()
        self.assertEqual(totals["tests"], 268)
        self.assertEqual(sums, jars.check_delivery(self.output, self.props, modern.verify))
        self.assertEqual(baseline.read_bytes(), b"baseline")
        (self.output / "stale.jar").touch()
        with self.assertRaisesRegex(ValueError, "仅包含"):
            jars.check_delivery(self.output, self.props, modern.verify)

    def test_missing_jar_or_other_jdk_report_cannot_pass(self):
        self.output.mkdir(parents=True)
        (self.output / "stale.jar").touch()
        self.paths["fabric"].unlink()
        with self.assertRaisesRegex(ValueError, "成品"):
            self.stage()
        self.assertFalse(self.output.exists())
        other = self.root / "core/build/jdk21/test-results/test/TEST-core.xml"
        other.parent.mkdir(parents=True)
        self.report.rename(other)
        with self.assertRaisesRegex(ValueError, "JUnit"):
            self.stage()
        self.report.write_text('<testsuite tests="268" failures="0" errors="0" skipped="1"/>')
        with self.assertRaisesRegex(ValueError, "测试不完整"):
            self.stage()

    def test_reject_swapped_platform_and_wrong_filename(self):
        target = self.paths["forge"]
        classic = jars.build_paths(self.root, jars.read_properties())["forge"]
        classic.parent.mkdir(parents=True)
        shutil.copyfile(target, classic)
        for source in [self.paths["fabric"], self.paths["neoforge"]]:
            shutil.copyfile(source, target)
            with self.assertRaises(ValueError):
                modern.verify("forge", self.props, target)
        with self.assertRaisesRegex(ValueError, "试验包"):
            modern.verify("forge", self.props, classic)

    def test_exact_versions_pack_and_namespace(self):
        for platform, item, old, new in [
            ("fabric", "fabric.mod.json", b'"26.3"', b'">=26.3"'),
            ("fabric", "fabric.mod.json", b"0.170.0+26.3", b"*"),
            ("forge", "META-INF/mods.toml", b"[26.3]", b"[26.3,)"),
            ("neoforge", "META-INF/neoforge.mods.toml", b"[26.3.0.119]", b"[26.3.0.119,)"),
            ("forge", "pack.mcmeta", b"[97, 1]", b"[121, 0]"),
            ("forge", "META-INF/MANIFEST.MF", b"official", b"intermediary"),
            ("fabric", jars.MIXINS, b'"defaultRequire": 1', b'"defaultRequire": 0'),
        ]:
            with self.subTest(platform=platform, item=item):
                self.corrupt(platform, item, old, new)

    def test_bytecode_and_client_boundaries(self):
        for cls, old, new in [
            (jars.CLIENT, b"\xca\xfe\xba\xbe\0\0\0E", b"\xca\xfe\xba\xbe\0\0\0A"),
            ("org/profilehub/file/ProfileFiles", b"\xca\xfe\xba\xbe\0\0\0A", b"\xca\xfe\xba\xbe\0\0\0E"),
            (jars.TITLE, b"screens/TitleScreen;", b"screens/OtherScreen;"),
            (f"{jars.GUI}/ImportPreviewScreen", b"compare", b"replace"),
        ]:
            with self.subTest(cls=cls):
                self.corrupt("fabric", cls + ".class", old, new)

    def test_reject_write_or_exit_outside_confirmations(self):
        path = self.paths["fabric"]
        entry = "org/profilehub/fabric/ProfileHubFabric"
        with ZipFile(path) as jar:
            classes = [name[:-6] for name in jar.namelist() if name.endswith(".class")]
        inspected = jars.inspect_classes(path, classes)
        preview = f"{jars.GUI}/PreviewTextScreen"
        for call in (jars.SELECTIVE, jars.RESTORE, "ProfileFiles.apply:", "ProfileFiles.save:",
                     "ProfileFiles.delete:", "Minecraft.stop:"):
            with self.subTest(call=call), self.assertRaises(ValueError):
                modern.check_client("fabric", entry, {**inspected, preview: inspected[preview] + call})

    def test_delete_must_confirm_preview_hash_once(self):
        path = self.paths["forge"]
        entry = "org/profilehub/forge/ProfileHubForge"
        with ZipFile(path) as jar:
            classes = [name[:-6] for name in jar.namelist() if name.endswith(".class")]
        inspected = jars.inspect_classes(path, classes)
        preview = f"{jars.GUI}/ImportPreviewScreen"
        delete = modern.DELETE_CONFIRM
        operation = "ProfileFiles.delete:(Ljava/lang/String;Ljava/lang/String;)V"
        for cls, call in [(preview, "Comparison.sourceHash:"), (preview, delete),
                          (delete, "Field sourceHash:"), (delete, operation),
                          (delete, f"REF_invokeVirtual {delete}.delete:()V")]:
            with self.subTest(call=call):
                self.assertIn(call, inspected[cls])
                with self.assertRaises(ValueError):
                    modern.check_client("forge", entry, {**inspected, cls: inspected[cls].replace(call, "missing")})
        for cls, call in [(delete, "ProfileFiles.sourceHash:"), (preview, "ImportService.sourceHash:"),
                          (delete, "ProfileFiles.compare:"),
                          (delete, ": invokevirtual " + operation), (delete, "Minecraft.stop:"),
                          (delete, jars.SELECTIVE), (delete, jars.RESTORE), (entry + "$Client", operation)]:
            with self.subTest(call=call), self.assertRaises(ValueError):
                modern.check_client("forge", entry, {**inspected, cls: inspected[cls] + call})

    def test_selection_recheck_and_failure_must_guard_exit(self):
        path = self.paths["fabric"]
        entry = "org/profilehub/fabric/ProfileHubFabric"
        with ZipFile(path) as jar:
            classes = [name[:-6] for name in jar.namelist() if name.endswith(".class")]
        inspected = jars.inspect_classes(path, classes)
        corruptions = [
            (f"{jars.GUI}/PreviewTextScreen", "FittingMultiLineTextWidget.setScrollAmount:"),
            (f"{jars.GUI}/PreviewList", "input/MouseButtonEvent.button:"),
            (f"{jars.GUI}/PreviewList", "input/KeyEvent.key:"),
            (f"{jars.GUI}/PreviewList$Entry", "GuiGraphicsExtractor.text:"),
            (f"{jars.GUI}/PreviewList$Entry", "Checkbox.extractRenderState:"),
            (f"{jars.GUI}/ClientCapabilities", "Options.graphicsPreset:"),
            (f"{jars.GUI}/ImportPreviewScreen", "PreviewSelection.selectedItems:"),
            (f"{jars.GUI}/ImportPreviewScreen", "ClientCapabilities.capture:"),
            (f"{jars.GUI}/ProfileMenu", "ProfileFiles.lastImport:"),
            (f"{jars.GUI}/ClientCapabilities", "WorldVersion.name:"),
            (jars.CONFIRM, jars.SELECTIVE), (jars.RESTORE_CONFIRM, jars.RESTORE),
        ]
        for cls in (jars.CONFIRM, jars.RESTORE_CONFIRM):
            for call in ("ClientCapabilities.capture:", "ImportResult.successful:", "Minecraft.stop:", "ifeq"):
                corruptions.append((cls, call))
        for cls, call in corruptions:
            with self.subTest(cls=cls, call=call):
                self.assertIn(call, inspected[cls])
                with self.assertRaises(ValueError):
                    modern.check_client("fabric", entry, {**inspected, cls: inspected[cls].replace(call, "missing")})
        for cls, call in [(entry, jars.SELECTIVE), (entry, jars.RESTORE), (entry, "Minecraft.stop:"),
                          (jars.RESTORE_CONFIRM, jars.SELECTIVE), (jars.CONFIRM, jars.RESTORE),
                          (jars.CONFIRM, "OptionsParser.applyToOptions:"), (jars.CONFIRM, "ImportTransaction.run:")]:
            with self.subTest(cls=cls, call=call), self.assertRaises(ValueError):
                modern.check_client("fabric", entry, {**inspected, cls: inspected[cls] + call})

    def test_no_probe_tests_or_foreign_code(self):
        target = self.paths["fabric"]
        for name in ["org/profilehub/probe/Entry.class", "profile-1.0.json", "org/profilehub/Test.class",
                     "org/profilehub/forge/ProfileHubForge.class", "META-INF/jars/core.jar"]:
            with self.subTest(name=name):
                shutil.copyfile(jars.build_paths(modern.PROJECT, self.props)["fabric"], target)
                with ZipFile(target, "a") as jar:
                    jar.writestr(name, b"unexpected")
                with self.assertRaisesRegex(ValueError, "未授权"):
                    modern.verify("fabric", self.props, target)


if __name__ == "__main__":
    unittest.main()
