package org.profilehub.client.gui;

import com.google.gson.JsonElement;
import org.profilehub.importer.Comparison;
import org.profilehub.importer.DiffStatus;
import org.profilehub.importer.OptionDiff;
import org.profilehub.importer.SkipReason;
import org.profilehub.parser.OptionsCategory;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/** 表格可缩写，详情始终保留原始类型、值和所有冲突项。 */
final class PreviewText {
    private PreviewText() {}

    static String error(Comparison.FileError error) {
        return switch (error) {
            case UNREADABLE_PROFILE -> "无法读取配置文件，请检查路径和权限。";
            case INVALID_PROFILE -> "配置损坏或分类格式错误。";
            case EMPTY_PROFILE -> "配置为空，没有可预览的设置。";
            case UNREADABLE_OPTIONS -> "无法读取当前实例的 options.txt。";
        };
    }

    static String reason(SkipReason reason) {
        return switch (reason) {
            case UNKNOWN_CATEGORY -> "未知分类";
            case UNKNOWN_KEY -> "未知字段";
            case PROTECTED_KEY -> "保留本地设置";
            case WRONG_CATEGORY -> "字段分类错误";
            case DUPLICATE_SOURCE -> "来源键或分类重复";
            case DUPLICATE_TARGET -> "目标键重复";
            case MISSING_TARGET -> "目标缺少此键";
            case TYPE_MISMATCH -> "字段类型不符";
            case INVALID_VALUE -> "值或编码无效";
            case OUT_OF_RANGE -> "超出允许范围";
            case UNKNOWN_CAPABILITY -> "无法验证设备或环境";
            case UNAVAILABLE -> "本机不支持该值";
            case GRAPHICS_PRESET -> "需确认本地图形预设为自定义";
            case UNVERIFIED_VERSION -> "版本或规则未验证";
            case MOD_NOT_INSTALLED -> "未安装模组";
            case MISSING_MOD_FILE -> "缺少模组配置文件";
            case INVALID_MOD_FILE -> "模组配置损坏或不可读";
            case STRUCTURE_MISMATCH -> "配置结构不匹配";
        };
    }

    static String category(String name) {
        return switch (name) {
            case "video" -> "视频";
            case "audio" -> "音频";
            case "language" -> "语言";
            case "accessibility" -> "辅助功能";
            case "sodium" -> "Sodium";
            case "sodium_extra" -> "Sodium Extra";
            case "modmenu" -> "Mod Menu";
            default -> "未知分类 · " + name;
        };
    }

    static String name(OptionDiff diff) {
        String path = String.join(" › ", diff.path());
        if (diff.status() != DiffStatus.UNSUPPORTED) {
            switch (diff.category()) {
                case "sodium": return "区块构建线程";
                case "sodium_extra": return "水动画";
                case "modmenu": return "紧凑列表";
            }
        }
        if (!diff.category().equals(OptionsCategory.categorize(path))) {
            return path.isEmpty() ? diff.category() : path;
        }
        return switch (path) {
            case "lang" -> "语言";
            case "renderDistance" -> "视距";
            case "simulationDistance" -> "模拟距离";
            case "enableVsync" -> "垂直同步";
            case "maxFps" -> "帧率上限";
            case "graphicsMode" -> "图像品质";
            case "guiScale" -> "界面缩放";
            case "gamma" -> "亮度";
            case "fov" -> "视野";
            case "fovEffectScale" -> "视野变化幅度";
            case "entityDistanceScaling" -> "实体渲染距离";
            case "ao" -> "平滑光照";
            case "particles" -> "粒子效果";
            case "fullscreen" -> "全屏";
            case "entityShadows" -> "实体阴影";
            case "renderClouds" -> "云";
            case "forceUnicodeFont" -> "强制 Unicode 字体";
            case "bobView" -> "视角摇晃";
            case "biomeBlendRadius" -> "生物群系混合半径";
            case "mipmapLevels" -> "多级渐远纹理";
            case "screenEffectScale" -> "扭曲效果";
            case "darknessEffectScale" -> "黑暗效果";
            case "darkMojangStudiosBackground" -> "深色加载画面";
            case "hideLightningFlashes" -> "隐藏闪电闪光";
            case "prioritizeChunkUpdates" -> "区块更新优先级";
            case "showAutosaveIndicator" -> "自动保存提示";
            case "soundDevice" -> "音频设备";
            case "soundCategory_master" -> "主音量";
            case "soundCategory_music" -> "音乐音量";
            case "soundCategory_record" -> "唱片和音符盒";
            case "soundCategory_weather" -> "天气音量";
            case "soundCategory_block" -> "方块音量";
            case "soundCategory_hostile" -> "敌对生物音量";
            case "soundCategory_neutral" -> "友好生物音量";
            case "soundCategory_player" -> "玩家音量";
            case "soundCategory_ambient" -> "环境音量";
            case "soundCategory_voice" -> "语音音量";
            case "showSubtitles" -> "显示字幕";
            case "directionalAudio" -> "定向音频";
            case "narrator" -> "朗读者";
            case "autoJump" -> "自动跳跃";
            case "autoSuggestions" -> "命令建议";
            case "chatColors" -> "聊天颜色";
            case "chatLinks" -> "聊天链接";
            case "chatLinksPrompt" -> "打开链接前确认";
            case "chatVisibility" -> "聊天可见性";
            case "chatLineSpacing" -> "聊天行距";
            case "chatHeightFocused" -> "聊天高度（打开）";
            case "chatHeightUnfocused" -> "聊天高度（关闭）";
            case "chatScale" -> "聊天缩放";
            case "chatWidth" -> "聊天宽度";
            case "chatDelay" -> "聊天延迟";
            case "textBackgroundOpacity" -> "文字背景不透明度";
            case "backgroundForChatOnly" -> "仅聊天显示背景";
            case "hideServerAddress" -> "隐藏服务器地址";
            case "reducedDebugInfo" -> "精简调试信息";
            case "mouseSensitivity" -> "鼠标灵敏度";
            case "mouseWheelSensitivity" -> "滚轮灵敏度";
            case "discrete_mouse_scroll" -> "独立滚动";
            case "rawMouseInput" -> "原始鼠标输入";
            case "invertYMouse" -> "反转鼠标";
            case "touchscreen" -> "触屏模式";
            case "toggleCrouch" -> "切换潜行";
            case "toggleSprint" -> "切换疾跑";
            case "highContrast" -> "高对比度";
            case "glintSpeed" -> "附魔光效速度";
            case "glintStrength" -> "附魔光效强度";
            case "damageTiltStrength" -> "受伤视角倾斜";
            case "notificationDisplayTime" -> "通知显示时长";
            case "operatorItemsTab" -> "管理员物品栏";
            case "chatOpacity" -> "聊天不透明度";
            default -> path;
        };
    }

    static String value(OptionDiff diff, JsonElement value) {
        String text = value.getAsString();
        if (diff.category().equals("sodium") && text.equals("0")) {
            return "自动";
        }
        if (diff.category().equals("audio") && diff.path().getFirst().startsWith("soundCategory_")) {
            BigDecimal percent = new BigDecimal(text).scaleByPowerOfTen(2).stripTrailingZeros();
            return (percent.scale() > 12 ? percent.toString() : percent.toPlainString()) + "%";
        }
        return switch (text) {
            case "true" -> "开";
            case "false" -> "关";
            case "", "\"\"" -> "默认";
            default -> text;
        };
    }

    static String change(OptionDiff diff) {
        return switch (diff.status()) {
            case CHANGED -> value(diff, diff.currentValue()) + " → " + value(diff, diff.profileValue());
            case UNCHANGED -> "相同 (" + value(diff, diff.currentValue()) + ")";
            case UNSUPPORTED -> "跳过 · " + reason(diff.skipReason());
        };
    }

    static String details(OptionDiff diff) {
        String current = diff.currentValues().stream().map(JsonElement::toString).collect(Collectors.joining("、"));
        String state = switch (diff.status()) {
            case CHANGED -> diff.defaultSelected() ? "推荐选择" : "手动选择";
            case UNCHANGED -> "相同，保留当前值";
            case UNSUPPORTED -> "跳过 · " + reason(diff.skipReason());
        };
        return category(diff.category()) + "  /  " + String.join(" › ", diff.path()) + "\n" + state
                + "\n当前值  " + (current.isEmpty() ? "—" : current) + "\n配置值  " + diff.profileValue();
    }

    static String review(List<OptionDiff> selected) {
        return selected.stream().map(diff -> category(diff.category()) + " / " + name(diff)
                + "    " + change(diff)).collect(Collectors.joining("\n"));
    }
}
