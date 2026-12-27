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
import java.util.TreeMap;
import java.util.UUID;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.profilehub.importer.ImportFiles.*;

/** 每次导入使用独立清单。启动检查只读，不根据推测的写入进度覆盖文件或提升为成功。 */
record BackupManifest(String instance, String id, String time, String operation, String profile,
                      int selected, int kept, int skipped, String status, Map<String, Entry> files, String undoOf,
                      String platform, String minecraftVersion) {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();
    private static final String NAME = "manifest.json";

    record Entry(boolean existed, String before, String after, FileState state) {}

    Path folder(Path game) {
        return game.resolve("profilehub/backups").resolve(id);
    }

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
        return Optional.ofNullable(scan(game, allowed, null).problem());
    }

    // 成功撤销的清单本身就是原导入的撤销标记。两份历史原件均不改写，失败记录不消费恢复点。
    record History(BackupManifest latest, String problem) {}

    static History scan(Path game, Set<String> allowed, Path active) {
        Path root = game.toAbsolutePath().normalize();
        Path folder = root.resolve("profilehub");
        try {
            directory(root);
            if (Files.notExists(folder, NOFOLLOW_LINKS)) {
                return new History(null, null);
            }
            directory(folder);
            folder = folder.resolve("backups");
            if (Files.notExists(folder, NOFOLLOW_LINKS)) {
                return new History(null, null);
            }
            directory(folder);
            var successes = new TreeMap<Instant, BackupManifest>();
            try (var children = Files.list(folder)) {
                for (Path path : children.sorted().toList()) {
                    if (path.equals(active)) {
                        continue; // 正在执行的事务单独核对自身清单。
                    }
                    folder = path;
                    directory(path);
                    String raw = read(path.resolve(NAME));
                    BackupManifest manifest = JSON.fromJson(raw, BackupManifest.class);
                    if (manifest == null || !JSON.toJson(manifest).equals(raw)) {
                        throw new IOException("清单格式不符");
                    }
                    manifest.validate(root, path, allowed);
                    if (!Set.of("SUCCESS", "NOT_WRITTEN", "ROLLED_BACK").contains(manifest.status)) {
                        return new History(null, manifest.inspect(root, path));
                    }
                    if ("SUCCESS".equals(manifest.status) && successes.put(Instant.parse(manifest.time), manifest) != null) {
                        throw new IOException("无法区分同一时间的成功记录");
                    }
                }
            }
            BackupManifest latest = null;
            for (BackupManifest next : successes.values()) {
                if (next.undoOf != null && !next.reverses(latest, root)) {
                    throw new IOException("撤销记录与上次导入不符：" + next.id);
                }
                latest = next;
            }
            return new History(latest, null);
        } catch (IOException | RuntimeException e) {
            return new History(null, "无法核实导入记录，请先检查目录、链接和清单。\n" + folder + "\n" + e.getMessage());
        }
    }

    void checkUndo(Path game, String name, String current, String restored) throws IOException {
        String original = read(folder(game).resolve(name));
        if (!hash(original).equals(files.get(name).before)) {
            throw new IOException(name + " 原备份已变化");
        }
        String expected = ImportService.OPTIONS.equals(name) ? original
                : ModAdapter.forFile(name).restore(original, current, null);
        if (!expected.equals(restored)) {
            throw new IOException(name + " 撤销内容不符");
        }
    }

    private boolean reverses(BackupManifest previous, Path game) throws IOException {
        boolean linked = previous != null && previous.undoOf == null && undoOf.equals(previous.id)
                && profile.equals(previous.profile) && selected == previous.selected
                && kept == previous.kept && skipped == previous.skipped
                && java.util.Objects.equals(platform, previous.platform)
                && java.util.Objects.equals(minecraftVersion, previous.minecraftVersion)
                && files.keySet().equals(previous.files.keySet());
        if (!linked) {
            return false;
        }
        for (String name : files.keySet()) {
            Entry entry = files.get(name);
            if (entry.after.equals(previous.files.get(name).before)) {
                continue;
            }
            if (ImportService.OPTIONS.equals(name)) {
                return false;
            }
            // 模组撤销须保留后续无关修改，结果可能和最初原件不同。核对双份备份后重算单叶合并。
            String current = read(folder(game).resolve(name));
            String original = read(previous.folder(game).resolve(name));
            if (!hash(current).equals(entry.before) || !hash(original).equals(previous.files.get(name).before)
                    || !hash(ModAdapter.forFile(name).restore(original, current, null)).equals(entry.after)) {
                return false;
            }
        }
        return true;
    }

    private void validate(Path root, Path folder, Set<String> allowed) throws IOException {
        String prefix = Instant.parse(time).toEpochMilli() + "-";
        if (!hash(root.toString()).equals(instance) || !folder.getFileName().toString().equals(id)
                || !id.startsWith(prefix) || !id.equals(prefix + UUID.fromString(id.substring(prefix.length())))
                || !(undoOf == null ? "IMPORT" : "UNDO").equals(operation)
                || (minecraftVersion != null && !minecraftVersion.matches("[0-9]+(?:\\.[0-9]+){1,2}"))
                || profile.isBlank() || profile.chars().anyMatch(Character::isISOControl)
                || selected < 1 || kept < 0 || skipped < 0
                || files.isEmpty() || !allowed.containsAll(files.keySet())) {
            throw new IOException("清单归属或路径无效");
        }
        // SI-3/4 的清单不含平台信息，绝不能通过替换文件名将其变成模组恢复点。
        boolean mod = false;
        for (var adapter : ModAdapter.values()) {
            if (files.containsKey(adapter.file)) {
                mod = true;
                if (!adapter.supportsPlatform(platform)) {
                    throw new IOException("模组目标与平台不符：" + adapter.file);
                }
            }
        }
        if ((!mod && platform != null) || selected < files.size()) {
            throw new IOException("清单目标与选择不符");
        }
        for (var entry : files.values()) {
            boolean unchanged = entry.before.equals(entry.after);
            if ((unchanged && (undoOf == null || entry.state != FileState.ORIGINAL))
                    || ("SUCCESS".equals(status) && !unchanged && entry.state != FileState.REPLACED)
                    || ("NOT_WRITTEN".equals(status) && entry.state != FileState.ORIGINAL)
                    || ("ROLLED_BACK".equals(status) && entry.state != FileState.RESTORED && entry.state != FileState.ORIGINAL)
                    || !entry.existed || entry.state == null || !entry.before.matches("[0-9a-f]{64}")
                    || !entry.after.matches("[0-9a-f]{64}")) {
                throw new IOException("清单文件记录无效");
            }
        }
    }

    private String inspect(Path root, Path folder) {
        var report = new StringBuilder("发现未完成的").append(undoOf == null ? "导入" : "撤销")
                .append("，已暂停加载。备份目录：\n").append(folder);
        files.forEach((name, entry) -> {
            report.append("\n").append(name).append("：");
            String current = digest(root.resolve(name));
            if (entry.before.equals(current)) {
                report.append("与原件一致");
            } else if (entry.after.equals(current)) {
                report.append(undoOf == null ? "与导入后内容一致" : "与撤销后内容一致");
            } else {
                report.append("冲突或无法读取");
            }
            report.append(entry.before.equals(digest(folder.resolve(name))) ? "，备份已核对" : "，备份缺失或损坏");
        });
        return report + "\n请先退出游戏，另存当前文件。核对游戏版本和原件，版本不明或不同时不要整份恢复，"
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
