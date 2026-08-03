package org.profilehub.client.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.file.RootFileGenerator;
import org.profilehub.parser.OptionsParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 单个配置的详情页。
 *
 * 在 {@link ProfileMenu} 中点击某个配置后，会进入此界面，
 * 展示该配置中的所有选项（按分类整理），并提供以下操作：
 * - "加载配置"：将配置写入本地 options.txt 和模组配置文件，然后跳转到 {@link RestartConfirmScreen}
 * - "返回"：回到 {@link ProfileMenu} 主菜单
 * - "删除配置"：进入 {@link DeleteConfirmScreen} 确认删除
 *
 * 配置内容以分类标题（灰色）和键值对（白色）的形式展示，
 * 支持鼠标滚轮上下滚动浏览。
 */
public class SubMenu extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger(SubMenu.class.getName());

    private final String profileName;

    /** 用于渲染的配置显示行（包含分类标题和键值对） */
    private List<String> displayLines = new ArrayList<>();

    /** 当前滚动偏移量（行数） */
    private int scrollOffset;

    /** 内容显示区域的上下边界和左边界 */
    private int contentTop;
    private int contentBottom;
    private int contentLeft;

    public SubMenu(String profileName) {
        super(Text.literal("SubMenu"));
        this.profileName = profileName;
    }

    @Override
    protected void init() {
        scrollOffset = 0;

        // 显示区域根据窗口高度动态计算，约占屏幕高度的 35%
        int displayHeight = Math.max(60, height * 35 / 100);
        contentTop = height / 2 - displayHeight / 2;
        contentBottom = height / 2 + displayHeight / 2;

        // 从 JSON 文件加载配置
        Path sourcePath = RootFileGenerator.ROOT_PATH.resolve(profileName + ".json");
        try {
            OptionsParser.Result result = OptionsParser.loadFromJson(sourcePath);
            displayLines = buildDisplayLines(result);
        } catch (IOException e) {
            LOGGER.error("Failed to load profile: {}", profileName, e);
            displayLines = new ArrayList<>();
            displayLines.add("无法加载配置");
        }

        // 计算显示内容的最大宽度，用于居中
        int maxWidth = 0;
        for (String line : displayLines) {
            String displayText = line.startsWith("§7") ? line.substring(2) : line;
            int w = textRenderer.getWidth(displayText);
            if (w > maxWidth) {
                maxWidth = w;
            }
        }
        contentLeft = Math.max(10, (width - maxWidth) / 2);

        // 标题：显示当前配置名称
        MutableText text = Text.literal("已选择配置： " + profileName);
        int width1 = textRenderer.getWidth(text);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height / 2 - 80, width1, 20, text, textRenderer));

        // Minecraft 运行目录的 Path 对象，按钮回调中需要使用
        Path runDir = MinecraftClient.getInstance().runDirectory.toPath();

        // 加载配置按钮：将配置写入本地 options.txt 及模组配置文件
        this.addDrawableChild(ButtonWidget.builder(Text.literal("加载配置"), button -> {
            try {
                OptionsParser.Result loadedResult = OptionsParser.loadFromJson(sourcePath);
                OptionsParser.applyToOptions(loadedResult, runDir.resolve("options.txt"));
            } catch (IOException e) {
                LOGGER.error("Failed to apply profile: {}", profileName, e);
            }
            MinecraftClient.getInstance().setScreen(new RestartConfirmScreen());
        }).dimensions(width / 2 - 140, height / 2 + 50, 80, 20).build());

        // 返回按钮
        this.addDrawableChild(ButtonWidget.builder(Text.literal("返回"), button -> MinecraftClient.getInstance().setScreen(new ProfileMenu())).dimensions(width / 2 - 40, height / 2 + 50, 80, 20).build());

        // 删除配置按钮
        this.addDrawableChild(ButtonWidget.builder(Text.literal("删除配置"), button -> MinecraftClient.getInstance().setScreen(new DeleteConfirmScreen(profileName))).dimensions(width / 2 + 60, height / 2 + 50, 80, 20).build());

        super.init();
    }

    /**
     * 将 {@link OptionsParser.Result} 转换为用于显示的文本行列表。
     * 每个分类以灰色标题开头，后面跟键值对。
     */
    private List<String> buildDisplayLines(OptionsParser.Result result) {
        List<String> lines = new ArrayList<>();

        addCategory(lines, "视频设置", result.video);
        addCategory(lines, "音频设置", result.audio);
        addCategory(lines, "语言", result.language);
        addCategory(lines, "无障碍", result.accessibility);
        addJsonCategory(lines, "Sodium 选项", result.sodium);
        addJsonCategory(lines, "Sodium Extra 选项", result.sodiumExtra);
        addJsonCategory(lines, "ModMenu 选项", result.modmenu);

        return lines;
    }

    /**
     * 将 Map 类型的分类添加到显示行列表中。
     * 以 "§7" 开头的行会在渲染时显示为灰色，表示分类标题。
     */
    private void addCategory(List<String> lines, String title, Map<String, String> entries) {
        if (entries.isEmpty()) {
            return;
        }
        lines.add("§7--- " + title + " ---");
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            lines.add(entry.getKey() + ": " + entry.getValue());
        }
    }

    /**
     * 将 JsonObject 类型的分类（如 Sodium 选项）添加到显示行列表中。
     */
    private void addJsonCategory(List<String> lines, String title, JsonObject json) {
        if (json.isEmpty()) {
            return;
        }
        lines.add("§7--- " + title + " ---");
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String value;
            if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isString()) {
                value = entry.getValue().getAsString();
            } else {
                value = entry.getValue().toString();
            }
            lines.add(entry.getKey() + ": " + value);
        }
    }

    /**
     * 渲染配置内容。
     * 分类标题用灰色（0xFFAAAAAA）显示，键值对用白色（0xFFFFFFFF）显示。
     * 根据 scrollOffset 只渲染可见范围内的行，超出范围的内容会被裁剪。
     */
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        int lineHeight = textRenderer.fontHeight + 2;
        int visibleLines = (contentBottom - contentTop) / lineHeight;

        for (int i = scrollOffset; i < displayLines.size() && i < scrollOffset + visibleLines; i++) {
            int y = contentTop + (i - scrollOffset) * lineHeight;
            if (y + lineHeight > contentBottom) {
                break;
            }
            String line = displayLines.get(i);
            if (line.startsWith("§7")) {
                // 分类标题：灰色
                context.drawTextWithShadow(textRenderer, line.substring(2), contentLeft, y, 0xFFAAAAAA);
            } else {
                // 键值对：白色，超出宽度则裁剪
                int maxTextWidth = width - contentLeft * 2;
                String displayText = textRenderer.trimToWidth(line, maxTextWidth);
                context.drawTextWithShadow(textRenderer, displayText, contentLeft, y, 0xFFFFFFFF);
            }
        }
    }

    /**
     * 处理鼠标滚轮事件，实现配置内容的上下滚动。
     * scrollOffset 会被限制在 0 到 maxScroll 之间，防止越界。
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int lineHeight = textRenderer.fontHeight + 2;
        int visibleLines = (contentBottom - contentTop) / lineHeight;
        int maxScroll = Math.max(0, displayLines.size() - visibleLines);

        // verticalAmount 为正表示向上滚动，scrollOffset 减少则内容向上移动
        scrollOffset = Math.max(0, Math.min(scrollOffset - (int) verticalAmount, maxScroll));
        return true;
    }
}