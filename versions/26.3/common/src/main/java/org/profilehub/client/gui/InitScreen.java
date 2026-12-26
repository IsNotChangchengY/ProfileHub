package org.profilehub.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** 首次引导由平台在标题界面就绪后打开。 */
public final class InitScreen extends ProfileScreen {
    public InitScreen(Screen titleScreen) {
        super(titleScreen, "ProfileHub");
    }

    @Override
    protected void init() {
        button("保存或预览配置", width / 2 - 100, height / 2 + 4, 200,
                () -> minecraft.gui.setScreen(new ProfileMenu(parent)));
        button("跳过", width / 2 - 100, height / 2 + 28, 200, this::onClose);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, height / 2 - 50, 0xFFFFFFFF);
        graphics.centeredText(font, "26.3 试验包仅支持保存和预览。", width / 2, height / 2 - 30, 0xFFFFFFFF);
        graphics.centeredText(font, "以后可从标题界面的 Profiles 按钮进入。", width / 2, height / 2 - 17, 0xFFCCCCCC);
    }
}
