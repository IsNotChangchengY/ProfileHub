package org.profilehub.importer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

import java.math.BigDecimal;
import java.util.Set;
import java.util.regex.Pattern;

import static org.profilehub.importer.SkipReason.*;

/** 按目标版本进行预览和写入复核。来源和当前值必须通过相同的校验，规范化结果仅供比较。 */
final class ProfileValidator {
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final Pattern INTEGER = Pattern.compile("-?(?:0|[1-9][0-9]*)");
    private static final Pattern NUMBER = Pattern.compile("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");
    private static final Set<String> PROTECTED = Set.of(
            "resourcePacks", "incompatibleResourcePacks", "lastServer", "version", "dataVersion");
    private static final Set<String> RECOMMENDED = Set.of(
            "lang", "showSubtitles", "autoJump", "chatOpacity", "mouseSensitivity",
            "soundCategory_master", "soundCategory_music", "soundCategory_record", "soundCategory_weather",
            "soundCategory_block", "soundCategory_hostile", "soundCategory_neutral", "soundCategory_player",
            "soundCategory_ambient", "soundCategory_voice");

    // 1.21.11 和 26.3 分别能导出 70 和 68 个键。此处仅列核对过含义、编码和值域的交集，不从导出表推导。
    private static final Set<String> VERIFIED_PRESET_KEYS = Set.of(
            "renderDistance", "simulationDistance", "gamma", "maxFps", "guiScale",
            "lang", "autoJump", "mouseSensitivity", "chatOpacity", "soundDevice",
            "soundCategory_master", "soundCategory_music", "soundCategory_record", "soundCategory_weather",
            "soundCategory_block", "soundCategory_hostile", "soundCategory_neutral", "soundCategory_player",
            "soundCategory_ambient", "soundCategory_voice");

    private ProfileValidator() {}

    static boolean protectedKey(String key) {
        return key.startsWith("key_") || PROTECTED.contains(key);
    }

    static OptionDiff.Risk risk(String key) {
        return RECOMMENDED.contains(key) ? OptionDiff.Risk.RECOMMENDED : OptionDiff.Risk.MANUAL;
    }

    record Value(String canonical, SkipReason error) {}

    private static Value invalid(SkipReason reason) {
        return new Value(null, reason);
    }

    static Value validate(String key, String text, ImportEnvironment environment) {
        if (!environment.knownTarget()) {
            return invalid(UNVERIFIED_VERSION);
        }
        if (environment.usesGraphicsPreset() && !VERIFIED_PRESET_KEYS.contains(key)) {
            return invalid("highContrast".equals(key) ? PROTECTED_KEY : UNVERIFIED_VERSION);
        }
        if (multiline(text)) {
            return invalid(INVALID_VALUE);
        }
        try {
            return switch (key) {
                case "fov" -> number(text, -1, 1);
                case "entityDistanceScaling" -> number(text, 0.5, 5);
                case "chatDelay" -> number(text, 0, 6);
                case "mouseWheelSensitivity" -> number(text, 0.01, 10);
                case "notificationDisplayTime" -> number(text, 0.5, 10);
                case "fovEffectScale", "gamma", "screenEffectScale", "darknessEffectScale",
                        "soundCategory_master", "soundCategory_music", "soundCategory_record",
                        "soundCategory_weather", "soundCategory_block", "soundCategory_hostile",
                        "soundCategory_neutral", "soundCategory_player", "soundCategory_ambient",
                        "soundCategory_voice", "chatOpacity", "chatLineSpacing", "chatHeightFocused",
                        "chatHeightUnfocused", "chatScale", "chatWidth", "textBackgroundOpacity",
                        "mouseSensitivity", "glintSpeed", "glintStrength", "damageTiltStrength" -> number(text, 0, 1);
                case "renderDistance" -> distance(text, 2, environment.maxRenderDistance());
                case "simulationDistance" -> distance(text, 5, environment.maxSimulationDistance());
                case "particles", "prioritizeChunkUpdates", "chatVisibility" -> integer(text, 0, 2);
                case "biomeBlendRadius" -> integer(text, 0, 7);
                case "mipmapLevels" -> integer(text, 0, 4);
                // 原版帧率滑块只有 1..26 乘以 10 这 26 档。
                case "maxFps" -> integer(text, 10, 260, 10);
                case "graphicsMode" -> availableInteger(key, text, 2, environment);
                case "narrator" -> availableInteger(key, text, 3, environment);
                case "guiScale" -> availableInteger(key, text, Integer.MAX_VALUE, environment);
                case "renderClouds" -> switch (text) {
                    case "\"false\"", "\"fast\"", "\"true\"" -> new Value(text, null);
                    default -> invalid(INVALID_VALUE);
                };
                case "lang" -> text.isBlank() ? invalid(INVALID_VALUE) : available(key, text, environment);
                case "soundDevice" -> {
                    // 旧配置可为裸名，1.21.5 使用 JSON 字符串。只解码一层，保留设备名中的冒号和空格。
                    String name = text.startsWith("\"") ? GSON.fromJson(text, String.class) : text;
                    yield multiline(name) ? invalid(INVALID_VALUE) : available(key, name, environment);
                }
                case "directionalAudio", "rawMouseInput", "touchscreen" ->
                        bool(text) ? available(key, text, environment) : invalid(INVALID_VALUE);
                // 1.21.5 切换该选项会启用或禁用 high_contrast 资源包，不能迁移。
                case "highContrast" -> bool(text) ? invalid(PROTECTED_KEY) : invalid(INVALID_VALUE);
                case "ao", "enableVsync", "fullscreen", "entityShadows", "forceUnicodeFont", "bobView",
                        "darkMojangStudiosBackground", "hideLightningFlashes", "showAutosaveIndicator",
                        "showSubtitles", "autoJump", "autoSuggestions", "chatColors", "chatLinks", "chatLinksPrompt",
                        "backgroundForChatOnly", "hideServerAddress", "reducedDebugInfo", "discrete_mouse_scroll",
                        "invertYMouse", "toggleCrouch", "toggleSprint", "operatorItemsTab" ->
                        bool(text) ? new Value(text, null) : invalid(INVALID_VALUE);
                default -> invalid(UNKNOWN_KEY);
            };
        } catch (NumberFormatException | JsonParseException e) {
            return invalid(INVALID_VALUE);
        }
    }

    private static boolean bool(String text) {
        return text.equals("true") || text.equals("false");
    }

    private static boolean multiline(String text) {
        return text.contains("\n") || text.contains("\r");
    }

    private static Value number(String text, double min, double max) {
        if (!NUMBER.matcher(text).matches()) {
            return invalid(INVALID_VALUE);
        }
        BigDecimal value = new BigDecimal(text);
        if (value.compareTo(BigDecimal.valueOf(min)) < 0 || value.compareTo(BigDecimal.valueOf(max)) > 0) {
            return invalid(OUT_OF_RANGE);
        }
        return new Value(value.stripTrailingZeros().toString(), null);
    }

    private static Value integer(String text, int min, int max) {
        return integer(text, min, max, 1);
    }

    private static Value integer(String text, int min, int max, int step) {
        if (!INTEGER.matcher(text).matches()) {
            return invalid(INVALID_VALUE);
        }
        int value = Integer.parseInt(text);
        if (value < min || value > max) {
            return invalid(OUT_OF_RANGE);
        }
        return (value - min) % step == 0 ? new Value(Integer.toString(value), null) : invalid(INVALID_VALUE);
    }

    private static Value distance(String text, int min, int max) {
        return max <= 0 ? invalid(UNKNOWN_CAPABILITY) : integer(text, min, Math.min(max, 32));
    }

    private static Value availableInteger(String key, String text, int max, ImportEnvironment environment) {
        Value value = integer(text, 0, max);
        if (value.error() != null || (key.equals("guiScale") && value.canonical().equals("0"))) {
            return value;
        }
        return available(key, value.canonical(), environment);
    }

    private static Value available(String key, String value, ImportEnvironment environment) {
        Set<String> values = environment.availableValues().get(key);
        if (values == null) {
            return invalid(UNKNOWN_CAPABILITY);
        }
        return values.contains(value) ? new Value(value, null) : invalid(UNAVAILABLE);
    }
}
