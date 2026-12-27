package org.profilehub.importer;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import org.profilehub.importer.ProfileReader.Field;
import org.profilehub.importer.ProfileReader.ModTarget;
import org.profilehub.importer.ProfileReader.Section;
import org.profilehub.importer.ProfileReader.Target;
import org.profilehub.parser.OptionsCategory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.profilehub.importer.Comparison.FileError.*;
import static org.profilehub.importer.DiffStatus.*;
import static org.profilehub.importer.SkipReason.*;

/** 只读预览。按 1.0 分类顺序、分类内的原始顺序输出，不生成写入计划。 */
public final class ProfileComparator {
    private ProfileComparator() {}

    /** 两个路径分别指向选定的共享配置和当前实例的 options.txt。 */
    public static Comparison compare(Path profile, Path optionsFile, ImportEnvironment environment) {
        String json;
        try {
            json = ProfileReader.readFile(profile);
        } catch (IOException e) {
            return Comparison.failed(UNREADABLE_PROFILE);
        }
        String sourceHash = ImportFiles.hash(json);
        Map<String, Section> source;
        try {
            source = ProfileReader.profile(json);
        } catch (IOException | JsonParseException | IllegalStateException e) {
            return Comparison.failed(INVALID_PROFILE, sourceHash);
        }
        if (source.isEmpty()) {
            return Comparison.failed(EMPTY_PROFILE, sourceHash);
        }

        Target target;
        try {
            target = ProfileReader.target(optionsFile, source.keySet(), environment);
        } catch (IOException e) {
            return Comparison.failed(UNREADABLE_OPTIONS, sourceHash);
        }
        var originals = new HashMap<String, String>();
        target.mods().forEach((category, mod) -> {
            if (mod.original() != null) {
                originals.put(category, mod.original());
            }
        });
        var snapshot = new Comparison.Snapshot(profile.toAbsolutePath().normalize(),
                optionsFile.toAbsolutePath().normalize(), target.original(), originals, environment);
        return new Comparison(compare(source, target, environment), null, snapshot, sourceHash);
    }

    private static List<OptionDiff> compare(Map<String, Section> source, Target target, ImportEnvironment environment) {
        Set<String> duplicates = duplicateVanillaKeys(source);
        List<OptionDiff> rows = new ArrayList<>();
        source.forEach((category, section) -> {
            if (ProfileReader.VANILLA.contains(category)) {
                for (Field field : section.fields) {
                    boolean duplicate = section.duplicate(field.path()) || duplicates.contains(field.path().getFirst());
                    rows.add(vanilla(category, field, target.options(), duplicate, environment));
                }
            } else if (ProfileReader.MODS.contains(category)) {
                ModTarget mod = target.mods().get(category);
                for (Field field : section.fields) {
                    var adapter = ModAdapter.forCategory(category);
                    var current = mod.section().values(field.path());
                    SkipReason reason = section.duplicate(field.path()) ? DUPLICATE_SOURCE
                            : modReason(field, mod, adapter, environment);
                    if (reason != null) {
                        rows.add(skipped(category, field, current, reason));
                    } else {
                        var status = current.getFirst().equals(field.value()) ? UNCHANGED : CHANGED;
                        rows.add(new OptionDiff(category, field.path(), current, field.value(), status,
                                OptionDiff.Risk.MANUAL, null));
                    }
                }
            } else {
                for (Field field : section.fields) {
                    rows.add(skipped(category, field, List.of(), UNKNOWN_CATEGORY));
                }
            }
        });
        return rows;
    }

    // 四个原版分类共享同一份 options.txt，不能按分类分别去重。
    private static Set<String> duplicateVanillaKeys(Map<String, Section> source) {
        Set<String> seen = new HashSet<>();
        Set<String> duplicates = new HashSet<>();
        for (String category : ProfileReader.VANILLA) {
            Section section = source.get(category);
            if (section == null) {
                continue;
            }
            for (Field field : section.fields) {
                String key = field.path().getFirst();
                if (!seen.add(key)) {
                    duplicates.add(key);
                }
            }
        }
        return duplicates;
    }

    private static OptionDiff vanilla(String category, Field field, Section options,
                                      boolean duplicate, ImportEnvironment environment) {
        List<JsonElement> current = options.values(field.path());
        String key = field.path().getFirst();
        String expected = OptionsCategory.categorize(key);
        if (duplicate) {
            return skipped(category, field, current, DUPLICATE_SOURCE);
        }
        if (expected == null) {
            return skipped(category, field, current, ProfileValidator.protectedKey(key) ? PROTECTED_KEY : UNKNOWN_KEY);
        }
        if (!category.equals(expected)) {
            return skipped(category, field, current, WRONG_CATEGORY);
        }
        if (current.size() != 1) {
            return skipped(category, field, current, current.isEmpty() ? MISSING_TARGET : DUPLICATE_TARGET);
        }
        if (!field.value().isJsonPrimitive() || !field.value().getAsJsonPrimitive().isString()) {
            return skipped(category, field, current, TYPE_MISMATCH);
        }
        if (!environment.matchesOptions(options)) {
            return skipped(category, field, current, UNVERIFIED_VERSION);
        }
        var desired = ProfileValidator.validate(key, field.value().getAsString(), environment);
        if (desired.error() != null) {
            return skipped(category, field, current, desired.error());
        }
        var original = ProfileValidator.validate(key, current.getFirst().getAsString(), environment);
        if (original.error() != null) {
            return skipped(category, field, current, original.error());
        }
        // 26.3 会在启动时按图形预设重设两种距离。不能为迁移距离改动目标预设。
        if ("26.3".equals(environment.minecraftVersion()) && (key.equals("renderDistance") || key.equals("simulationDistance"))) {
            var presets = options.values(List.of("graphicsPreset"));
            if (presets.size() != 1 || !"\"custom\"".equals(presets.getFirst().getAsString())
                    || !Set.of("custom").equals(environment.availableValues().get("graphicsPreset"))) {
                return skipped(category, field, current, GRAPHICS_PRESET);
            }
        }
        DiffStatus status = original.canonical().equals(desired.canonical()) ? UNCHANGED : CHANGED;
        return new OptionDiff(category, field.path(), current, field.value(), status, ProfileValidator.risk(key), null);
    }

    private static SkipReason modReason(Field field, ModTarget target, ModAdapter adapter, ImportEnvironment env) {
        if (target.error() != null) {
            return target.error();
        }
        Section section = target.section();
        List<String> path = field.path();
        if (section.duplicate(path)) {
            return DUPLICATE_TARGET;
        }
        for (int i = 1; i <= path.size(); i++) {
            List<JsonElement> values = section.values(path.subList(0, i));
            if (values.isEmpty()) {
                return MISSING_TARGET;
            }
            JsonElement value = values.getFirst();
            if (i < path.size() && !value.isJsonObject()) {
                return STRUCTURE_MISMATCH;
            }
        }
        JsonElement current = section.values(path).getFirst();
        if (!current.isJsonPrimitive() || !field.value().isJsonPrimitive()) {
            return STRUCTURE_MISMATCH;
        }
        var a = current.getAsJsonPrimitive();
        var b = field.value().getAsJsonPrimitive();
        if (a.isBoolean() != b.isBoolean() || a.isNumber() != b.isNumber()) {
            return TYPE_MISMATCH;
        }
        if (!adapter.supported(env)) {
            return UNVERIFIED_VERSION;
        }
        if (!path.equals(adapter.path)) {
            return UNKNOWN_KEY;
        }
        SkipReason desired = adapter.validate(b, env);
        return desired != null ? desired : adapter.validate(a, env);
    }

    private static OptionDiff skipped(String category, Field field, List<JsonElement> current, SkipReason reason) {
        return new OptionDiff(category, field.path(), current, field.value(), UNSUPPORTED, OptionDiff.Risk.BLOCKED, reason);
    }
}
