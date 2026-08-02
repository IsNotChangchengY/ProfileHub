package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.file.RootFileGenerator;
import org.profilehub.parser.OptionsParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class SubMenu extends Screen {
    private final String profileName;

    public SubMenu(String profileName) {
        super(Text.literal("SubMenu"));
        this.profileName = profileName;
    }

    @Override
    protected void init() {
        MutableText text = Text.literal("已选择配置： " + profileName);
        int width1 = textRenderer.getWidth(text);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height / 2 - 80, width1, 20, text, textRenderer));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("加载配置"), button -> {
            Path sourcePath = RootFileGenerator.ROOT_PATH.resolve(profileName + ".json");
            try {
                OptionsParser.Result loadedResult = OptionsParser.loadFromJson(sourcePath);
                Path optionsPath = MinecraftClient.getInstance().runDirectory.toPath().resolve("options.txt");
                OptionsParser.applyToOptions(loadedResult, optionsPath);
            } catch (IOException e) {
                e.printStackTrace();
            }
            MinecraftClient.getInstance().setScreen(new RestartConfirmScreen());
        }).dimensions(width / 2 - 140, height / 2 + 50, 80, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("删除配置"), button -> {
            Path targetPath = RootFileGenerator.ROOT_PATH.resolve(profileName + ".json");
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException e) {
                e.printStackTrace();
            }
            try {
                OptionsParser.Result result = OptionsParser.parse(MinecraftClient.getInstance().runDirectory.toPath().resolve("options.txt"));
                MinecraftClient.getInstance().setScreen(new ProfileMenu(result));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

        }).dimensions(width / 2 + 60, height / 2 + 50, 80, 20).build());
        super.init();
    }
}