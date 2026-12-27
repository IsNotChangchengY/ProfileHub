package org.profilehub.importer;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.ImportResult.FileState.*;
import static org.profilehub.importer.ImportResult.Status.*;

class RestoreTest {
    private static final ImportEnvironment ENV = new ImportEnvironment("1.21.5", "fabric", Set.of(), 32, 16,
            Map.of("lang", Set.of("en_us", "zh_cn")));
    private static final String OPTIONS = "options.txt";
    private static final String BEFORE = "lang:en_us\r\nmouseSensitivity:0.5\nsoundCategory_music:1.0\r"
            + "renderDistance:8\n# 原件\nkey_key.jump:key.keyboard.j\nresourcePacks:[\"file/local\"]\nmod:keep:me";
    private static final String AFTER = BEFORE.replace("en_us", "zh_cn").replace("0.5", "0.35").replace("1.0", "0.1");

    @TempDir Path temp;
    private Path game;
    private Path source;
    private Path options;
    private ProfileFiles files;

    @BeforeEach
    void setup() throws IOException {
        source = Files.createDirectories(temp.resolve("home/ProfileHub")).resolve("日常.json");
        Files.writeString(source, """
                {"video":{"renderDistance":"24","enableVsync":"true"},
                 "audio":{"soundCategory_music":"0.1"},"language":{"lang":"zh_cn"},
                 "accessibility":{"mouseSensitivity":"0.35"},"modmenu":{"compact_list":true}}
                """);
        game = temp.resolve("first");
        files = instance(game);
        options = game.resolve(OPTIONS);
    }

    private ProfileFiles instance(Path path) throws IOException {
        Path config = Files.createDirectories(path.resolve("config"));
        Files.writeString(config.resolve("profilehub_init"), path.toString());
        Files.writeString(config.resolve("sodium-options.json"), "{\"local\":true}");
        Files.writeString(path.resolve(OPTIONS), BEFORE);
        return new ProfileFiles(source.getParent(), path);
    }

    private Path apply(ProfileFiles instance) {
        var preview = instance.compare("日常", ENV);
        var plan = new ImportPlan(preview, preview.differences().stream().filter(OptionDiff::defaultSelected).toList());
        var result = ImportService.apply(instance, "日常", plan, ENV);
        assertTrue(result.successful(), result::detail);
        return result.backup();
    }

    private Map<Path, Object> snapshot(Path root) throws IOException {
        var tree = new HashMap<Path, Object>();
        try (var paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                if (Files.isSymbolicLink(path)) {
                    tree.put(path, Files.readSymbolicLink(path));
                } else {
                    tree.put(path, Files.isDirectory(path) ? "directory" : ByteBuffer.wrap(Files.readAllBytes(path)));
                }
            }
        }
        return tree;
    }

    @Test
    void inspectingOrCancellingNeverCreatesOrChangesFiles() throws IOException {
        var empty = snapshot(temp);
        assertNull(files.lastImport(ENV).plan());
        assertEquals(empty, snapshot(temp));
        Path saved = apply(files);
        var before = snapshot(temp);
        LastImport last = files.lastImport(ENV);
        assertTrue(last.summary().contains("日常"));
        assertTrue(last.summary().contains("已修改 3 项，保留 1 项，跳过 2 项"));
        assertTrue(last.summary().contains(saved.toString()));
        assertFalse(last.plan().conflict());
        assertEquals(before, snapshot(temp));
    }

    @Test
    void restoresExactBytesWithoutSourceAndRecordsUndoOnce() throws IOException {
        Path saved = apply(files);
        var untouched = snapshot(saved);
        Files.delete(source);
        Files.delete(source.getParent());
        var reopened = new ProfileFiles(source.getParent(), game);
        var plan = reopened.lastImport(ENV).plan();
        var duplicate = reopened.lastImport(ENV).plan();
        ImportResult restored = ImportService.restore(reopened, plan, false, ENV);
        assertEquals(SUCCESS, restored.status(), restored::detail);
        assertEquals(Map.of(OPTIONS, REPLACED), restored.files());
        assertEquals(BEFORE, Files.readString(options));
        assertEquals(AFTER, Files.readString(restored.backup().resolve(OPTIONS)));
        assertEquals(untouched, snapshot(saved));
        var manifest = JsonParser.parseString(Files.readString(restored.backup().resolve("manifest.json"))).getAsJsonObject();
        assertEquals("SUCCESS", manifest.get("status").getAsString());
        assertEquals("UNDO", manifest.get("operation").getAsString());
        assertEquals(saved.getFileName().toString(), manifest.get("undoOf").getAsString());
        var done = snapshot(temp);
        assertTrue(files.pendingImport().isEmpty());
        assertNull(files.lastImport(ENV).plan());
        assertTrue(files.lastImport(ENV).summary().contains("已撤销"));
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, false, ENV).status());
        Files.writeString(options, AFTER);
        assertEquals(NOT_WRITTEN, ImportService.restore(files, duplicate, true, ENV).status());
        Files.writeString(options, BEFORE);
        assertEquals(done, snapshot(temp));
    }

    @Test
    void subsequentEditsRequireExplicitConsentForThatExactSnapshot() throws IOException {
        apply(files);
        Files.writeString(options, AFTER + "\n# edit");
        var before = snapshot(temp);
        var last = files.lastImport(ENV);
        assertTrue(last.summary().contains("冲突文件：options.txt"));
        assertTrue(last.plan().conflict());
        assertEquals(NOT_WRITTEN, ImportService.restore(files, last.plan(), false, ENV).status());
        assertEquals(NOT_WRITTEN, ImportService.restore(files, last.plan(), true, ENV).status());
        assertEquals(before, snapshot(temp));
        var stale = files.lastImport(ENV).plan();
        String edited = AFTER + "\nkey_key.chat:key.keyboard.y";
        Files.writeString(options, edited);
        var changed = snapshot(temp);
        assertEquals(NOT_WRITTEN, ImportService.restore(files, stale, true, ENV).status());
        assertEquals(changed, snapshot(temp));
        var result = ImportService.restore(files, files.lastImport(ENV).plan(), true, ENV);
        assertEquals(SUCCESS, result.status(), result::detail);
        assertEquals(edited, Files.readString(result.backup().resolve(OPTIONS)));
        assertEquals(BEFORE, Files.readString(options));
    }

    @Test
    void onlyLatestImportIsOfferedEvenWhenOlderOnesStillExist() throws IOException {
        Path first = apply(files);
        var plan = files.lastImport(ENV).plan();
        Files.writeString(options, BEFORE);
        assertNull(files.lastImport(ENV).plan());
        Path second = apply(files);
        assertNotEquals(first, second);
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, false, ENV).status());
        assertTrue(files.lastImport(ENV).summary().contains(second.toString()));
        assertTrue(ImportService.restore(files, files.lastImport(ENV).plan(), false, ENV).successful());
        Files.writeString(options, AFTER);
        assertNull(files.lastImport(ENV).plan());
        Files.writeString(options, BEFORE);
        Path third = apply(files);
        assertTrue(files.lastImport(ENV).summary().contains(third.toString()));
        assertNotNull(files.lastImport(ENV).plan());
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "corrupt", "invalid-utf8", "manifest", "target", "foreign", "../options.txt",
            "/options.txt", "config/modmenu.json", "rename"})
    void refusesUnsafeOrChangedRecordsWithoutFallback(String fault) throws IOException {
        Path first = apply(files);
        Files.writeString(options, BEFORE);
        Path saved = apply(files);
        var plan = files.lastImport(ENV).plan();
        Path copy = saved.resolve(OPTIONS);
        Path manifest = saved.resolve("manifest.json");
        String raw = Files.readString(manifest);
        switch (fault) {
            case "missing" -> Files.delete(copy);
            case "corrupt" -> Files.writeString(copy, AFTER);
            case "invalid-utf8" -> Files.write(copy, new byte[]{-1});
            case "manifest" -> Files.writeString(manifest, "{");
            case "target" -> Files.delete(options);
            case "foreign" -> Files.writeString(manifest, raw.replace(ImportFiles.hash(game.toString()), "0".repeat(64)));
            case "rename" -> Files.move(saved, saved.resolveSibling("untrusted"));
            default -> Files.writeString(manifest, raw.replace(OPTIONS, fault));
        }
        var before = snapshot(temp);
        assertNull(files.lastImport(ENV).plan());
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, true, ENV).status());
        assertEquals(before, snapshot(temp));
        assertEquals(BEFORE, Files.readString(first.resolve(OPTIONS)));
    }

    @ParameterizedTest
    @DisabledOnOs(OS.WINDOWS)
    @ValueSource(strings = {"options", "backup", "manifest", "directory", "parent"})
    void neverFollowsLinksEvenToIdenticalBytes(String link) throws IOException {
        Path saved = apply(files);
        var plan = files.lastImport(ENV).plan();
        Path path = switch (link) {
            case "options" -> options;
            case "backup" -> saved.resolve(OPTIONS);
            case "manifest" -> saved.resolve("manifest.json");
            case "directory" -> saved;
            default -> saved.getParent();
        };
        Files.createSymbolicLink(path, Files.move(path, temp.resolve("outside")));
        var before = snapshot(temp);
        assertNull(files.lastImport(ENV).plan());
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, true, ENV).status());
        assertEquals(before, snapshot(temp));
    }

    @Test
    void twoInstancesShareOnlyTheLibraryAndCannotExchangePlans() throws IOException {
        Path other = temp.resolve("second");
        var second = instance(other);
        apply(files);
        apply(second);
        var tree = snapshot(temp);
        assertEquals(NOT_WRITTEN, ImportService.restore(second, files.lastImport(ENV).plan(), true, ENV).status());
        assertEquals(tree, snapshot(temp));
        var otherBefore = snapshot(other);
        var shared = snapshot(source.getParent());
        var config = snapshot(game.resolve("config"));
        assertEquals(SUCCESS, ImportService.restore(files, files.lastImport(ENV).plan(), false, ENV).status());
        assertEquals(BEFORE, Files.readString(options));
        assertEquals(AFTER, Files.readString(other.resolve(OPTIONS)));
        assertNotNull(second.lastImport(ENV).plan());
        assertEquals(otherBefore, snapshot(other));
        assertEquals(shared, snapshot(source.getParent()));
        assertEquals(config, snapshot(game.resolve("config")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"backup", "move", "after-move", "commit"})
    void failedUndoPreservesRecoveryPointAndCanBeRetried(String fault) throws IOException {
        Path saved = apply(files);
        var pristine = snapshot(saved);
        String edited = AFTER + "\n# local";
        Files.writeString(options, edited);
        var plan = files.lastImport(ENV).plan();
        var result = plan.execute(new ImportTransaction(game, plan.changes(), ENV) {
            int moves;
            @Override void copy(Change change, Path target) throws IOException {
                super.copy(change, target);
                if (fault.equals("backup")) {
                    Files.writeString(target, "corrupt");
                }
            }
            @Override void move(Path temp, Path target) throws IOException {
                if (++moves == 1 && fault.equals("move")) {
                    throw new IOException("move");
                }
                super.move(temp, target);
                if (moves == 1 && fault.equals("after-move")) {
                    throw new IOException("after-move");
                }
            }
            @Override void record(String status) throws IOException {
                if (status.equals("SUCCESS") && fault.equals("commit")) {
                    throw new IOException("commit");
                }
                super.record(status);
            }
        });
        boolean moved = fault.equals("after-move") || fault.equals("commit");
        assertEquals(moved ? ROLLED_BACK : NOT_WRITTEN, result.status(), result::detail);
        assertEquals(moved ? RESTORED : ORIGINAL, result.files().get(OPTIONS));
        assertFalse(result.successful());
        assertEquals(edited, Files.readString(options));
        assertEquals(pristine, snapshot(saved));
        assertTrue(files.pendingImport().isEmpty());
        var retry = files.lastImport(ENV);
        assertTrue(retry.summary().contains(saved.toString()));
        assertTrue(retry.plan().conflict());
        assertTrue(ImportService.restore(files, retry.plan(), true, ENV).successful());
        assertEquals(BEFORE, Files.readString(options));
    }

    @ParameterizedTest
    @ValueSource(strings = {"target", "source", "manifest", "active"})
    void rechecksBothBackupsManifestAndCurrentFileBeforeMove(String changed) throws IOException {
        Path saved = apply(files);
        var plan = files.lastImport(ENV).plan();
        var result = plan.execute(new ImportTransaction(game, plan.changes(), ENV) {
            Path protection;
            @Override void copy(Change change, Path target) throws IOException {
                super.copy(change, target);
                protection = target;
            }
            @Override void stage(Path temp, String content) throws IOException {
                super.stage(temp, content);
                switch (changed) {
                    case "target" -> Files.writeString(options, "external");
                    case "source" -> Files.writeString(saved.resolve(OPTIONS), "broken");
                    case "manifest" -> Files.writeString(saved.resolve("manifest.json"), "{}");
                    case "active" -> Files.writeString(protection, "broken");
                }
            }
            @Override void move(Path temp, Path target) {
                fail("不可替换 " + target);
            }
        });
        assertEquals(NOT_WRITTEN, result.status(), result::detail);
        assertEquals(changed.equals("target") ? "external" : AFTER, Files.readString(options));
        assertFalse(files.lastImport(ENV).summary().contains("已撤销"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void failedRollbackKeepsBothCopiesAndBlocksFurtherWrites(boolean external) throws IOException {
        Path saved = apply(files);
        var plan = files.lastImport(ENV).plan();
        var result = plan.execute(new ImportTransaction(game, plan.changes(), ENV) {
            int moves;
            @Override void move(Path temp, Path target) throws IOException {
                if (++moves == 2) {
                    throw new IOException("rollback");
                }
                super.move(temp, target);
                if (external) {
                    Files.writeString(target, "external");
                }
                throw new IOException("after-move");
            }
        });
        assertEquals(INCOMPLETE, result.status());
        assertEquals(external ? CONFLICT : FAILED, result.files().get(OPTIONS));
        assertTrue(result.detail().contains(OPTIONS));
        assertEquals(external ? "external" : BEFORE, Files.readString(options));
        assertEquals(BEFORE, Files.readString(saved.resolve(OPTIONS)));
        assertEquals(AFTER, Files.readString(result.backup().resolve(OPTIONS)));
        var before = snapshot(temp);
        String pending = files.pendingImport().orElseThrow();
        assertTrue(pending.contains(result.backup().toString()));
        assertTrue(pending.contains(external ? "冲突或无法读取" : "与撤销后内容一致"));
        assertTrue(pending.contains("另存当前文件"));
        assertNull(files.lastImport(ENV).plan());
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, true, ENV).status());
        assertThrows(IOException.class, () -> files.apply(files.load("日常")));
        assertEquals(before, snapshot(temp));
    }

    private static class Interrupted extends Error {}

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void interruptedUndoIsNeverCountedAsSuccess(boolean moved) throws IOException {
        var saved = apply(files);
        var plan = files.lastImport(ENV).plan();
        var transaction = new ImportTransaction(game, plan.changes(), ENV) {
            @Override void move(Path temp, Path target) throws IOException {
                if (moved) {
                    super.move(temp, target);
                }
                throw new Interrupted();
            }
        };
        assertThrows(Interrupted.class, () -> plan.execute(transaction));
        var before = snapshot(temp);
        var reopened = new ProfileFiles(source.getParent(), game);
        var pending = reopened.pendingImport().orElseThrow();
        assertTrue(pending.contains("未完成的撤销"));
        assertTrue(pending.contains(moved ? "与撤销后内容一致" : "与原件一致"));
        assertNull(reopened.lastImport(ENV).plan());
        assertEquals(BEFORE, Files.readString(saved.resolve(OPTIONS)));
        assertEquals(moved ? BEFORE : AFTER, Files.readString(options));
        assertEquals(before, snapshot(temp));
    }

    @Test
    void validManifestEditAfterReviewStillInvalidatesPlan() throws IOException {
        var saved = apply(files);
        var plan = files.lastImport(ENV).plan();
        Path manifest = saved.resolve("manifest.json");
        Files.writeString(manifest, Files.readString(manifest).replace("日常", "其他"));
        assertNotNull(files.lastImport(ENV).plan());
        var before = snapshot(temp);
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, true, ENV).status());
        assertEquals(before, snapshot(temp));
    }

    @Test
    void transactionRequiresTheExactSetAndDigestOfOriginals() throws IOException {
        apply(files);
        var plan = files.lastImport(ENV).plan();
        var before = snapshot(temp);
        for (String target : List.of("config/other.json", OPTIONS)) {
            var wrong = new ImportTransaction.Change(target, AFTER, "unrelated", text -> {});
            assertEquals(NOT_WRITTEN, plan.execute(new ImportTransaction(game, List.of(wrong), ENV)).status());
        }
        assertEquals(before, snapshot(temp));
    }

    @Test
    void unlinkedSuccessMarkerRequiresManualInspection() throws IOException {
        Path saved = apply(files);
        var result = ImportService.restore(files, files.lastImport(ENV).plan(), false, ENV);
        Path manifest = result.backup().resolve("manifest.json");
        Files.writeString(manifest, Files.readString(manifest).replace(saved.getFileName().toString(), "../outside"));
        assertTrue(files.pendingImport().isPresent());
        assertNull(files.lastImport(ENV).plan());
        assertEquals(BEFORE, Files.readString(options));
    }
}
