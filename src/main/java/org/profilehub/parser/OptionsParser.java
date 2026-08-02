package org.profilehub.parser;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * options.txt 解析器。
 *
 * 读取 Minecraft 原版 options.txt 文件，
 * 将其解析为 key-value 对，并按分类整理。
 * 只有白名单中的 key 才会被保留。
 *
 * options.txt 格式：每行一条 "key:value"
 * 例如：fov:0.8、lang:zh_cn、gamma:1.0
 *
 * 同时支持解析 iris.properties、sodium-options.json、modmenu.json
 * 这些模组的配置文件，全部纳入同步范围。
 */
public final class OptionsParser {

    private OptionsParser() {}

    /**
     * 解析结果。
     * 包含全量原始数据 + 按白名单分类整理好的数据。
     */
    public static final class Result {
        public final Map<String, String> all;
        public final Map<String, String> video;
        public final Map<String, String> audio;
        public final Map<String, String> language;
        public final Map<String, String> accessibility;
        public final Map<String, String> iris;
        public final JsonObject sodium;
        public final JsonObject sodiumExtra;
        public final JsonObject modmenu;

        private Result(Map<String, String> all,
                       Map<String, String> video,
                       Map<String, String> audio,
                       Map<String, String> language,
                       Map<String, String> accessibility,
                       Map<String, String> iris,
                       JsonObject sodium,
                       JsonObject sodiumExtra,
                       JsonObject modmenu) {
            this.all = all;
            this.video = video;
            this.audio = audio;
            this.language = language;
            this.accessibility = accessibility;
            this.iris = iris;
            this.sodium = sodium;
            this.sodiumExtra = sodiumExtra;
            this.modmenu = modmenu;
        }
    }

    /**
     * 解析 options.txt 并返回白名单分类结果。
     *
     * @param optionsFile options.txt 的路径（位于 .minecraft/ 下）
     * @return 解析后的分类结果（仅包含白名单中的 key）
     * @throws IOException 如果文件读取失败
     */
    public static Result parse(Path optionsFile) throws IOException {
        Map<String, String> all = new LinkedHashMap<>();

        if (!Files.exists(optionsFile)) {
            return emptyResult();
        }

        for (String line : Files.readAllLines(optionsFile)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }

            int colonIndex = trimmed.indexOf(':');
            if (colonIndex < 0) {
                continue;
            }

            String key = trimmed.substring(0, colonIndex);
            String value = trimmed.substring(colonIndex + 1);

            if (OptionsCategory.isSyncable(key)) {
                all.put(key, value);
            }
        }

        Path configDir = optionsFile.getParent().resolve("config");

        Map<String, String> iris = parsePropertiesFile(configDir.resolve("iris.properties"));
        JsonObject sodium = parseJsonFile(configDir.resolve("sodium-options.json"));
        JsonObject sodiumExtra = parseJsonFile(configDir.resolve("sodium-extra-options.json"));
        JsonObject modmenu = parseJsonFile(configDir.resolve("modmenu.json"));

        return categorize(all, iris, sodium, sodiumExtra, modmenu);
    }

    /**
     * 解析 properties 格式的文件（key=value，每行一条）。
     * 文件不存在时返回空 Map。
     */
    private static Map<String, String> parsePropertiesFile(Path filePath) {
        Map<String, String> result = new LinkedHashMap<>();
        if (!Files.exists(filePath)) {
            return result;
        }
        try {
            for (String line : Files.readAllLines(filePath)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eqIndex = trimmed.indexOf('=');
                if (eqIndex < 0) {
                    continue;
                }
                String key = trimmed.substring(0, eqIndex);
                String value = trimmed.substring(eqIndex + 1);
                result.put(key, value);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return result;
    }

    /**
     * 解析 JSON 格式的文件，返回 JsonObject。
     * 文件不存在或解析失败时返回空的 JsonObject。
     */
    private static JsonObject parseJsonFile(Path filePath) {
        if (!Files.exists(filePath)) {
            return new JsonObject();
        }
        try {
            String json = Files.readString(filePath, StandardCharsets.UTF_8);
            return JsonParser.parseString(json).getAsJsonObject();
        } catch (IOException e) {
            e.printStackTrace();
            return new JsonObject();
        }
    }

    /**
     * 将已解析的 key-value 按白名单分类整理。
     */
    private static Result categorize(Map<String, String> all, Map<String, String> iris,
                                      JsonObject sodium, JsonObject sodiumExtra, JsonObject modmenu) {
        Map<String, String> video = new LinkedHashMap<>();
        Map<String, String> audio = new LinkedHashMap<>();
        Map<String, String> language = new LinkedHashMap<>();
        Map<String, String> accessibility = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : all.entrySet()) {
            String key = entry.getKey();
            String category = OptionsCategory.categorize(key);

            if (category == null) {
                continue;
            }

            switch (category) {
                case OptionsCategory.VIDEO -> video.put(key, entry.getValue());
                case OptionsCategory.AUDIO -> audio.put(key, entry.getValue());
                case OptionsCategory.LANGUAGE -> language.put(key, entry.getValue());
                case OptionsCategory.ACCESSIBILITY -> accessibility.put(key, entry.getValue());
            }
        }

        return new Result(all, video, audio, language, accessibility, iris, sodium, sodiumExtra, modmenu);
    }

    /**
     * 返回空结果。
     */
    private static Result emptyResult() {
        Map<String, String> empty = Map.of();
        return new Result(empty, empty, empty, empty, empty, empty, new JsonObject(), new JsonObject(), new JsonObject());
    }

    /**
     * 将 Result 保存为 JSON 文件。
     *
     * JSON 格式如下：
     * {
     *   "video": { "fov": "0.8", "gamma": "1.0", ... },
     *   "audio": { "soundCategory_master": "1.0", ... },
     *   "language": { "lang": "zh_cn" },
     *   "accessibility": { "autoJump": "false", ... },
     *   "iris": { "key1": "value1", ... },
     *   "sodium": { ... },
     *   "modmenu": { ... }
     * }
     *
     * @param result   解析结果
     * @param filePath 目标 JSON 文件路径
     * @throws IOException 如果写入失败
     */
    public static void saveToJson(Result result, Path filePath) throws IOException {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        JsonObject root = new JsonObject();
        root.add("video", mapToJsonObject(result.video));
        root.add("audio", mapToJsonObject(result.audio));
        root.add("language", mapToJsonObject(result.language));
        root.add("accessibility", mapToJsonObject(result.accessibility));
        root.add("iris", mapToJsonObject(result.iris));
        root.add("sodium", result.sodium);
        root.add("sodium_extra", result.sodiumExtra);
        root.add("modmenu", result.modmenu);

        String json = gson.toJson(root);
        Files.writeString(filePath, json, StandardCharsets.UTF_8);
    }

    /**
     * 辅助方法：将 Map<String, String> 转换为 JsonObject。
     */
    private static JsonObject mapToJsonObject(Map<String, String> map) {
        JsonObject obj = new JsonObject();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            obj.addProperty(entry.getKey(), entry.getValue());
        }
        return obj;
    }

    /**
     * 从 JSON 文件读取配置，还原为 Result 对象。
     *
     * @param filePath JSON 文件的路径
     * @return 解析后的 Result
     * @throws IOException 如果文件读取失败
     */
    public static Result loadFromJson(Path filePath) throws IOException {
        String json = Files.readString(filePath, StandardCharsets.UTF_8);
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        Map<String, String> video = jsonObjectToMap(root.getAsJsonObject("video"));
        Map<String, String> audio = jsonObjectToMap(root.getAsJsonObject("audio"));
        Map<String, String> language = jsonObjectToMap(root.getAsJsonObject("language"));
        Map<String, String> accessibility = jsonObjectToMap(root.getAsJsonObject("accessibility"));
        Map<String, String> iris = jsonObjectToMap(root.getAsJsonObject("iris"));

        JsonObject sodium = root.getAsJsonObject("sodium");
        if (sodium == null) {
            sodium = new JsonObject();
        }
        JsonObject sodiumExtra = root.getAsJsonObject("sodium_extra");
        if (sodiumExtra == null) {
            sodiumExtra = new JsonObject();
        }
        JsonObject modmenu = root.getAsJsonObject("modmenu");
        if (modmenu == null) {
            modmenu = new JsonObject();
        }

        Map<String, String> all = new LinkedHashMap<>();
        all.putAll(video);
        all.putAll(audio);
        all.putAll(language);
        all.putAll(accessibility);

        return new Result(all, video, audio, language, accessibility, iris, sodium, sodiumExtra, modmenu);
    }

    /**
     * 辅助方法：将 JsonObject 转换为 Map<String, String>。
     */
    private static Map<String, String> jsonObjectToMap(JsonObject obj) {
        Map<String, String> map = new LinkedHashMap<>();
        if (obj != null) {
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                map.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        return map;
    }

    /**
     * 将 Result 中的配置写回本客户端的 options.txt 以及模组配置文件。
     *
     * @param result     要应用的配置结果
     * @param optionsFile 本客户端 options.txt 的路径
     * @throws IOException 如果文件读写失败
     */
    public static void applyToOptions(Result result, Path optionsFile) throws IOException {
        List<String> lines = Files.readAllLines(optionsFile);
        Set<String> appliedKeys = new HashSet<>();
        List<String> newLines = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                newLines.add(line);
                continue;
            }

            int colonIndex = trimmed.indexOf(':');
            if (colonIndex < 0) {
                newLines.add(line);
                continue;
            }

            String key = trimmed.substring(0, colonIndex);
            if (result.all.containsKey(key)) {
                newLines.add(key + ":" + result.all.get(key));
                appliedKeys.add(key);
            } else {
                newLines.add(line);
            }
        }

        for (Map.Entry<String, String> entry : result.all.entrySet()) {
            if (!appliedKeys.contains(entry.getKey())) {
                newLines.add(entry.getKey() + ":" + entry.getValue());
            }
        }

        Files.write(optionsFile, newLines, StandardCharsets.UTF_8);

        Path configDir = optionsFile.getParent().resolve("config");
        applyToPropertiesFile(result.iris, configDir.resolve("iris.properties"));
        applyToJsonFile(result.sodium, configDir.resolve("sodium-options.json"));
        applyToJsonFile(result.sodiumExtra, configDir.resolve("sodium-extra-options.json"));
        applyToJsonFile(result.modmenu, configDir.resolve("modmenu.json"));
    }

    /**
     * 将 Map 写回 properties 格式的文件（key=value）。
     * 如果文件不存在则创建，如果已存在则替换对应 key 的值，追加新 key。
     */
    private static void applyToPropertiesFile(Map<String, String> data, Path filePath) throws IOException {
        if (data.isEmpty()) {
            return;
        }

        if (!Files.exists(filePath)) {
            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, String> entry : data.entrySet()) {
                lines.add(entry.getKey() + "=" + entry.getValue());
            }
            Files.write(filePath, lines, StandardCharsets.UTF_8);
            return;
        }

        List<String> lines = Files.readAllLines(filePath);
        Set<String> appliedKeys = new HashSet<>();
        List<String> newLines = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                newLines.add(line);
                continue;
            }

            int eqIndex = trimmed.indexOf('=');
            if (eqIndex < 0) {
                newLines.add(line);
                continue;
            }

            String key = trimmed.substring(0, eqIndex);
            if (data.containsKey(key)) {
                newLines.add(key + "=" + data.get(key));
                appliedKeys.add(key);
            } else {
                newLines.add(line);
            }
        }

        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (!appliedKeys.contains(entry.getKey())) {
                newLines.add(entry.getKey() + "=" + entry.getValue());
            }
        }

        Files.write(filePath, newLines, StandardCharsets.UTF_8);
    }

    /**
     * 将 JsonObject 写回 JSON 文件（直接覆写整个文件）。
     */
    private static void applyToJsonFile(JsonObject data, Path filePath) throws IOException {
        if (data.isEmpty()) {
            return;
        }
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        String json = gson.toJson(data);
        Files.writeString(filePath, json, StandardCharsets.UTF_8);
    }
}