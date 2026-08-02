package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

public class RestartConfirmScreen extends Screen {

    private static final MutableText TITLE = Text.literal("重启客户端");
    private static final MutableText MESSAGE = Text.literal("配置已加载，是否现在重启客户端？");

    protected RestartConfirmScreen() {
        super(TITLE);
    }

    @Override
    protected void init() {
        int messageWidth = textRenderer.getWidth(MESSAGE);
        this.addDrawableChild(new TextWidget(width / 2 - messageWidth / 2, height / 2 - 40, messageWidth, 20, MESSAGE, textRenderer));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("确定"), button -> {
            MinecraftClient.getInstance().scheduleStop();
        }).dimensions(width / 2 - 90, height / 2 + 10, 80, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("取消"), button -> {
            this.close();
        }).dimensions(width / 2 + 10, height / 2 + 10, 80, 20).build());
    }
}