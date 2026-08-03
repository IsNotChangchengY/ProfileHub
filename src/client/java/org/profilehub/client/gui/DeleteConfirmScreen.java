package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.file.RootFileGenerator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class DeleteConfirmScreen extends Screen {

    private static final MutableText TITLE = Text.literal("删除配置");
    private final String profileName;

    protected DeleteConfirmScreen(String profileName) {
        super(TITLE);
        this.profileName = profileName;
    }

    @Override
    protected void init() {
        MutableText message = Text.literal("确定要删除配置 \"" + profileName + "\" 吗？此操作不可撤销！");
        int messageWidth = textRenderer.getWidth(message);
        this.addDrawableChild(new TextWidget(width / 2 - messageWidth / 2, height / 2 - 40, messageWidth, 20, message, textRenderer));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("确定删除"), button -> {
            Path targetPath = RootFileGenerator.ROOT_PATH.resolve(profileName + ".json");
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException e) {
                e.printStackTrace();
            }
            MinecraftClient.getInstance().setScreen(new ProfileMenu());
        }).dimensions(width / 2 - 90, height / 2 + 10, 80, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("取消"), button -> {
            MinecraftClient.getInstance().setScreen(new SubMenu(profileName));
        }).dimensions(width / 2 + 10, height / 2 + 10, 80, 20).build());
    }
}