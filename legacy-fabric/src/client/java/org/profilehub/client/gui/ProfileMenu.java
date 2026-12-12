package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.file.RootFileGenerator;
import org.profilehub.parser.OptionsParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * ProfileHub 的主菜单界面。
 *
 * 功能：
 * - 上方提供输入框和"保存"按钮，可将当前客户端的 options 配置保存为 JSON 文件
 * - 中间区域以网格形式列出了所有已保存的配置，点击即可进入该配置的详情页 {@link SubMenu}
 * - 底部提供"返回"按钮，关闭当前界面
 */
public class ProfileMenu extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileMenu.class.getName());

    private TextFieldWidget fileNameField;

    // 按钮展示区域的边框坐标和尺寸
    private static final int BOX_X = 10;
    private static final int BOX_Y = 40;
    private static final int BOX_PADDING = 5;
    private static final int BOX_BOTTOM_MARGIN = 40;
    private int boxWidth;
    private int boxHeight;

    public ProfileMenu() {
        super(Text.literal("Profile Menu"));
    }

    @Override
    protected void init() {
        // Minecraft 运行目录的 Path 对象，多次使用故提取为变量
        Path runDir = MinecraftClient.getInstance().runDirectory.toPath();

        // 保存按钮：点击时才读取当前客户端的 options 配置并保存为 JSON 文件
        this.addDrawableChild(ButtonWidget.builder(Text.literal("保存该客户端的配置"), button -> {
            String fileName = fileNameField.getText().trim();
            if (fileName.isEmpty()) {
                return;
            }

            Path targetPath = RootFileGenerator.ROOT_PATH.resolve(fileName + ".json");
            try {
                OptionsParser.Result result = OptionsParser.parse(runDir.resolve("options.txt"));
                OptionsParser.saveToJson(result, targetPath);
                MinecraftClient.getInstance().setScreen(new ProfileMenu());
            } catch (IOException e) {
                LOGGER.error("Failed to save profile", e);
            }
        }).dimensions(10, 10, 120, 20).build());

        // 配置名称输入框
        fileNameField = new TextFieldWidget(textRenderer, 140, 10, 120, 20, Text.literal("配置名称"));
        fileNameField.setPlaceholder(Text.literal("配置名称"));
        this.addDrawableChild(fileNameField);

        // 扫描 ROOT_PATH 目录下所有 .json 文件，按字母顺序排列
        List<String> profiles = new ArrayList<>();
        if (Files.exists(RootFileGenerator.ROOT_PATH)) {
            try (Stream<Path> stream = Files.list(RootFileGenerator.ROOT_PATH)) {
                profiles = stream
                        .filter(Files::isRegularFile)
                        .map(p -> p.getFileName().toString())
                        .filter(name -> name.endsWith(".json"))
                        .map(name -> name.substring(0, name.length() - 5))
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .toList();
            } catch (IOException e) {
                LOGGER.error("Failed to scan profile directory", e);
            }
        }

        // 计算按钮展示区域的尺寸
        boxWidth = width - BOX_X * 2;
        boxHeight = height - BOX_Y - BOX_BOTTOM_MARGIN;

        // 在框内以网格形式整齐排列配置按钮
        int buttonWidth = 80;
        int buttonHeight = 20;
        int gapX = 4;
        int gapY = 4;
        int innerWidth = boxWidth - BOX_PADDING * 2;
        int columns = Math.max(1, (innerWidth + gapX) / (buttonWidth + gapX));

        for (int i = 0; i < profiles.size(); i++) {
            String profileName = profiles.get(i);
            int col = i % columns;
            int row = i / columns;
            int x = BOX_X + BOX_PADDING + col * (buttonWidth + gapX);
            int y = BOX_Y + BOX_PADDING + row * (buttonHeight + gapY);

            this.addDrawableChild(ButtonWidget.builder(Text.literal(profileName), button -> MinecraftClient.getInstance().setScreen(new SubMenu(profileName))).dimensions(x, y, buttonWidth, buttonHeight).build());
        }

        MutableText literal = Text.literal("选择要覆盖本客户端options的配置");
        int width1 = textRenderer.getWidth(literal);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height - 30, width1, 20, literal, textRenderer));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("← 返回"), button -> this.close()).dimensions(10, height - 30, 60, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        // 绘制按钮区域的边框
        context.drawBorder(BOX_X, BOX_Y, boxWidth, boxHeight, 0xFFFFFFFF);
    }
}