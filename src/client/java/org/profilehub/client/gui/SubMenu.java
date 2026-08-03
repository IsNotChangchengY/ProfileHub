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

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SubMenu extends Screen {
    private final String profileName;
    private List<String> displayLines = new ArrayList<>();
    private int scrollOffset;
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
        contentTop = height / 2 - 55;
        contentBottom = height / 2 + 35;

        Path sourcePath = RootFileGenerator.ROOT_PATH.resolve(profileName + ".json");
        try {
            OptionsParser.Result result = OptionsParser.loadFromJson(sourcePath);
            displayLines = buildDisplayLines(result);
        } catch (IOException e) {
            displayLines = new ArrayList<>();
            displayLines.add("无法加载配置");
        }

        int maxWidth = 0;
        for (String line : displayLines) {
            String displayText = line.startsWith("§7") ? line.substring(2) : line;
            int w = textRenderer.getWidth(displayText);
            if (w > maxWidth) {
                maxWidth = w;
            }
        }
        contentLeft = Math.max(10, (width - maxWidth) / 2);

        MutableText text = Text.literal("已选择配置： " + profileName);
        int width1 = textRenderer.getWidth(text);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height / 2 - 80, width1, 20, text, textRenderer));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("加载配置"), button -> {
            try {
                OptionsParser.Result loadedResult = OptionsParser.loadFromJson(sourcePath);
                Path optionsPath = MinecraftClient.getInstance().runDirectory.toPath().resolve("options.txt");
                OptionsParser.applyToOptions(loadedResult, optionsPath);
            } catch (IOException e) {
                e.printStackTrace();
            }
            MinecraftClient.getInstance().setScreen(new RestartConfirmScreen());
        }).dimensions(width / 2 - 140, height / 2 + 50, 80, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("返回"), button -> MinecraftClient.getInstance().setScreen(new ProfileMenu())).dimensions(width / 2 - 40, height / 2 + 50, 80, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("删除配置"), button -> MinecraftClient.getInstance().setScreen(new DeleteConfirmScreen(profileName))).dimensions(width / 2 + 60, height / 2 + 50, 80, 20).build());
        super.init();
    }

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

    private void addCategory(List<String> lines, String title, Map<String, String> entries) {
        if (entries.isEmpty()) {
            return;
        }
        lines.add("§7--- " + title + " ---");
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            lines.add(entry.getKey() + ": " + entry.getValue());
        }
    }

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
                context.drawTextWithShadow(textRenderer, line.substring(2), contentLeft, y, 0xFFAAAAAA);
            } else {
                int maxTextWidth = width - contentLeft * 2;
                String displayText = textRenderer.trimToWidth(line, maxTextWidth);
                context.drawTextWithShadow(textRenderer, displayText, contentLeft, y, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int lineHeight = textRenderer.fontHeight + 2;
        int visibleLines = (contentBottom - contentTop) / lineHeight;
        int maxScroll = Math.max(0, displayLines.size() - visibleLines);
        scrollOffset = Math.max(0, Math.min(scrollOffset - (int) verticalAmount, maxScroll));
        return true;
    }
}