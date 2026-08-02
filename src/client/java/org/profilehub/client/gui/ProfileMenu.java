package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.file.RootFileGenerator;
import org.profilehub.parser.OptionsParser;

import java.io.IOException;
import java.nio.file.Path;

public class ProfileMenu extends Screen {
    private final OptionsParser.Result result;
    private TextFieldWidget fileNameField;

    public ProfileMenu(OptionsParser.Result result) {
        super(Text.literal("Profile Menu"));
        this.result = result;
    }

    @Override
    protected void init() {
        // 保存按钮：将当前客户端的 options 配置保存为 JSON 文件
        this.addDrawableChild(ButtonWidget.builder(Text.literal("保存该客户端的配置"), button -> {
            String fileName = fileNameField.getText().trim();
            if (fileName.isEmpty()) {
                return;
            }

            Path targetPath = RootFileGenerator.ROOT_PATH.resolve(fileName + ".json");
            try {
                OptionsParser.saveToJson(result, targetPath);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).dimensions(10, 10, 120, 20).build());

        // 加载按钮：从 JSON 文件读取配置，写入本客户端的 options.txt
        this.addDrawableChild(ButtonWidget.builder(Text.literal("加载配置"), button -> {
            String fileName = fileNameField.getText().trim();
            if (fileName.isEmpty()) {
                return;
            }

            Path sourcePath = RootFileGenerator.ROOT_PATH.resolve(fileName + ".json");
            try {
                // 第一步：从 JSON 文件读取配置
                OptionsParser.Result loadedResult = OptionsParser.loadFromJson(sourcePath);
                // 第二步：将读取到的配置写入本客户端的 options.txt
                Path optionsPath = MinecraftClient.getInstance().runDirectory.toPath().resolve("options.txt");
                OptionsParser.applyToOptions(loadedResult, optionsPath);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).dimensions(10, 35, 120, 20).build());

        MutableText literal = Text.literal("选择要覆盖本客户端options的配置");
        int width1 = textRenderer.getWidth(literal);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height - 30, width1, 20, literal, textRenderer));

        fileNameField = new TextFieldWidget(textRenderer, 140, 10, 120, 20, Text.literal("配置名称"));
        this.addDrawableChild(fileNameField);
    }
}