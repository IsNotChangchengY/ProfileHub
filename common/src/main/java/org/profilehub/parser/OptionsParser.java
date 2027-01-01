package org.profilehub.parser;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** 在实例的 options.txt、可选模组配置和 ProfileHub 1.0 JSON 之间转换。 */
public final class OptionsParser {
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();
    private static final List<String> VANILLA_CATEGORIES = List.of(
            OptionsCategory.VIDEO, OptionsCategory.AUDIO, OptionsCategory.LANGUAGE, OptionsCategory.ACCESSIBILITY);
    private static final String SODIUM_FILE = "sodium-options.json";
    private static final String SODIUM_EXTRA_FILE = "sodium-extra-options.json";
    private static final String MODMENU_FILE = "modmenu.json";

    private OptionsParser() {}

    /** 原版值保留字符串形式。模组配置保留各自的嵌套结构和 JSON 类型。 */
    public static final class Result {
        public final Map<String, String> all = new LinkedHashMap<>();
        public final Map<String, String> video = new LinkedHashMap<>();
        public final Map<String, String> audio = new LinkedHashMap<>();
        public final Map<String, String> language = new LinkedHashMap<>();
        public final Map<String, String> accessibility = new LinkedHashMap<>();
        public final JsonObject sodium;
        public final JsonObject sodiumExtra;
        public final JsonObject modmenu;

        private Result(JsonObject sodium, JsonObject sodiumExtra, JsonObject modmenu) {
            this.sodium = sodium;
            this.sodiumExtra = sodiumExtra;
            this.modmenu = modmenu;
        }

        private Map<String, String> valuesFor(String name) {
            return switch (name) {
                case OptionsCategory.VIDEO -> video;
                case OptionsCategory.AUDIO -> audio;
                case OptionsCategory.LANGUAGE -> language;
                case OptionsCategory.ACCESSIBILITY -> accessibility;
                default -> throw new IllegalArgumentException("Unknown category: " + name);
            };
        }

        private void add(String category, String key, String value) {
            valuesFor(category).put(key, value);
            all.put(key, value);
        }
    }

    /** 从 options.txt 所在的实例读取白名单选项和三个可选模组的配置。 */
    public static Result parse(Path optionsFile) throws IOException {
        return parse(optionsFile, null);
    }

    /** 旧接口保留七分类白名单。新版不得将升级残留的旧键导出后再传回其他实例。 */
    public static Result parse(Path optionsFile, String minecraftVersion) throws IOException {
        if (!Files.exists(optionsFile)) {
            return new Result(new JsonObject(), new JsonObject(), new JsonObject());
        }
        Path config = optionsFile.resolveSibling("config");
        Result result = new Result(
                readOptionalFile(config.resolve(SODIUM_FILE)),
                readOptionalFile(config.resolve(SODIUM_EXTRA_FILE)),
                readOptionalFile(config.resolve(MODMENU_FILE)));

        for (String line : Files.readAllLines(optionsFile)) {
            String trimmed = line.trim();
            int colon = trimmed.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = trimmed.substring(0, colon);
            if (obsolete(key, minecraftVersion)) {
                continue;
            }
            String category = OptionsCategory.categorize(key);
            if (category != null) {
                result.add(category, key, trimmed.substring(colon + 1));
            }
        }
        return result;
    }

    private static boolean obsolete(String key, String version) {
        return switch (version) {
            case "1.21.11", "26.1.2" -> key.equals("graphicsMode");
            case "26.2" -> key.equals("graphicsMode") || key.equals("touchscreen");
            case "26.3" -> key.equals("graphicsMode") || key.equals("touchscreen") || key.equals("rawMouseInput");
            case null, default -> false;
        };
    }

    private static JsonObject readOptionalFile(Path file) throws IOException {
        return Files.notExists(file) ? new JsonObject() : readObject(file);
    }

    private static JsonObject readObject(Path file) throws IOException {
        try {
            JsonObject object = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (object == null) {
                throw new IOException("Expected a JSON object: " + file);
            }
            return object;
        } catch (JsonParseException e) {
            throw new IOException("Invalid JSON: " + file, e);
        }
    }

    private static void requireSettings(Result result) throws IOException {
        if (result.all.keySet().stream().noneMatch(OptionsCategory::isSyncable)
                && result.sodium.isEmpty() && result.sodiumExtra.isEmpty() && result.modmenu.isEmpty()) {
            throw new IOException("No supported settings");
        }
    }

    /** 沿用 1.0 的七个分类名和顺序。 */
    public static void saveToJson(Result result, Path filePath) throws IOException {
        requireSettings(result);
        JsonObject root = new JsonObject();
        for (String category : VANILLA_CATEGORIES) {
            root.add(category, GSON.toJsonTree(result.valuesFor(category)));
        }
        root.add("sodium", result.sodium);
        root.add("sodium_extra", result.sodiumExtra);
        root.add("modmenu", result.modmenu);
        Files.writeString(filePath, GSON.toJson(root));
    }

    public static Result loadFromJson(Path filePath) throws IOException {
        JsonObject root = readObject(filePath);
        Result result = new Result(
                section(root, "sodium"), section(root, "sodium_extra"), section(root, "modmenu"));
        for (String category : VANILLA_CATEGORIES) {
            for (var entry : section(root, category).entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) {
                    throw new IOException("Invalid option: " + entry.getKey());
                }
                result.add(category, entry.getKey(), entry.getValue().getAsString());
            }
        }
        requireSettings(result);
        return result;
    }

    private static JsonObject section(JsonObject root, String name) throws IOException {
        if (!root.has(name)) {
            return new JsonObject();
        }
        if (!root.get(name).isJsonObject()) {
            throw new IOException("Invalid section: " + name);
        }
        return root.getAsJsonObject(name);
    }

    /** 替换匹配项，按 1.0 的顺序追加目标尚未写出的选项。 */
    public static void applyToOptions(Result result, Path optionsFile) throws IOException {
        if (!Files.isRegularFile(optionsFile, NOFOLLOW_LINKS)) {
            throw new IOException("Expected a regular file: " + optionsFile);
        }
        String original = Files.readString(optionsFile);
        String merged = mergeOptions(original, result.all);
        Path config = optionsFile.resolveSibling("config");
        Map<Path, JsonObject> mods = new LinkedHashMap<>();
        mods.put(config.resolve(SODIUM_FILE), result.sodium);
        mods.put(config.resolve(SODIUM_EXTRA_FILE), result.sodiumExtra);
        mods.put(config.resolve(MODMENU_FILE), result.modmenu);
        mods.values().removeIf(JsonObject::isEmpty);

        // 在写入第一份文件前发现已知的路径和权限错误。无法保证后续 I/O 一定成功。
        for (Path file : mods.keySet()) {
            boolean writable = Files.notExists(file, NOFOLLOW_LINKS)
                    ? Files.isWritable(config)
                    : Files.isRegularFile(file, NOFOLLOW_LINKS) && Files.isWritable(file);
            if (!Files.isDirectory(config, NOFOLLOW_LINKS) || !writable) {
                throw new IOException("Cannot write mod config: " + file);
            }
        }
        if (!merged.equals(original)) {
            Files.writeString(optionsFile, merged);
        }
        // 沿用 1.0 的非空模组配置整文件覆盖策略。
        for (var entry : mods.entrySet()) {
            Files.writeString(entry.getKey(), GSON.toJson(entry.getValue()));
        }
    }

    private static String mergeOptions(String original, Map<String, String> settings) throws IOException {
        // 手工编辑的 JSON 也必须遵守导出白名单，每个值只能占一行。
        Map<String, String> updates = new LinkedHashMap<>();
        for (var entry : settings.entrySet()) {
            if (!OptionsCategory.isSyncable(entry.getKey())) {
                continue;
            }
            String value = entry.getValue();
            if (value.contains("\r") || value.contains("\n")) {
                throw new IOException("Multiline option: " + entry.getKey());
            }
            // 1.21.5 按 JSON 字符串读取设备名。旧配置中的裸值遇到冒号或空格会被截断。
            if (entry.getKey().equals("soundDevice")
                    && !(value.length() >= 2 && value.startsWith("\"") && value.endsWith("\""))) {
                value = GSON.toJson(value);
            }
            updates.put(entry.getKey(), value);
        }

        // 偶数下标是原文，奇数下标是换行符。保留每一行原有的分隔符。
        String[] parts = original.splitWithDelimiters("\\r\\n|\\r|\\n", -1);
        Set<String> applied = new HashSet<>();
        for (int i = 0; i < parts.length; i += 2) {
            int colon = parts[i].indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = parts[i].substring(0, colon).stripLeading();
            if (updates.containsKey(key)) {
                parts[i] = parts[i].substring(0, colon + 1) + updates.get(key);
                applied.add(key);
            }
        }

        String separator = parts.length > 1 ? parts[1] : System.lineSeparator();
        StringJoiner missing = new StringJoiner(separator);
        updates.keySet().removeAll(applied);
        updates.forEach((key, value) -> missing.add(key + ":" + value));
        String merged = String.join("", parts);
        if (missing.length() == 0) {
            return merged;
        }
        return parts[parts.length - 1].isEmpty()
                ? merged + missing + separator
                : merged + separator + missing;
    }
}
