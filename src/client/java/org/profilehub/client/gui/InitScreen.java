package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 首次使用 ProfileHub 时弹出的引导界面。
 *
 * 当客户端首次安装 ProfileHub 时，会在游戏加载完成后弹出此界面，
 * 提示用户可以选择：
 * - "保存/加载配置"：进入 {@link ProfileMenu} 主菜单
 * - "跳过"：关闭引导界面，不进行任何操作
 *
 * 此界面只会在首次使用时出现一次，之后不会再弹出。
 */
public class InitScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger(InitScreen.class.getName());

    public InitScreen() {
        super(Text.literal("Profilehub"));
    }

    @Override
    protected void init() {
        // 进入主菜单
        this.addDrawableChild(ButtonWidget.builder(Text.literal("保存/加载配置"), button -> {
            this.close();
            MinecraftClient.getInstance().setScreen(new ProfileMenu());
        }).dimensions(this.width / 2 - 100, this.height / 2 + 3, 200, 20).build());

        // 跳过引导
        this.addDrawableChild(ButtonWidget.builder(Text.literal("跳过"), button -> {
            this.close();
            LOGGER.info("User skipped the initial setup");
        }).dimensions(this.width / 2 - 100, this.height / 2 + 36, 200, 20).build());

        // 标题
        this.addDrawableChild(new TextWidget(width / 2 - 100, height / 2 - 100, 200, 20, Text.literal("Profilehub"), textRenderer));

        // 说明文字
        Text text = Text.literal("您是第一次在此客户端使用Profilehub，是否快速应用/保存options以便将来更快速地进行游戏？");
        int width1 = textRenderer.getWidth(text);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height / 2 - 60, width1, 20, text, textRenderer));
    }
}