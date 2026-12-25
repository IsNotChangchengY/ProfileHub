"""用实际构建的三端成品测试交付流程。所有故障仅在临时副本中构造。"""

import hashlib
import os
from pathlib import Path
import shutil
import tempfile
import unittest
from zipfile import BadZipFile, ZipFile

import verify_jars as jars


class PreviewTest(unittest.TestCase):
    def test_preview_requires_compare_and_rejects_full_apply_or_direct_writes(self):
        preview = f"{jars.GUI}/ImportPreviewScreen"
        inspected = dict.fromkeys(jars.PREVIEW_CLASSES, "")
        inspected[f"{jars.GUI}/ProfileMenu"] = preview
        with self.assertRaisesRegex(ValueError, "只读比较器"):
            jars.verify_preview(inspected)
        inspected[preview] = "org/profilehub/file/ProfileFiles.compare:"
        jars.verify_preview(inspected)
        for call in (jars.SELECTIVE, jars.RESTORE, "ImportTransaction.run:", "ImportTransaction.undo:", "OptionsParser.applyToOptions:",
                     "Minecraft.stop:", "class_310.method_1592:", "ProfileFiles.apply:", "ProfileFiles.save:", "ProfileFiles.delete:",
                     f"{jars.GUI}/SubMenu", f"{jars.GUI}/RestartConfirmScreen"):
            with self.subTest(call=call), self.assertRaisesRegex(ValueError, "预览不得"):
                jars.verify_preview({**inspected, f"{jars.GUI}/PreviewList$Entry": call})

    def confirmations(self):
        stop = "net/minecraft/client/Minecraft.stop:()V"
        preview = f"{jars.GUI}/ImportPreviewScreen"
        inspected = dict.fromkeys(jars.SCREENS, "")
        inspected[preview] = jars.CONFIRM + " PreviewSelection.selectedItems:"
        valid = f"""REF_invokeVirtual {jars.CONFIRM}.applyAndExit:()V
          private void applyAndExit();
             1: invokestatic #1 // Method ClientCapabilities.capture:
             4: invokestatic #2 // Method {jars.SELECTIVE}
             7: invokevirtual #3 // Method ImportResult.successful:()Z
            10: ifeq 21
            17: invokevirtual #4 // Method {stop}
            20: return
            21: return
        """
        inspected[jars.CONFIRM] = valid
        inspected[f"{jars.GUI}/ProfileMenu"] = jars.RESTORE_CONFIRM + " ProfileFiles.lastImport:"
        inspected[jars.RESTORE_CONFIRM] = (valid.replace(jars.CONFIRM, jars.RESTORE_CONFIRM)
                                          .replace("applyAndExit", "restoreAndExit")
                                          .replace("ClientCapabilities.capture:", "LastImport.plan: ClientCapabilities.capture:")
                                          .replace(jars.SELECTIVE, jars.RESTORE))
        jars.verify_confirmation(inspected, stop)
        return inspected, stop

    def test_confirmation_requires_selection_revalidation_and_success_branch(self):
        inspected, stop = self.confirmations()
        preview = f"{jars.GUI}/ImportPreviewScreen"
        valid = inspected[jars.CONFIRM]
        for bad in (valid.replace("ifeq 21", "ifne 21"), valid.replace("ifeq 21", "ifeq 17"),
                    valid.replace("ClientCapabilities.capture:", ""), valid.replace("successful", "unknown"),
                    valid.replace(jars.SELECTIVE, "ProfileFiles.apply:"), valid.replace("REF_invokeVirtual", ""),
                    valid + "\n25: invokevirtual " + stop, valid + f"{jars.GUI}/SubMenu"):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                jars.verify_confirmation({**inspected, jars.CONFIRM: bad}, stop)
        with self.assertRaisesRegex(ValueError, "勾选清单"):
            jars.verify_confirmation({**inspected, preview: jars.CONFIRM}, stop)
        with self.assertRaisesRegex(ValueError, "绕过确认"):
            menu = f"{jars.GUI}/ProfileMenu"
            jars.verify_confirmation({**inspected, menu: inspected[menu] + jars.SELECTIVE}, stop)

    def test_restore_requires_a_separate_confirmation_and_successful_exit(self):
        inspected, stop = self.confirmations()
        valid = inspected[jars.RESTORE_CONFIRM]
        for bad in (valid.replace("ifeq 21", "ifne 21"), valid.replace("ifeq 21", "ifeq 17"),
                    valid.replace("LastImport.plan:", ""), valid.replace("ClientCapabilities.capture:", ""),
                    valid.replace("successful", "unknown"),
                    valid.replace(jars.RESTORE, "ProfileFiles.apply:"), valid.replace("REF_invokeVirtual", ""),
                    valid + "\n25: invokevirtual " + stop, valid + jars.SELECTIVE, valid + f"{jars.GUI}/SubMenu"):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                jars.verify_confirmation({**inspected, jars.RESTORE_CONFIRM: bad}, stop)
        menu = f"{jars.GUI}/ProfileMenu"
        for bad in ("", jars.RESTORE_CONFIRM, inspected[menu] + jars.RESTORE, inspected[menu] + stop,
                    inspected[menu] + "ImportTransaction.undo:", inspected[menu] + "LastImport$Plan.execute:"):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                jars.verify_confirmation({**inspected, menu: bad}, stop)


class DeliveryTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.props = jars.read_properties(os.environ.get("PROFILEHUB_RELEASE_TAG") or None)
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

    def test_release_contains_only_loader_jars(self):
        self.output.mkdir(parents=True)
        (self.output / "SHA256SUMS").touch()
        (self.output / "notes.md").touch()
        jars.stage(self.root, self.props, jars_only=True)
        self.assertEqual(set(self.output.iterdir()), {self.output / src.name for src in self.sources.values()})
        for src in self.sources.values():
            self.assertEqual(src.read_bytes(), (self.output / src.name).read_bytes())

    def test_release_rejects_mismatched_metadata(self):
        wrong = dict(self.props, mod_version="0.0.0-invalid")
        for platform, path in jars.build_paths(self.root, wrong).items():
            self.sources[platform].rename(path)
        with self.assertRaisesRegex(ValueError, "版本"):
            jars.stage(self.root, wrong, jars_only=True)
        self.assertFalse(self.output.exists())

    def test_release_tag_and_notes(self):
        for tag in ("v2", "2.0.0", "v2.0.0-rc1", "v2.0.0+build", "v2.0.0/other", "../v2.0.0"):
            with self.subTest(tag=tag), self.assertRaisesRegex(ValueError, "标签"):
                jars.release_version(self.root, tag)
        note = self.root / ".github/release-notes/v2.1.0.md"
        note.parent.mkdir(parents=True)
        for content in (None, "", " \n\t"):
            if content is not None:
                note.write_text(content, encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "发布说明"):
                jars.release_version(self.root, "v2.1.0")
        note.write_text("## 更新内容\n", encoding="utf-8")
        self.assertEqual(jars.release_version(self.root, "v2.1.0"), "2.1.0")
        with self.assertRaisesRegex(ValueError, "发布说明"):
            jars.release_version(self.root, "v2.1.1")

    def test_wrong_loader(self):
        shutil.copyfile(self.sources["forge"], self.sources["fabric"])
        with self.assertRaisesRegex(ValueError, "平台元数据"):
            jars.stage(self.root, self.props)
        self.assertFalse(self.output.exists())

    def test_renamed_and_reordered_dev_jars(self):
        for platform in jars.PLATFORMS:
            dev = jars.ROOT / platform / "build/devlibs" / f"{platform}-{self.props['mod_version']}-dev.jar"
            dest = self.sources[platform]
            for reorder in (False, True):
                with self.subTest(platform=platform, reorder=reorder):
                    if reorder:
                        with ZipFile(dev) as before, ZipFile(dest, "w") as after:
                            for name in sorted(before.namelist(), key=lambda n: n != "META-INF/MANIFEST.MF"):
                                after.writestr(name, before.read(name))
                    else:
                        shutil.copyfile(dev, dest)
                    with self.assertRaisesRegex(ValueError, "remapJar"):
                        jars.verify(platform, self.props, dest)

    def test_corrupt_or_swapped_parser_class(self):
        path = self.sources["fabric"]
        original = jars.build_paths(jars.ROOT, self.props)["fabric"]
        parser = "org/profilehub/parser/OptionsParser.class"
        with ZipFile(original) as before:
            for reason, data in (("Java 21", b""), ("类解析失败", before.read(parser)[:32]),
                                 ("类名与路径不符", before.read(jars.GUIDE + ".class"))):
                with self.subTest(reason=reason):
                    with ZipFile(path, "w") as after:
                        for name in before.namelist():
                            after.writestr(name, data if name == parser else before.read(name))
                    with self.assertRaisesRegex(ValueError, reason):
                        jars.stage(self.root, self.props)
                    self.assertFalse(self.output.exists())

    def test_missing_adapter_or_leaf_locator(self):
        path = self.sources["fabric"]
        original = jars.build_paths(jars.ROOT, self.props)["fabric"]
        for cls in ("ModAdapter", "ProfileReader$Input"):
            with self.subTest(cls=cls), ZipFile(original) as before:
                with ZipFile(path, "w") as after:
                    for name in before.namelist():
                        if name != f"org/profilehub/importer/{cls}.class":
                            after.writestr(name, before.read(name))
                with self.assertRaisesRegex(ValueError, "归档条目"):
                    jars.stage(self.root, self.props)
                self.assertFalse(self.output.exists())

    def test_unexpected_jar_contents(self):
        path = self.sources["fabric"]
        original = jars.build_paths(jars.ROOT, self.props)["fabric"]
        for name in ("run/logs/latest.log", "assets/profilehub/debug.txt", "META-INF/jars/other.jar",
                     "org/profilehub/Debug.class", "../config.json"):
            with self.subTest(name=name):
                shutil.copyfile(original, path)
                with ZipFile(path, "a") as jar:
                    jar.writestr(name, b"unexpected")
                with self.assertRaisesRegex(ValueError, "归档条目"):
                    jars.stage(self.root, self.props)
                self.assertFalse(self.output.exists())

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
