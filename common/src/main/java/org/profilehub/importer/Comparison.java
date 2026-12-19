package org.profilehub.importer;

import java.util.List;
import java.util.Optional;

/** 文件错误没有部分结果。有效但全部跳过或相同的配置仍可预览。 */
public record Comparison(List<OptionDiff> differences, FileError error) {
    public enum FileError { UNREADABLE_PROFILE, INVALID_PROFILE, EMPTY_PROFILE, UNREADABLE_OPTIONS }

    public Comparison {
        differences = List.copyOf(differences);
    }

    public static Comparison failed(FileError error) {
        return new Comparison(List.of(), error);
    }

    /** 1.0 七分类格式没有来源版本，不得用目标客户端版本推断。 */
    public Optional<String> sourceVersion() {
        return Optional.empty();
    }

    public boolean hasChanges() {
        return differences.stream().anyMatch(diff -> diff.status() == DiffStatus.CHANGED);
    }
}
