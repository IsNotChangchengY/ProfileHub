package org.profilehub.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;
import org.profilehub.client.gui.ProfileMenu;
import org.profilehub.parser.OptionsParser;

import java.io.IOException;

public class InitScreen extends Screen {

    public InitScreen() {
        super(Text.literal("Profilehub"));
    }

    @Override
    protected void init() {
        this.addDrawableChild(ButtonWidget.builder(Text.literal("保存/加载客户端的 Profile"), button -> {
            OptionsParser.Result result;
            try {
                result = OptionsParser.parse(MinecraftClient.getInstance().runDirectory.toPath().resolve("options.txt"));
            } catch (IOException e) {
                e.printStackTrace();
                return;
            }
            this.close();
            MinecraftClient.getInstance().setScreen(new ProfileMenu(result));
        }).dimensions(this.width / 2 - 100, this.height / 2 + 3, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("跳过"), button -> {
            this.close();
            System.out.println("Skip");
        }).dimensions(this.width / 2 - 100, this.height / 2 + 36, 200, 20).build());

        this.addDrawableChild(new TextWidget(width / 2 - 100, height / 2 - 100, 200, 20, Text.literal("Profilehub"), textRenderer));
        Text text = Text.literal("检测到您第一次在此客户端使用Profilehub，是否快速同步配置？");
        int width1 = textRenderer.getWidth(text);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height / 2 - 60, width1, 20, text, textRenderer));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        this.renderBackground(context, mouseX, mouseY, deltaTicks);
        super.render(context, mouseX, mouseY, deltaTicks);
    }
}