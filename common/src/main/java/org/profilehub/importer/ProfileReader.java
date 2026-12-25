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
    static final List<String> MODS = java.util.Arrays.stream(ModAdapter.values()).map(adapter -> adapter.category).toList();
    private static final TypeAdapter<JsonElement> JSON = new Gson().getAdapter(JsonElement.class);

    private ProfileReader() {}

    record Field(List<String> path, JsonElement value) {}

    static final class Section {
        final List<Field> fields = new ArrayList<>();
        private final Map<List<String>, List<JsonElement>> values = new HashMap<>();
        final Map<List<String>, Integer> offsets = new HashMap<>();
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
        return ImportFiles.read(file);
    }

    static Map<String, Section> profile(String json) throws IOException {
        Map<String, Section> sections = new LinkedHashMap<>();
        VANILLA.forEach(key -> sections.put(key, null));
        MODS.forEach(key -> sections.put(key, null));
        try (var reader = new Input(json, false)) {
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

    /** Gson 负责严格解析和路径判断。同步定位每个对象成员的值，避免重新序列化未选内容。 */
    private static final class Input extends JsonReader {
        private final String original;
        private int cursor;

        Input(String json, boolean trackOffsets) {
            super(new StringReader(json));
            setStrictness(Strictness.STRICT);
            original = trackOffsets ? json : null;
        }

        // 每次 nextName 后调用，包括数组中的对象。合法 JSON 中只有成员分隔符是引号外的冒号。
        void locate(Section section, List<String> path) throws IOException {
            if (original == null) {
                return;
            }
            boolean quoted = false;
            while (cursor < original.length()) {
                char c = original.charAt(cursor++);
                if (quoted && c == '\\') {
                    cursor++;
                } else if (c == '"') {
                    quoted = !quoted;
                } else if (!quoted && c == ':') {
                    while (cursor < original.length() && Character.isWhitespace(original.charAt(cursor))) {
                        cursor++;
                    }
                    if (section != null) {
                        section.offsets.put(path, cursor);
                    }
                    return;
                }
            }
            throw new IOException("无法定位 JSON 成员");
        }
    }

    private static void requireEnd(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.END_DOCUMENT) {
            throw new JsonParseException("Trailing JSON");
        }
    }

    // 逐项收集原始值。仅模组对象展开为路径段，数组和误放在原版字段中的容器保持原类型。
    private static JsonObject members(Input reader, Section section, List<String> parent,
                                      boolean expand, int depth) throws IOException {
        reader.beginObject();
        JsonObject object = new JsonObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            var path = new ArrayList<>(parent);
            path.add(key);
            reader.locate(section, path);
            JsonElement value = value(reader, expand ? section : null, path, depth + 1);
            if (section != null) {
                section.add(path, value, !expand || !value.isJsonObject() || value.getAsJsonObject().isEmpty());
            }
            object.add(key, value);
        }
        reader.endObject();
        return object;
    }

    private static JsonElement value(Input reader, Section section, List<String> path, int depth)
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

    record Target(String original, Section options, Map<String, ModTarget> mods) {}

    /** 仅对存在来源字段的分类取一次快照，纯模组配置不依赖 options.txt。 */
    static Target target(Path optionsFile, Set<String> categories, ImportEnvironment environment) throws IOException {
        String original = categories.stream().anyMatch(VANILLA::contains) ? readFile(optionsFile) : "";
        Map<String, ModTarget> mods = new HashMap<>();
        for (String category : MODS) {
            if (categories.contains(category)) {
                mods.put(category, mod(optionsFile.toAbsolutePath().getParent(), category, environment));
            }
        }
        return new Target(original, options(original), mods);
    }

    static Section options(String text) {
        Section result = new Section();
        text.lines().forEach(line -> {
            int colon = line.indexOf(':');
            if (colon >= 0) {
                String key = line.substring(0, colon).stripLeading();
                result.add(List.of(key), new JsonPrimitive(line.substring(colon + 1)), false);
            }
        });
        return result;
    }

    record ModTarget(Section section, SkipReason error, String original) {
        ModTarget(SkipReason error) {
            this(new Section(), error, null);
        }
    }

    static Section modSection(String text) throws IOException {
        Section section = new Section();
        try (var reader = new Input(text, true)) {
            members(reader, section, List.of(), true, 0);
            requireEnd(reader);
            return section;
        } catch (IllegalStateException | JsonParseException e) {
            throw new IOException("模组配置结构错误", e);
        }
    }

    private static ModTarget mod(Path game, String category, ImportEnvironment environment) {
        if (!environment.installed(category)) {
            return new ModTarget(MOD_NOT_INSTALLED);
        }
        Path file = game.resolve(ModAdapter.forCategory(category).file);
        Path config = file.getParent();
        if (!Files.isDirectory(config, NOFOLLOW_LINKS)) {
            return new ModTarget(Files.notExists(config, NOFOLLOW_LINKS) ? MISSING_MOD_FILE : INVALID_MOD_FILE);
        }
        if (Files.notExists(file, NOFOLLOW_LINKS)) {
            return new ModTarget(MISSING_MOD_FILE);
        }
        try {
            String original = readFile(file);
            return new ModTarget(modSection(original), null, original);
        } catch (IOException e) {
            return new ModTarget(INVALID_MOD_FILE);
        }
    }
}
