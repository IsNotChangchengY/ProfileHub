package org.profilehub.importer;

import java.util.List;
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
                                Map<String, Set<String>> availableValues, Map<String, String> modVersions,
                                int availableProcessors) {
    /** 缺少版本和硬件信息的调用方只允许进行原版导入。 */
    public ImportEnvironment(String minecraftVersion, String loader, Set<String> loadedModIds,
                             int maxRenderDistance, int maxSimulationDistance, Map<String, Set<String>> availableValues) {
        this(minecraftVersion, loader, loadedModIds, maxRenderDistance, maxSimulationDistance, availableValues,
                Map.of(), 0);
    }

    public ImportEnvironment {
        modVersions = Map.copyOf(modVersions);
        loadedModIds = Set.copyOf(loadedModIds);
        availableValues = availableValues.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> Set.copyOf(entry.getValue())));
    }

    // 运行版本由客户端提供。磁盘上的数据版本只能否决不一致的实例，不能替代运行版本。
    private static final Map<String, String> DATA_VERSIONS = Map.ofEntries(
            Map.entry("1.21", "3953"),
            Map.entry("1.21.1", "3955"),
            Map.entry("1.21.2", "4080"),
            Map.entry("1.21.3", "4082"),
            Map.entry("1.21.4", "4189"),
            Map.entry("1.21.5", "4325"),
            Map.entry("1.21.8", "4440"),
            Map.entry("1.21.11", "4671"),
            Map.entry("26.1.2", "4790"),
            Map.entry("26.2", "4903"),
            Map.entry("26.3", "5023"));

    private static final Set<String> FABRIC_ONLY = Set.of("1.21", "1.21.2", "1.21.3");

    boolean knownTarget() {
        return minecraftVersion != null && DATA_VERSIONS.containsKey(minecraftVersion)
                && ("fabric".equals(loader) || !FABRIC_ONLY.contains(minecraftVersion)
                && ("forge".equals(loader) || "neoforge".equals(loader)));
    }

    boolean usesGraphicsPreset() {
        return "1.21.11".equals(minecraftVersion) || "26.1.2".equals(minecraftVersion)
                || "26.2".equals(minecraftVersion) || "26.3".equals(minecraftVersion);
    }

    boolean matchesOptions(ProfileReader.Section options) {
        var versions = options.values(List.of("version"));
        return knownTarget() && (versions.isEmpty() || versions.size() == 1
                && DATA_VERSIONS.get(minecraftVersion).equals(versions.getFirst().getAsString()));
    }

    String modId(String category) {
        return category.equals("sodium_extra") && "fabric".equals(loader) ? "sodium-extra" : category;
    }

    boolean installed(String category) {
        return loadedModIds.contains(modId(category));
    }
}
