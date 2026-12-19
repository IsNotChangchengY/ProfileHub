package org.profilehub.importer;

import com.google.gson.JsonElement;

import java.util.List;

/**
 * 路径按段保存，模组键名中的点不表示层级。每次来源出现各占一行。
 * 目标缺键时列表为空，重复时保留所有值。JSON null 和缺键是不同的状态。
 */
public record OptionDiff(String category, List<String> path, List<JsonElement> currentValues,
                         JsonElement profileValue, DiffStatus status, Risk risk, SkipReason skipReason) {
    public enum Risk { RECOMMENDED, MANUAL, BLOCKED }

    public OptionDiff {
        path = List.copyOf(path);
        currentValues = currentValues.stream().map(JsonElement::deepCopy).toList();
        profileValue = profileValue.deepCopy();
    }

    public boolean defaultSelected() {
        return status == DiffStatus.CHANGED && risk == Risk.RECOMMENDED;
    }

    /** 仅返回唯一的目标值，避免调用方在有冲突时误用最后一项。 */
    public JsonElement currentValue() {
        return currentValues.size() == 1 ? currentValues.getFirst().deepCopy() : null;
    }

    @Override
    public List<JsonElement> currentValues() {
        return currentValues.stream().map(JsonElement::deepCopy).toList();
    }

    @Override
    public JsonElement profileValue() {
        return profileValue.deepCopy();
    }
}
