package org.profilehub.importer;

import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/** 只开放原版和经过验证的模组适配器。来源、清单和界面均不能指定写入目标。 */
public final class ImportService {
    static final String OPTIONS = "options.txt";

    static final Set<String> TARGETS;

    static {
        var targets = new HashSet<>(Set.of(OPTIONS));
        for (var adapter : ModAdapter.values()) {
            targets.add(adapter.file);
        }
        TARGETS = Set.copyOf(targets);
    }

    private ImportService() {}

    public static String sourceHash(Path profile) throws IOException {
        return ImportFiles.hash(ImportFiles.read(profile));
    }

    public static void checkLibrary(Path game, Path library) throws IOException {
        game = game.toAbsolutePath().normalize();
        Path root = library.toAbsolutePath().normalize();
        if (root.startsWith(game.resolve("profilehub")) || root.equals(game.resolve("config"))) {
            throw new IOException("实例备份或模组配置目录与共享配置库重叠。");
        }
    }

    public static Optional<String> pending(Path game) {
        return BackupManifest.pending(game, TARGETS);
    }

    public static ImportResult restore(ProfileFiles files, LastImport.Plan plan, boolean overwrite) {
        return restore(files, plan, overwrite, null);
    }

    public static synchronized ImportResult restore(ProfileFiles files, LastImport.Plan plan, boolean overwrite,
                                                     ImportEnvironment environment) {
        if (plan == null || !plan.consume()) {
            return ImportResult.rejected("撤销计划已失效，请重新核对。");
        }
        if (plan.conflict() && !overwrite) {
            return ImportResult.rejected("本地文件有后续修改，未确认覆盖。");
        }
        try {
            LastImport current = files.lastImport(environment);
            if (!plan.matches(current.plan())) {
                return ImportResult.rejected("导入记录、备份或当前文件已变化，请重新确认。\n" + current.summary());
            }
            return plan.execute(new ImportTransaction(plan.game(), plan.changes(), plan.platform()));
        } catch (RuntimeException e) {
            return ImportResult.rejected("无法核验撤销计划：" + e.getMessage());
        }
    }

    public static synchronized ImportResult apply(ProfileFiles files, String name, ImportPlan plan,
                                                   ImportEnvironment environment) {
        if (!plan.consume()) {
            return ImportResult.rejected("该计划已失效，请重新预览。");
        }
        try {
            Comparison current = files.compare(name, environment);
            if (!plan.matches(current)) {
                return ImportResult.rejected("配置、实例文件或客户端能力已变化，请重新预览并确认。");
            }
            var snapshot = current.snapshot();
            Path game = snapshot.options().getParent();
            Path library = snapshot.profile().getParent();
            checkLibrary(game, library);
            int changed = 0;
            int skipped = 0;
            for (var row : current.differences()) {
                if (row.status() == DiffStatus.CHANGED) {
                    changed++;
                } else if (row.status() == DiffStatus.UNSUPPORTED) {
                    skipped++;
                }
            }
            var transaction = new ImportTransaction(game, plan.changes(), environment.loader());
            return transaction.run(name, plan.size(), changed - plan.size(), skipped, () -> {
                if (!sourceHash(snapshot.profile()).equals(current.sourceHash())) {
                    throw new IOException("来源配置已变化，请重新确认。");
                }
            });
        } catch (IOException | RuntimeException e) {
            return ImportResult.rejected("无法核验写入计划：" + e.getMessage());
        }
    }
}
