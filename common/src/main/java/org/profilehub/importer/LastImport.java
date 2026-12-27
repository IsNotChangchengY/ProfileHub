package org.profilehub.importer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.profilehub.importer.ImportFiles.hash;
import static org.profilehub.importer.ImportFiles.read;
import static org.profilehub.importer.ImportService.OPTIONS;

/** 从本实例清单重建上次成功结果。没有可用原件时仍能查看原因，绝不改选更早的记录。 */
public record LastImport(String summary, Plan plan) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    public static LastImport inspect(Path gameDirectory, Path library, ImportEnvironment environment) {
        Path game = gameDirectory.toAbsolutePath().normalize();
        var history = BackupManifest.scan(game, ImportService.TARGETS, null);
        if (history.problem() != null) {
            return new LastImport(history.problem(), null);
        }
        var latest = history.latest();
        if (latest == null) {
            return new LastImport("本实例尚无成功的智能导入记录。", null);
        }
        Path folder = latest.folder(game);
        String version = latest.minecraftVersion() == null ? "未知" : latest.minecraftVersion();
        String title = "「" + latest.profile() + "」  " + TIME.format(Instant.parse(latest.time()))
                + "  Minecraft " + version;
        String targets = String.join("、", latest.files().keySet());
        if (latest.undoOf() != null) {
            return new LastImport(title + "\n已撤销上次导入，已恢复设置：" + targets + "。\n撤销前的备份：" + folder, null);
        }

        String result = title + "\n已修改 " + latest.selected() + " 项，保留 " + latest.kept() + " 项，跳过 "
                + latest.skipped() + " 项。\n涉及文件：" + targets + "\n导入前的备份：" + folder;
        // 旧清单没有游戏版本。即使文件摘要匹配或用户确认了冲突，也不能据此推断兼容。
        if (environment == null || !environment.knownTarget()
                || !environment.minecraftVersion().equals(latest.minecraftVersion())) {
            return new LastImport(result + "\n游戏版本不同或未知，无法撤销。请保留原件并手动核对。", null);
        }
        try {
            ImportService.checkLibrary(game, library);
            var changes = new ArrayList<ImportTransaction.Change>();
            var conflicts = new ArrayList<String>();
            for (var name : latest.files().keySet()) {
                var entry = latest.files().get(name);
                ModAdapter adapter = OPTIONS.equals(name) ? null : ModAdapter.forFile(name);
                if (adapter != null && (!adapter.supported(environment) || !latest.platform().equals(environment.loader()))) {
                    throw new IOException(name + " 模组缺席或平台、版本未经验证。");
                }
                String original = read(folder.resolve(name));
                if (!hash(original).equals(entry.before())) {
                    throw new IOException(name + " 备份损坏，请核对原件和清单。");
                }
                String current = read(game.resolve(name));
                if (adapter == null && (!environment.matchesOptions(ProfileReader.options(original))
                        || !environment.matchesOptions(ProfileReader.options(current)))) {
                    throw new IOException("选项文件的数据版本与当前游戏不符，禁止整份恢复。");
                }
                String restored = adapter == null ? original : adapter.restore(original, current, environment);
                if (!current.equals(restored) && !hash(current).equals(entry.after())) {
                    conflicts.add(name);
                }
                changes.add(new ImportTransaction.Change(name, current, restored, text ->
                        latest.checkUndo(game, name, current, text)));
            }
            if (changes.stream().allMatch(c -> c.before().equals(c.after()))) {
                return new LastImport(result + "\n当前设置已与导入前一致，无需覆盖。", null);
            }
            var plan = new Plan(game, latest, changes, !conflicts.isEmpty(), environment);
            String notice = plan.conflict()
                    ? "冲突文件：" + String.join("、", conflicts) + "。覆盖将丢失待恢复设置的后续修改。"
                    : "已核对原件和当前文件。";
            return new LastImport(notice + "\n" + result, plan);
        } catch (IOException | RuntimeException e) {
            return new LastImport(result + "\n无法撤销，请检查本地文件与备份。\n" + e.getMessage(), null);
        }
    }

    /** 确认只对这次展示的导入和当前文件有效。路径不来自用户配置或界面。 */
    public static final class Plan {
        private final Path game;
        private final BackupManifest source;
        private final List<ImportTransaction.Change> changes;
        private final boolean conflict;
        private final ImportEnvironment environment;
        private final AtomicBoolean consumed = new AtomicBoolean();

        private Plan(Path game, BackupManifest source, List<ImportTransaction.Change> changes, boolean conflict,
                     ImportEnvironment environment) {
            this.game = game;
            this.source = source;
            this.changes = List.copyOf(changes);
            this.conflict = conflict;
            this.environment = environment;
        }

        public boolean conflict() {
            return conflict;
        }

        boolean consume() {
            return consumed.compareAndSet(false, true);
        }

        boolean matches(Plan other) {
            if (other == null || !game.equals(other.game) || !source.equals(other.source)
                    || !Objects.equals(environment, other.environment)) {
                return false;
            }
            for (int i = 0; i < changes.size(); i++) {
                var expected = changes.get(i);
                var actual = other.changes.get(i);
                if (!expected.path().equals(actual.path()) || !expected.before().equals(actual.before())
                        || !expected.after().equals(actual.after())) {
                    return false;
                }
            }
            return true;
        }

        Path game() {
            return game;
        }

        List<ImportTransaction.Change> changes() {
            return changes;
        }

        ImportResult execute(ImportTransaction transaction) {
            return transaction.undo(source);
        }
    }
}
