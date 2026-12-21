package org.profilehub.importer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import org.profilehub.importer.ImportResult.FileState;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.profilehub.importer.ImportFiles.*;

/** 每次导入使用独立清单。启动检查只读，不根据推测的写入进度覆盖文件或提升为成功。 */
record BackupManifest(String instance, String id, String time, String operation, String profile,
                      int selected, int kept, int skipped, String status, Map<String, Entry> files) {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();
    private static final String NAME = "manifest.json";

    record Entry(boolean existed, String before, String after, FileState state) {}

    void checkSaved(Path folder) throws IOException {
        check(folder.resolve(NAME), JSON.toJson(this));
    }

    void save(Path folder) throws IOException {
        Path file = folder.resolve(NAME);
        Path temp = temporary(file);
        String text = JSON.toJson(this);
        create(temp, text);
        try {
            check(temp, text);
            replace(temp, file);
            checkSaved(folder);
        } finally {
            discard(temp);
        }
    }

    static Optional<String> pending(Path game, Set<String> allowed) {
        Path root = game.toAbsolutePath().normalize();
        Path folder = root.resolve("profilehub");
        try {
            directory(root);
            if (Files.notExists(folder, NOFOLLOW_LINKS)) {
                return Optional.empty();
            }
            directory(folder);
            folder = folder.resolve("backups");
            if (Files.notExists(folder, NOFOLLOW_LINKS)) {
                return Optional.empty();
            }
            directory(folder);
            try (var children = Files.list(folder)) {
                for (Path path : children.sorted().toList()) {
                    folder = path;
                    directory(path);
                    String raw = read(path.resolve(NAME));
                    BackupManifest manifest = JSON.fromJson(raw, BackupManifest.class);
                    if (manifest == null || !JSON.toJson(manifest).equals(raw)) {
                        throw new IOException("清单格式不符");
                    }
                    manifest.validate(root, path, allowed);
                    if (!Set.of("SUCCESS", "NOT_WRITTEN", "ROLLED_BACK").contains(manifest.status)) {
                        return Optional.of(manifest.inspect(root, path));
                    }
                }
            }
            return Optional.empty();
        } catch (IOException | RuntimeException e) {
            return Optional.of("无法核实导入记录，请先检查目录、链接和清单。\n" + folder + "\n" + e.getMessage());
        }
    }

    private void validate(Path root, Path folder, Set<String> allowed) throws IOException {
        if (!hash(root.toString()).equals(instance) || !folder.getFileName().toString().equals(id)
                || !"IMPORT".equals(operation) || profile.isBlank() || selected < 1 || kept < 0 || skipped < 0
                || files.isEmpty() || !allowed.containsAll(files.keySet())) {
            throw new IOException("清单归属或路径无效");
        }
        Instant.parse(time);
        for (var entry : files.values()) {
            if (("SUCCESS".equals(status) && entry.state != FileState.REPLACED)
                    || ("NOT_WRITTEN".equals(status) && entry.state != FileState.ORIGINAL)
                    || ("ROLLED_BACK".equals(status) && entry.state != FileState.RESTORED && entry.state != FileState.ORIGINAL)
                    || !entry.existed || entry.state == null || !entry.before.matches("[0-9a-f]{64}")
                    || !entry.after.matches("[0-9a-f]{64}") || entry.before.equals(entry.after)) {
                throw new IOException("清单文件记录无效");
            }
        }
    }

    private String inspect(Path root, Path folder) {
        var report = new StringBuilder("发现未完成的导入，已暂停加载。备份目录：\n").append(folder);
        files.forEach((name, entry) -> {
            report.append("\n").append(name).append("：");
            String current = digest(root.resolve(name));
            if (entry.before.equals(current)) {
                report.append("与原件一致");
            } else if (entry.after.equals(current)) {
                report.append("与导入后内容一致");
            } else {
                report.append("冲突或无法读取");
            }
            report.append(entry.before.equals(digest(folder.resolve(name))) ? "，备份已核对" : "，备份缺失或损坏");
        });
        return report + "\n请先退出游戏，另存当前文件。仅用核对过的备份按相对路径恢复，"
                + "冲突时先比对并保留后续修改。核实后将该次记录移出备份目录，再重新启动。";
    }

    private static String digest(Path file) {
        try {
            return hash(read(file));
        } catch (IOException e) {
            return "";
        }
    }
}
