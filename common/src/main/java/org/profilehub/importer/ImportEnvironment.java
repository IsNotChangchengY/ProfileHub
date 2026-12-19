package org.profilehub.importer;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 由外层传入目标能力。距离上限未知用 0。availableValues 以原版键名索引，
 * 设备名用解码后的值（空串代表已确认可用的默认设备），其他值用存储标识。
 * 缺少某键表示未经验证，空集合表示没有可用值。模组 ID 使用实际平台拼写。
 */
public record ImportEnvironment(String minecraftVersion, String loader, Set<String> loadedModIds,
                                int maxRenderDistance, int maxSimulationDistance,
                                Map<String, Set<String>> availableValues) {
    public ImportEnvironment {
        loadedModIds = Set.copyOf(loadedModIds);
        availableValues = availableValues.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> Set.copyOf(entry.getValue())));
    }

    boolean installed(String category) {
        String id = category.equals("sodium_extra") && "fabric".equals(loader) ? "sodium-extra" : category;
        return loadedModIds.contains(id);
    }
}
