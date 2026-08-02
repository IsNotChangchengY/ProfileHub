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

        private Result(Map<String, String> all,
                       Map<String, String> video,
                       Map<String, String> audio,
                       Map<String, String> language,
                       Map<String, String> accessibility) {
            this.all = all;
            this.video = video;
            this.audio = audio;
            this.language = language;
            this.accessibility = accessibility;
        }
    }

    /**
     * 解析 options.txt 并返回白名单分类结果。
     *
     * @param optionsFile options.txt 的路径
     * @return 解析后的分类结果（仅包含白名单中的 key）
     * @throws IOException 如果文件读取失败
     */
    public static Result parse(Path optionsFile) throws IOException {
        // LinkedHashMap 保持 options.txt 中 key 的原始顺序，方便调试
        Map<String, String> all = new LinkedHashMap<>();

        // 文件不存在时返回空结果，避免 NPE
        if (!Files.exists(optionsFile)) {
            return emptyResult();
        }

        // 逐行读取，Files.readAllLines 会一次性把整个文件读入内存
        for (String line : Files.readAllLines(optionsFile)) {
            // 去除首尾空白字符（空格、tab 等）
            String trimmed = line.trim();
            // 跳过空行和以 # 开头的注释行
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }

            // 找到第一个冒号的位置
            // 例如 "fov:0.8" → colonIndex = 3
            int colonIndex = trimmed.indexOf(':');
            // 没有冒号的行不是有效的键值对，跳过
            if (colonIndex < 0) {
                continue;
            }

            // 冒号前是 key，冒号后是 value
            // 例如 "fov:0.8" → key="fov", value="0.8"
            String key = trimmed.substring(0, colonIndex);
            String value = trimmed.substring(colonIndex + 1);

            // 白名单过滤：只保留需要同步的 key
            if (OptionsCategory.isSyncable(key)) {
                all.put(key, value);
            }
        }

        // 解析完成后，按分类整理并返回
        return categorize(all);
    }

    /**
     * 将已解析的 key-value 按白名单分类整理。
     */
    private static Result categorize(Map<String, String> all) {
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

        return new Result(all, video, audio, language, accessibility);
    }

    /**
     * 返回空结果。
     */
    private static Result emptyResult() {
        Map<String, String> empty = Map.of();
        return new Result(empty, empty, empty, empty, empty);
    }

    /**
     * 将 Result 保存为 JSON 文件。
     *
     * JSON 格式如下：
     * {
     *   "video": { "fov": "0.8", "gamma": "1.0", ... },
     *   "audio": { "soundCategory_master": "1.0", ... },
     *   "language": { "lang": "zh_cn" },
     *   "accessibility": { "autoJump": "false", ... }
     * }
     *
     * @param result   解析结果
     * @param filePath 目标 JSON 文件路径
     * @throws IOException 如果写入失败
     */
    public static void saveToJson(Result result, Path filePath) throws IOException {
        // 创建 Gson 实例，setPrettyPrinting() 让 JSON 输出带缩进和换行，方便人眼阅读
        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        // 构建 JSON 的根对象，里面包含四个分类：video、audio、language、accessibility
        JsonObject root = new JsonObject();
        // 将每个分类的 Map<String, String> 转为 JsonObject 并添加到根对象中
        root.add("video", mapToJsonObject(result.video));
        root.add("audio", mapToJsonObject(result.audio));
        root.add("language", mapToJsonObject(result.language));
        root.add("accessibility", mapToJsonObject(result.accessibility));

        // Gson 将整个 JsonObject 树序列化为字符串
        String json = gson.toJson(root);
        // 以 UTF-8 编码写入文件，StandardCharsets.UTF_8 确保中文等字符不会乱码
        Files.writeString(filePath, json, StandardCharsets.UTF_8);
    }

    /**
     * 辅助方法：将 Map<String, String> 转换为 JsonObject。
     *
     * 例如 Map{"fov": "0.8", "gamma": "1.0"}
     *   → JsonObject{"fov": "0.8", "gamma": "1.0"}
     *
     * addProperty 会把 key 和 value 作为 JSON 字符串属性添加进去。
     */
    private static JsonObject mapToJsonObject(Map<String, String> map) {
        JsonObject obj = new JsonObject();
        // 遍历 Map 中的每一个键值对
        for (Map.Entry<String, String> entry : map.entrySet()) {
            // addProperty(key, value) 向 JSON 对象中添加一个 "key": "value" 的属性
            obj.addProperty(entry.getKey(), entry.getValue());
        }
        return obj;
    }

    /**
     * 从 JSON 文件读取配置，还原为 Result 对象。
     *
     * 读取之前 saveToJson 保存的 JSON 文件，将其中的四个分类
     * 重新解析为 Map，并组装成 Result 返回。
     *
     * @param filePath JSON 文件的路径
     * @return 解析后的 Result（仅包含 JSON 中的 key，且都在白名单范围内）
     * @throws IOException 如果文件读取失败
     */
    public static Result loadFromJson(Path filePath) throws IOException {
        // 读取整个 JSON 文件为字符串
        String json = Files.readString(filePath, StandardCharsets.UTF_8);
        // JsonParser.parseString 将字符串解析为 JsonElement，再转为 JsonObject
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        // 将四个分类的 JSON 对象分别转为 Map<String, String>
        Map<String, String> video = jsonObjectToMap(root.getAsJsonObject("video"));
        Map<String, String> audio = jsonObjectToMap(root.getAsJsonObject("audio"));
        Map<String, String> language = jsonObjectToMap(root.getAsJsonObject("language"));
        Map<String, String> accessibility = jsonObjectToMap(root.getAsJsonObject("accessibility"));

        // 将四个分类合并到 all 中，方便后续查找
        Map<String, String> all = new LinkedHashMap<>();
        all.putAll(video);
        all.putAll(audio);
        all.putAll(language);
        all.putAll(accessibility);

        return new Result(all, video, audio, language, accessibility);
    }

    /**
     * 辅助方法：将 JsonObject 转换为 Map<String, String>。
     *
     * 例如 JsonObject{"fov": "0.8", "gamma": "1.0"}
     *   → Map{"fov": "0.8", "gamma": "1.0"}
     *
     * 每个 JSON 属性的值通过 getAsString() 取出来作为 Map 的 value。
     */
    private static Map<String, String> jsonObjectToMap(JsonObject obj) {
        Map<String, String> map = new LinkedHashMap<>();
        if (obj != null) {
            // entrySet() 返回 JSON 对象中所有键值对
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                // entry.getValue() 是 JsonElement，getAsString() 取出字符串值
                map.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        return map;
    }

    /**
     * 将 Result 中的配置写回本客户端的 options.txt。
     *
     * 工作原理：
     * 1. 逐行读取现有的 options.txt
     * 2. 如果某行的 key 在 Result 中存在，则替换其 value
     * 3. 如果 Result 中有 options.txt 里不存在的 key，则追加到文件末尾
     * 4. 不在 Result 中的 key 保持原样不动
     *
     * 这样只覆盖白名单中的配置项，不会影响其他行（如注释、非白名单 key）。
     *
     * @param result     要应用的配置结果
     * @param optionsFile 本客户端 options.txt 的路径
     * @throws IOException 如果文件读写失败
     */
    public static void applyToOptions(Result result, Path optionsFile) throws IOException {
        // 读取现有 options.txt 的所有行
        List<String> lines = Files.readAllLines(optionsFile);
        // 记录哪些 key 已经被替换过了，避免重复追加
        Set<String> appliedKeys = new HashSet<>();

        // 新行列表，用于存放修改后的内容
        List<String> newLines = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            // 空行和注释行原样保留
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                newLines.add(line);
                continue;
            }

            // 解析 key:value 格式
            int colonIndex = trimmed.indexOf(':');
            if (colonIndex < 0) {
                // 不是有效键值对，原样保留
                newLines.add(line);
                continue;
            }

            // 提取 key（冒号前面的部分）
            String key = trimmed.substring(0, colonIndex);
            if (result.all.containsKey(key)) {
                // 这个 key 在加载的配置中存在，替换为新值
                newLines.add(key + ":" + result.all.get(key));
                appliedKeys.add(key);
            } else {
                // 不在加载配置中，原样保留
                newLines.add(line);
            }
        }

        // 追加 Result 中有但 options.txt 中原本没有的 key
        for (Map.Entry<String, String> entry : result.all.entrySet()) {
            if (!appliedKeys.contains(entry.getKey())) {
                newLines.add(entry.getKey() + ":" + entry.getValue());
            }
        }

        // 写回 options.txt
        Files.write(optionsFile, newLines, StandardCharsets.UTF_8);
    }
}