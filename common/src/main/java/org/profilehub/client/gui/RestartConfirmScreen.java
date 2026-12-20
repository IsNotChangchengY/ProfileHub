package org.profilehub.client.gui;

import net.minecraft.client.gui.GuiGraphics;

final class RestartConfirmScreen extends ProfileScreen {
    private final SubMenu details;

    RestartConfirmScreen(SubMenu details) {
        super(details, "全量加载配置并退出游戏？");
        this.details = details;
    }

    @Override
    protected void init() {
        button("应用并退出", width / 2 - 102, height / 2 + 10, 100, details::applyAndExit);
        button("取消", width / 2 + 2, height / 2 + 10, 100, this::onClose);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 38, 0xFFFFFFFF);
        graphics.drawCenteredString(font, "将覆盖对应设置和整份模组配置，忽略预览勾选。", width / 2, height / 2 - 23, 0xFFFFCC88);
        graphics.drawCenteredString(font, "请从启动器重新启动游戏。", width / 2, height / 2 - 9, 0xFFFFFFFF);
    }
}
