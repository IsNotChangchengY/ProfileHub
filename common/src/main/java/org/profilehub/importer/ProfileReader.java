package org.profilehub.importer;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import org.profilehub.parser.OptionsCategory;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.profilehub.importer.SkipReason.*;

/** 预览不能经过 OptionsParser.Result，它会合并重复键并把原版基本值转成字符串。 */
final class ProfileReader {
    static final List<String> VANILLA = List.of(OptionsCategory.VIDEO, OptionsCategory.AUDIO,
            OptionsCategory.LANGUAGE, OptionsCategory.ACCESSIBILITY);
    static final List<String> MODS = List.of("sodium", "sodium_extra", "modmenu");
    private static final TypeAdapter<JsonElement> JSON = new Gson().getAdapter(JsonElement.class);

    private ProfileReader() {}

    record Field(List<String> path, JsonElement value) {}

    static final class Section {
        final List<Field> fields = new ArrayList<>();
        private final Map<List<String>, List<JsonElement>> values = new HashMap<>();
        private boolean repeated;

        private void add(List<String> path, JsonElement value, boolean leaf) {
            values.computeIfAbsent(path, ignored -> new ArrayList<>()).add(value);
            if (leaf) {
                fields.add(new Field(path, value));
            }
        }

        List<JsonElement> values(List<String> path) {
            return values.getOrDefault(path, List.of());
        }

        // 同名父节点下即使叶子名称不同，也不能拼成一份配置。
        boolean duplicate(List<String> path) {
            for (int i = 1; i <= path.size(); i++) {
                if (values(path.subList(0, i)).size() > 1) {
                    return true;
                }
            }
            return repeated;
        }
    }

    static String readFile(Path file) throws IOException {
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) {
            throw new IOException("Expected a regular file: " + file);
        }
        return Files.readString(file);
    }

    static Map<String, Section> profile(String json) throws IOException {
        Map<String, Section> sections = new LinkedHashMap<>();
        VANILLA.forEach(key -> sections.put(key, null));
        MODS.forEach(key -> sections.put(key, null));
        try (var reader = reader(json)) {
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                Section section = sections.get(name);
                if (section == null) {
                    section = new Section();
                    sections.put(name, section);
                } else {
                    section.repeated = true;
                }
                if (reader.peek() != JsonToken.BEGIN_OBJECT && !VANILLA.contains(name) && !MODS.contains(name)) {
                    section.add(List.of(), value(reader, null, List.of(), 0), true);
                } else {
                    members(reader, section, List.of(), MODS.contains(name), 0);
                }
            }
            reader.endObject();
            requireEnd(reader);
        }
        sections.values().removeIf(section -> section == null || section.fields.isEmpty());
        return sections;
    }

    private static JsonReader reader(String json) {
        var reader = new JsonReader(new StringReader(json));
        reader.setStrictness(Strictness.STRICT);
        return reader;
    }

    private static void requireEnd(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.END_DOCUMENT) {
            throw new JsonParseException("Trailing JSON");
        }
    }

    // 逐项收集原始值。仅模组对象展开为路径段，数组和误放在原版字段中的容器保持原类型。
    private static JsonObject members(JsonReader reader, Section section, List<String> parent,
                                      boolean expand, int depth) throws IOException {
        reader.beginObject();
        JsonObject object = new JsonObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            var path = new ArrayList<>(parent);
            path.add(key);
            JsonElement value = value(reader, expand ? section : null, path, depth + 1);
            if (section != null) {
                section.add(path, value, !expand || !value.isJsonObject() || value.getAsJsonObject().isEmpty());
            }
            object.add(key, value);
        }
        reader.endObject();
        return object;
    }

    private static JsonElement value(JsonReader reader, Section section, List<String> path, int depth)
            throws IOException {
        // 限制损坏或恶意输入的递归深度，也保护结果中的容器拷贝。
        if (depth > 64) {
            throw new JsonParseException("Excessive JSON nesting");
        }
        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
            return members(reader, section, path, true, depth);
        }
        if (reader.peek() == JsonToken.BEGIN_ARRAY) {
            var array = new JsonArray();
            reader.beginArray();
            while (reader.hasNext()) {
                array.add(value(reader, null, path, depth + 1));
            }
            reader.endArray();
            return array;
        }
        return JSON.read(reader);
    }

    record Target(Section options, Map<String, ModTarget> mods) {}

    /** 仅对存在来源字段的分类取一次快照，纯模组配置不依赖 options.txt。 */
    static Target target(Path optionsFile, Set<String> categories, ImportEnvironment environment) throws IOException {
        Section options = categories.stream().anyMatch(VANILLA::contains) ? options(optionsFile) : new Section();
        Map<String, ModTarget> mods = new HashMap<>();
        for (String category : MODS) {
            if (categories.contains(category)) {
                mods.put(category, mod(optionsFile.resolveSibling("config"), category, environment));
            }
        }
        return new Target(options, mods);
    }

    private static Section options(Path file) throws IOException {
        Section result = new Section();
        readFile(file).lines().forEach(line -> {
            int colon = line.indexOf(':');
            if (colon >= 0) {
                String key = line.substring(0, colon).stripLeading();
                result.add(List.of(key), new JsonPrimitive(line.substring(colon + 1)), false);
            }
        });
        return result;
    }

    record ModTarget(Section section, SkipReason error) {}

    private static ModTarget mod(Path config, String category, ImportEnvironment environment) {
        Section section = new Section();
        if (!environment.installed(category)) {
            return new ModTarget(section, MOD_NOT_INSTALLED);
        }
        // 文件名只能来自固定映射，不允许用来源提供的路径访问实例。
        String filename = switch (category) {
            case "sodium" -> "sodium-options.json";
            case "sodium_extra" -> "sodium-extra-options.json";
            case "modmenu" -> "modmenu.json";
            default -> throw new IllegalArgumentException(category);
        };
        Path file = config.resolve(filename);
        if (!Files.isDirectory(config, NOFOLLOW_LINKS)) {
            return new ModTarget(section, Files.notExists(config, NOFOLLOW_LINKS) ? MISSING_MOD_FILE : INVALID_MOD_FILE);
        }
        if (Files.notExists(file, NOFOLLOW_LINKS)) {
            return new ModTarget(section, MISSING_MOD_FILE);
        }
        try (var reader = reader(readFile(file))) {
            members(reader, section, List.of(), true, 0);
            requireEnd(reader);
            return new ModTarget(section, null);
        } catch (IOException | IllegalStateException | JsonParseException e) {
            return new ModTarget(new Section(), INVALID_MOD_FILE);
        }
    }
}
