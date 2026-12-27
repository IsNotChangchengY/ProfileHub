package org.profilehub.importer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.importer.ImportTransaction.Change;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.ImportResult.FileState.*;
import static org.profilehub.importer.ImportResult.Status.*;

/** 使用实际白名单路径和测试校验器，独立注入跨文件事务故障。 */
class ImportTransactionTest {
    private static final ImportEnvironment ENV = new ImportEnvironment("1.21.5", "fabric", Set.of(), 32, 32, java.util.Map.of());
    private static final String FIRST = "options.txt";
    private static final String SECOND = "config/modmenu.json";
    private static final Change OPTIONS = new Change(FIRST, "# 中文\r\nlang:en_us\r", "# 中文\r\nlang:zh_cn\r",
            text -> assertEquals(1, ProfileReader.options(text).values(List.of("lang")).size()));
    private static final Change EXTRA = new Change(SECOND, "{\"flag\":false}", "{\"flag\":true}",
            text -> {
                if (!text.equals("{\"flag\":true}")) {
                    throw new IOException("invalid");
                }
            });
    private static final List<Change> CHANGES = List.of(OPTIONS, EXTRA);

    @TempDir Path game;
    private Path first;
    private Path second;
    private Path root;

    @BeforeEach
    void setup() throws IOException {
        Files.createDirectory(game.resolve("config"));
        first = Files.writeString(game.resolve(FIRST), OPTIONS.before());
        second = Files.writeString(game.resolve(SECOND), EXTRA.before());
        root = game.resolve("profilehub/backups");
    }

    private ImportResult run(ImportTransaction transaction) {
        return transaction.run("测试", 2, 0, 0, () -> {});
    }

    private void unchanged() throws IOException {
        assertEquals(OPTIONS.before(), Files.readString(first));
        assertEquals(EXTRA.before(), Files.readString(second));
        try (var paths = Files.walk(game)) {
            assertFalse(paths.anyMatch(p -> p.getFileName().toString().endsWith(".tmp")));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"copy", "backup", "stage", "manifest", "parse", "move"})
    void abortsBeforeFirstReplacementAndKeepsEarlierRecoveryPoint(String failure) throws IOException {
        var prior = run(new ImportTransaction(game, CHANGES, ENV));
        assertTrue(prior.successful());
        Path manifest = prior.backup().resolve("manifest.json");
        String original = Files.readString(manifest);
        setupOriginals();
        var changes = failure.equals("parse") ? List.of(OPTIONS,
                new Change(SECOND, EXTRA.before(), "{", EXTRA.validator())) : CHANGES;
        var result = run(new ImportTransaction(game, changes, ENV) {
            @Override void copy(Change change, Path saved) throws IOException {
                if (change == EXTRA && failure.equals("copy")) {
                    throw new IOException("copy");
                }
                super.copy(change, saved);
                if (change == EXTRA && failure.equals("backup")) {
                    Files.writeString(saved, "corrupt");
                }
            }
            @Override void stage(Path temp, String text) throws IOException {
                super.stage(temp, failure.equals("stage") && text.equals(EXTRA.after()) ? "{" : text);
            }
            @Override void record(String status) throws IOException {
                if (failure.equals("manifest") && status.equals("PREPARED")) {
                    throw new IOException("manifest");
                }
                super.record(status);
            }
            @Override void move(Path temp, Path target) throws IOException {
                if (failure.equals("move")) {
                    throw new IOException("move");
                }
                fail("不可替换 " + target);
            }
        });
        assertEquals(NOT_WRITTEN, result.status(), result::detail);
        assertEquals(original, Files.readString(manifest));
        assertEquals(OPTIONS.before(), Files.readString(prior.backup().resolve(FIRST)));
        assertEquals(EXTRA.before(), Files.readString(prior.backup().resolve(SECOND)));
        unchanged();
    }

    private void setupOriginals() throws IOException {
        Files.writeString(first, OPTIONS.before());
        Files.writeString(second, EXTRA.before());
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void directoryMustBeWritableBeforeCreatingAnyBackup() throws IOException {
        var parent = second.getParent();
        var permissions = Files.getPosixFilePermissions(parent);
        Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            if (!Files.isWritable(parent)) {
                assertEquals(NOT_WRITTEN, run(new ImportTransaction(game, CHANGES, ENV)).status());
                assertFalse(Files.exists(root));
                unchanged();
            }
        } finally {
            Files.setPosixFilePermissions(parent, permissions);
        }
    }

    @Test
    void rechecksEveryOriginalAfterStagingBeforeMovingAnyFile() throws IOException {
        var result = run(new ImportTransaction(game, CHANGES, ENV) {
            @Override void stage(Path temp, String text) throws IOException {
                super.stage(temp, text);
                Files.writeString(second, "external");
            }
            @Override void move(Path temp, Path target) {
                fail("不可替换 " + target);
            }
        });
        assertEquals(NOT_WRITTEN, result.status());
        assertEquals(OPTIONS.before(), Files.readString(first));
        assertEquals("external", Files.readString(second));
    }

    @Test
    void rechecksSourceBeforeReplacement() throws IOException {
        var result = new ImportTransaction(game, CHANGES, ENV).run("测试", 2, 0, 0,
                () -> { throw new IOException("source changed"); });
        assertEquals(NOT_WRITTEN, result.status());
        unchanged();
    }

    @ParameterizedTest
    @ValueSource(strings = {"before", "after", "final"})
    void restoresInReverseOrderEvenIfTheMoveThrewAfterChangingTheFile(String failAt) throws IOException {
        var moves = new ArrayList<Path>();
        var result = run(new ImportTransaction(game, CHANGES, ENV) {
            @Override void move(Path temp, Path target) throws IOException {
                moves.add(target);
                if (moves.size() == 2 && failAt.equals("before")) {
                    throw new IOException("second");
                }
                super.move(temp, target);
                if (moves.size() == 2 && failAt.equals("after")) {
                    throw new IOException("second");
                }
            }
            @Override void record(String status) throws IOException {
                if (failAt.equals("final") && status.equals("SUCCESS")) {
                    throw new IOException("final");
                }
                super.record(status);
            }
        });
        assertEquals(ROLLED_BACK, result.status(), result::detail);
        assertFalse(result.successful());
        assertEquals(RESTORED, result.files().get(FIRST));
        assertEquals(failAt.equals("before") ? ORIGINAL : RESTORED, result.files().get(SECOND));
        assertEquals(failAt.equals("before") ? List.of(first, second, first)
                : List.of(first, second, second, first), moves);
        unchanged();
        assertTrue(BackupManifest.pending(game, Set.of(FIRST, SECOND)).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"conflict", "rollback", "damaged"})
    void incompleteRollbackReportsFileAndPreservesBackup(String fault) throws IOException {
        var result = run(new ImportTransaction(game, CHANGES, ENV) {
            int moves;
            @Override void move(Path temp, Path target) throws IOException {
                if (++moves == 2) {
                    if (fault.equals("conflict")) {
                        Files.writeString(first, "external");
                    }
                    if (fault.equals("damaged")) {
                        try (var dirs = Files.list(root)) {
                            Files.writeString(dirs.findFirst().orElseThrow().resolve(FIRST), "damaged");
                        }
                    }
                    throw new IOException("second");
                }
                if (moves == 3) {
                    throw new IOException("rollback");
                }
                super.move(temp, target);
            }
        });
        assertEquals(INCOMPLETE, result.status());
        assertTrue(result.detail().contains(FIRST));
        assertFalse(result.successful());
        assertEquals(fault.equals("conflict") ? CONFLICT : FAILED, result.files().get(FIRST));
        assertEquals(fault.equals("conflict") ? "external" : OPTIONS.after(), Files.readString(first));
        assertEquals(EXTRA.before(), Files.readString(second));
        assertEquals(EXTRA.before(), Files.readString(result.backup().resolve(SECOND)));
        var notice = BackupManifest.pending(game, Set.of(FIRST, SECOND)).orElseThrow();
        assertTrue(notice.contains(result.backup().toString()));
        assertTrue(notice.contains(switch (fault) {
            case "conflict" -> "冲突或无法读取";
            case "damaged" -> "备份缺失或损坏";
            default -> "与导入后内容一致";
        }));
        assertEquals(NOT_WRITTEN, run(new ImportTransaction(game, CHANGES, ENV)).status());
    }

    private static class Interrupted extends Error {}

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void interruptedImportIsInspectedFromDiskNeverPromotedOrDeleted(int stopAfter) throws IOException {
        var transaction = new ImportTransaction(game, CHANGES, ENV) {
            int moves;
            @Override void record(String status) throws IOException {
                super.record(status);
                if (stopAfter == 0 && status.equals("PREPARED")) {
                    throw new Interrupted();
                }
            }
            @Override void move(Path temp, Path target) throws IOException {
                super.move(temp, target);
                if (++moves == stopAfter) {
                    throw new Interrupted(); // 磁盘已改，进度尚未来得及记入清单。
                }
            }
        };
        assertThrows(Interrupted.class, () -> run(transaction));
        Path folder;
        try (var dirs = Files.list(root)) {
            folder = dirs.findFirst().orElseThrow();
        }
        String manifest = Files.readString(folder.resolve("manifest.json"));
        assertFalse(manifest.contains("SUCCESS"));
        var notice = BackupManifest.pending(game, Set.of(FIRST, SECOND)).orElseThrow();
        assertTrue(notice.contains(FIRST + "：" + (stopAfter >= 1 ? "与导入后内容一致" : "与原件一致")));
        assertTrue(notice.contains(SECOND + "：" + (stopAfter >= 2 ? "与导入后内容一致" : "与原件一致")));
        assertEquals(NOT_WRITTEN, run(new ImportTransaction(game, CHANGES, ENV)).status());
        assertEquals(manifest, Files.readString(folder.resolve("manifest.json")));
        assertEquals(stopAfter >= 1 ? OPTIONS.after() : OPTIONS.before(), Files.readString(first));
        assertEquals(stopAfter >= 2 ? EXTRA.after() : EXTRA.before(), Files.readString(second));
    }
}
