package org.profilehub.importer;

import com.google.gson.JsonElement;

import java.io.IOException;
import java.util.List;

import static org.profilehub.importer.SkipReason.*;

/** 每个适配器只负责一个已验证的叶子，路径段和文件名均由程序提供。 */
enum ModAdapter {
    SODIUM("sodium", "config/sodium-options.json", "0.6.13+mc1.21.5", "performance", "chunk_builder_threads"),
    EXTRA("sodium_extra", "config/sodium-extra-options.json", "0.6.3+mc1.21.5", "animation_settings", "water"),
    MENU("modmenu", "config/modmenu.json", "14.0.2", "compact_list");

    final String category;
    final String file;
    final String version;
    final List<String> path;

    ModAdapter(String category, String file, String version, String... path) {
        this.category = category;
        this.file = file;
        this.version = version;
        this.path = List.of(path);
    }

    static ModAdapter forCategory(String category) {
        for (var adapter : values()) {
            if (adapter.category.equals(category)) {
                return adapter;
            }
        }
        throw new IllegalArgumentException(category);
    }

    boolean supportsPlatform(String loader) {
        return "fabric".equals(loader) || this != MENU && "neoforge".equals(loader);
    }

    boolean supported(ImportEnvironment env) {
        return env != null && "1.21.5".equals(env.minecraftVersion())
                && supportsPlatform(env.loader())
                && env.installed(category) && version.equals(env.modVersions().get(env.modId(category)))
                && (this != EXTRA || SODIUM.supported(env));
    }

    SkipReason validate(JsonElement value, ImportEnvironment env) {
        if (!value.isJsonPrimitive()) {
            return STRUCTURE_MISMATCH;
        }
        if (this != SODIUM) {
            return value.getAsJsonPrimitive().isBoolean() ? null : TYPE_MISMATCH;
        }
        if (!value.getAsJsonPrimitive().isNumber()) {
            return TYPE_MISMATCH;
        }
        if (env != null && env.availableProcessors() <= 0) {
            return UNKNOWN_CAPABILITY;
        }
        String number = value.getAsString();
        if (!number.matches("-?(0|[1-9][0-9]*)")) {
            return INVALID_VALUE;
        }
        try {
            int count = Integer.parseInt(number);
            return count < 0 || env != null && count > env.availableProcessors() ? OUT_OF_RANGE : null;
        } catch (NumberFormatException e) {
            return OUT_OF_RANGE;
        }
    }

    private JsonElement checked(ProfileReader.Section section, ImportEnvironment env) throws IOException {
        var values = section.values(path);
        if (section.duplicate(path) || values.size() != 1 || validate(values.getFirst(), env) != null) {
            throw new IOException(file + " 版本、结构或字段值不符：" + String.join(".", path));
        }
        return values.getFirst();
    }

    // 只替换一个布尔或整数字面量。保留未知成员、数组、精度、转义、空白与换行。
    ImportTransaction.Change change(String original, OptionDiff diff, ImportEnvironment env) throws IOException {
        var section = ProfileReader.modSection(original);
        String before = checked(section, env).toString();
        String desired = diff.profileValue().toString();
        if (!supported(env) || !diff.path().equals(path) || !before.equals(diff.currentValue().toString())
                || validate(diff.profileValue(), env) != null) {
            throw new IOException(file + " 待写字段不符");
        }
        String merged = replace(original, section, before, desired);
        return new ImportTransaction.Change(file, original, merged, text -> {
            if (!checked(ProfileReader.modSection(text), env).toString().equals(desired)) {
                throw new IOException(file + " 合并核验失败");
            }
        });
    }

    private String replace(String text, ProfileReader.Section section, String before, String desired) throws IOException {
        int start = section.offsets.get(path);
        if (!text.startsWith(before, start)) {
            throw new IOException(file + " 字段定位失败");
        }
        return text.substring(0, start) + desired + text.substring(start + before.length());
    }

    static ModAdapter forFile(String file) throws IOException {
        for (var adapter : values()) {
            if (adapter.file.equals(file)) {
                return adapter;
            }
        }
        throw new IOException("未知模组路径：" + file);
    }

    // 历史核验只从两份备份重算结果，不依赖当前安装状态。真正发起撤销前另查环境与两侧值域。
    String restore(String original, String current, ImportEnvironment env) throws IOException {
        var section = ProfileReader.modSection(current);
        String before = checked(section, env).toString();
        String desired = checked(ProfileReader.modSection(original), env).toString();
        return replace(current, section, before, desired);
    }
}
