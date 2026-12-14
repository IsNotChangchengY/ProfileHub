package org.profilehub.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

final class RestartConfirmScreen extends ProfileScreen {
    RestartConfirmScreen(Screen titleScreen) {
        super(titleScreen, "配置已加载");
    }

    @Override
    protected void init() {
        button("退出游戏", width / 2 - 102, height / 2 + 10, 100, minecraft::stop);
        button("稍后退出", width / 2 + 2, height / 2 + 10, 100, this::onClose);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 38, 0xFFFFFFFF);
        graphics.drawCenteredString(font, "请退出游戏，再从启动器手动启动以应用设置。", width / 2, height / 2 - 16, 0xFFFFFFFF);
    }
}
