package org.profilehub.importer;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 文件错误没有部分结果。有效但全部跳过或相同的配置仍可预览。 */
public record Comparison(List<OptionDiff> differences, FileError error, Snapshot snapshot, String sourceHash) {
    /** 与差异来自同一次读取。即使只变了注释、未知键或 JSON 空白，也须重新确认。 */
    public record Snapshot(Path profile, Path options, String original,
                           Map<String, String> modOriginals, ImportEnvironment environment) {
        public Snapshot {
            modOriginals = Map.copyOf(modOriginals);
        }
    }

    public Comparison(List<OptionDiff> differences, FileError error) {
        this(differences, error, null, null);
    }

    public enum FileError { UNREADABLE_PROFILE, INVALID_PROFILE, EMPTY_PROFILE, UNREADABLE_OPTIONS }

    public Comparison {
        differences = List.copyOf(differences);
    }

    public static Comparison failed(FileError error) {
        return new Comparison(List.of(), error);
    }

    // 结构损坏或目标读取失败时仍可确认删除这份来源，不得删除被另一个实例替换的新内容。
    static Comparison failed(FileError error, String sourceHash) {
        return new Comparison(List.of(), error, null, sourceHash);
    }

    /** 1.0 七分类格式没有来源版本，不得用目标客户端版本推断。 */
    public Optional<String> sourceVersion() {
        return Optional.empty();
    }

    public boolean hasChanges() {
        return differences.stream().anyMatch(diff -> diff.status() == DiffStatus.CHANGED);
    }
}
