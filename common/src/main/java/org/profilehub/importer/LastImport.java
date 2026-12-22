package org.profilehub.importer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.profilehub.importer.ImportFiles.hash;
import static org.profilehub.importer.ImportFiles.read;
import static org.profilehub.importer.ImportService.OPTIONS;

/** 从本实例清单重建上次成功结果。没有可用原件时仍能查看原因，绝不改选更早的记录。 */
public record LastImport(String summary, Plan plan) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    public static LastImport inspect(Path gameDirectory, Path library) {
        Path game = gameDirectory.toAbsolutePath().normalize();
        var history = BackupManifest.scan(game, Set.of(OPTIONS), null);
        if (history.problem() != null) {
            return new LastImport(history.problem(), null);
        }
        var latest = history.latest();
        if (latest == null) {
            return new LastImport("本实例尚无成功的智能导入记录。", null);
        }
        Path folder = latest.folder(game);
        String title = "「" + latest.profile() + "」  " + TIME.format(Instant.parse(latest.time()));
        if (latest.undoOf() != null) {
            return new LastImport(title + "\n已撤销上次导入，已恢复原件 options.txt。\n撤销前的备份：" + folder, null);
        }

        String result = title + "\n已修改 " + latest.selected() + " 项，保留 " + latest.kept() + " 项，跳过 "
                + latest.skipped() + " 项。\n导入前的备份：" + folder;
        try {
            if (library.toAbsolutePath().normalize().startsWith(game.resolve("profilehub"))) {
                throw new IOException("实例备份目录与共享配置库重叠。");
            }
            String original = read(folder.resolve(OPTIONS));
            var entry = latest.files().get(OPTIONS);
            if (!hash(original).equals(entry.before())) {
                throw new IOException("options.txt 备份损坏，请核对原件和清单。");
            }
            String current = read(game.resolve(OPTIONS));
            if (current.equals(original)) {
                return new LastImport(result + "\n当前 options.txt 已与导入前的原件一致，无需覆盖。", null);
            }
            var plan = new Plan(game, latest, current, original);
            String notice = plan.conflict()
                    ? "冲突文件：options.txt。恢复整份原件会丢失导入后的修改。"
                    : "options.txt 原件和导入后内容均已核对。";
            return new LastImport(notice + "\n" + result, plan);
        } catch (IOException | RuntimeException e) {
            return new LastImport(result + "\n无法撤销，请检查本地文件与备份。\n" + e.getMessage(), null);
        }
    }

    /** 确认只对这次展示的导入和当前文件有效。路径不来自用户配置或界面。 */
    public static final class Plan {
        private final Path game;
        private final BackupManifest source;
        private final String current;
        private final String original;
        private final AtomicBoolean consumed = new AtomicBoolean();

        private Plan(Path game, BackupManifest source, String current, String original) {
            this.game = game;
            this.source = source;
            this.current = current;
            this.original = original;
        }

        public boolean conflict() {
            return !hash(current).equals(source.files().get(OPTIONS).after());
        }

        boolean consume() {
            return consumed.compareAndSet(false, true);
        }

        boolean matches(Plan other) {
            return other != null && game.equals(other.game) && source.equals(other.source)
                    && current.equals(other.current) && original.equals(other.original);
        }

        Path game() {
            return game;
        }

        ImportTransaction.Change change() {
            return new ImportTransaction.Change(OPTIONS, current, original, text -> {
                if (!hash(text).equals(source.files().get(OPTIONS).before())) {
                    throw new IOException("options.txt 与导入前摘要不符。");
                }
            });
        }

        ImportResult execute(ImportTransaction transaction) {
            return transaction.undo(source);
        }
    }
}
