package org.profilehub.importer;

import org.profilehub.importer.ImportResult.FileState;
import org.profilehub.importer.ImportResult.Status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.profilehub.importer.ImportFiles.*;
import static org.profilehub.importer.ImportResult.FileState.*;

/** 仅由可信适配器提供文件及核验方法。包内测试可以在复制、准备、替换和记录边界注入故障。 */
class ImportTransaction {
    interface Validator {
        void verify(String text) throws IOException;
    }

    interface SourceCheck {
        void verify() throws IOException;
    }

    record Change(String path, String before, String after, Validator validator) {
        Change {
            if (!path.matches("options\\.txt|config/[a-z0-9_-]+\\.json")) {
                throw new IllegalArgumentException("无效的导入目标：" + path);
            }
        }

        void verify(Path file) throws IOException {
            String text = read(file);
            if (!after.equals(text)) {
                throw new IOException("内容核验失败：" + file);
            }
            validator.verify(text);
        }
    }

    private final Path game;
    private final String platform;
    private final ImportEnvironment environment;
    private final List<Change> changes;
    private final Map<String, FileState> states = new LinkedHashMap<>();
    private final Map<Change, Path> staged = new LinkedHashMap<>();
    private final List<Change> attempted = new ArrayList<>();
    private Path backup;
    private BackupManifest manifest;

    ImportTransaction(Path game, List<Change> changes, ImportEnvironment environment) {
        this.environment = environment;
        this.game = game.toAbsolutePath().normalize();
        this.changes = List.copyOf(changes);
        platform = changes.stream().anyMatch(c -> !c.path.equals(ImportService.OPTIONS)) ? environment.loader() : null;
        for (var change : changes) {
            if (states.put(change.path, ORIGINAL) != null) {
                throw new IllegalArgumentException("重复目标：" + change.path);
            }
        }
    }

    ImportResult run(String name, int selected, int kept, int skipped, SourceCheck source) {
        return run(name, selected, kept, skipped, source, null);
    }

    ImportResult undo(BackupManifest original) {
        if (!environment.knownTarget() || !environment.minecraftVersion().equals(original.minecraftVersion())
                || !states.keySet().equals(original.files().keySet()) || !java.util.Objects.equals(platform, original.platform())) {
            return ImportResult.rejected("撤销目标与原件摘要不符。");
        }
        SourceCheck checkOriginals = () -> {
            for (var change : changes) {
                original.checkUndo(game, change.path, change.before, change.after);
            }
        };
        try {
            checkOriginals.verify();
        } catch (IOException e) {
            return ImportResult.rejected(e.getMessage());
        }
        return run(original.profile(), original.selected(), original.kept(), original.skipped(), checkOriginals, original);
    }

    private ImportResult run(String name, int selected, int kept, int skipped, SourceCheck source, BackupManifest undo) {
        if (!environment.knownTarget() || changes.isEmpty() || !ImportService.TARGETS.containsAll(states.keySet()) || selected < changes.size()
                || (undo == null && changes.stream().anyMatch(c -> c.before.equals(c.after)))) {
            return ImportResult.rejected("无效的写入计划。");
        }
        for (var adapter : ModAdapter.values()) {
            if (states.containsKey(adapter.file) && !adapter.supportsPlatform(platform)) {
                return ImportResult.rejected("未验证的模组平台：" + adapter.file);
            }
        }
        var history = BackupManifest.scan(game, ImportService.TARGETS, null);
        if (history.problem() != null) {
            return ImportResult.rejected(history.problem());
        }
        if (undo != null && (!undo.equals(history.latest()) || undo.undoOf() != null)) {
            return ImportResult.rejected("上次导入已变化，请重新核对。");
        }
        try {
            for (var change : changes) {
                preflight(change);
            }
            Instant started = Instant.now();
            if (history.latest() != null) {
                Instant previous = Instant.parse(history.latest().time());
                if (!started.isAfter(previous)) {
                    started = previous.plusNanos(1);
                }
            }
            Path root = child(child(game, "profilehub"), "backups");
            backup = Files.createDirectory(root.resolve(started.toEpochMilli() + "-" + UUID.randomUUID()));
            manifest = new BackupManifest(hash(game.toString()), backup.getFileName().toString(), started.toString(),
                    undo == null ? "IMPORT" : "UNDO", name, selected, kept, skipped, "PREPARING", Map.of(),
                    undo == null ? null : undo.id(), platform, environment.minecraftVersion());
            record("PREPARING");
            for (var change : changes) {
                Path saved = backup.resolve(change.path);
                if (!saved.getParent().equals(backup)) {
                    child(backup, "config");
                }
                copy(change, saved);
                check(saved, change.before);
            }
            record("PREPARED");
            for (var change : changes) {
                if (change.before.equals(change.after)) {
                    continue; // 部分目标已自行恢复，仍保护并核对它，但不替换。
                }
                Path temp = temporary(game.resolve(change.path));
                stage(temp, change.after);
                staged.put(change, temp);
                change.verify(temp);
            }
            // 任一原件、备份或临时文件发生变化，都不能开始替换。
            record("WRITING");
            verifyBackups();
            for (var change : changes) {
                preflight(change);
            }
            for (var change : changes) {
                if (!staged.containsKey(change)) {
                    continue;
                }
                Path temp = staged.get(change);
                checkHistory(history);
                source.verify();
                change.verify(temp);
                check(backup.resolve(change.path), change.before);
                manifest.checkSaved(backup);
                preflight(change);
                // 移动也可能在文件已被替换后才报错。恢复时按实际内容判断。
                attempted.add(change);
                Path target = game.resolve(change.path);
                move(temp, target);
                change.verify(target);
                states.put(change.path, REPLACED);
                record("WRITING");
            }
            checkHistory(history);
            if (undo != null) {
                source.verify();
            }
            verifyBackups();
            for (var change : changes) {
                change.verify(game.resolve(change.path));
            }
            record("SUCCESS");
            return new ImportResult(Status.SUCCESS, backup, "", states);
        } catch (IOException | RuntimeException e) {
            return fail(e);
        } finally {
            for (Path temp : staged.values()) {
                try {
                    discard(temp);
                } catch (IOException ignored) {
                    // 不跟随已变更的目录，也不让清理错误掩盖原件的实际恢复状态。
                }
            }
        }
    }

    private void checkHistory(BackupManifest.History expected) throws IOException {
        if (!expected.equals(BackupManifest.scan(game, ImportService.TARGETS, backup))) {
            throw new IOException("备份记录已变化，请重新核对。");
        }
    }

    private void preflight(Change change) throws IOException {
        Path target = game.resolve(change.path);
        check(target, change.before);
        if (!change.before.equals(change.after) && (!Files.isWritable(target) || !Files.isWritable(target.getParent()))) {
            throw new IOException("无写入权限：" + target);
        }
    }

    private void verifyBackups() throws IOException {
        for (var change : changes) {
            check(backup.resolve(change.path), change.before);
        }
    }

    void copy(Change change, Path saved) throws IOException {
        create(saved, read(game.resolve(change.path)));
    }

    void stage(Path temp, String text) throws IOException {
        create(temp, text);
    }

    void move(Path temp, Path target) throws IOException {
        if (!Files.isRegularFile(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("替换目标已消失或类型变化：" + target);
        }
        replace(temp, target);
    }

    void record(String status) throws IOException {
        var entries = new LinkedHashMap<String, BackupManifest.Entry>();
        for (var change : changes) {
            entries.put(change.path, new BackupManifest.Entry(true, hash(change.before), hash(change.after),
                    states.get(change.path)));
        }
        if (!manifest.files().isEmpty()) {
            manifest.checkSaved(backup);
        }
        var next = new BackupManifest(manifest.instance(), manifest.id(), manifest.time(), manifest.operation(),
                manifest.profile(), manifest.selected(), manifest.kept(), manifest.skipped(), status, entries,
                manifest.undoOf(), platform, manifest.minecraftVersion());
        next.save(backup);
        manifest = next;
    }

    private ImportResult fail(Exception cause) {
        StringBuilder detail = new StringBuilder("操作失败：").append(cause.getMessage());
        Status status = Status.NOT_WRITTEN;
        for (var change : attempted.reversed()) {
            try {
                FileState state = restore(change);
                states.put(change.path, state);
                if (state == CONFLICT) {
                    detail.append("\n").append(change.path).append(" 已有外部修改，未覆盖。");
                    status = Status.INCOMPLETE;
                } else if (state == RESTORED && status != Status.INCOMPLETE) {
                    status = Status.ROLLED_BACK;
                }
            } catch (IOException | RuntimeException e) {
                states.put(change.path, FAILED);
                status = Status.INCOMPLETE;
                detail.append("\n未恢复 ").append(change.path).append("：").append(e.getMessage());
            }
        }
        if (manifest != null) {
            try {
                record(status.name());
            } catch (IOException | RuntimeException e) {
                detail.append("\n清单未能更新，请检查备份目录：").append(e.getMessage());
            }
        }
        return new ImportResult(status, backup, detail.toString(), states);
    }

    private FileState restore(Change change) throws IOException {
        Path target = game.resolve(change.path);
        String current = read(target);
        if (change.before.equals(current)) {
            return states.get(change.path) == REPLACED ? RESTORED : ORIGINAL;
        }
        if (!change.after.equals(current)) {
            return CONFLICT;
        }
        Path saved = backup.resolve(change.path);
        check(saved, change.before);
        Path temp = temporary(target);
        create(temp, change.before);
        try {
            check(temp, change.before);
            check(target, change.after);
            move(temp, target);
            check(target, change.before);
            return RESTORED;
        } finally {
            discard(temp);
        }
    }
}
