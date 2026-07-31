package org.profilehub.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;

public class ProfileMenu extends Screen {
    public ProfileMenu() {
        super(Text.literal("Profile Menu"));
    }

    @Override
    protected void init() {
        //TODO:主界面元素
        this.addDrawableChild(new TextWidget(width / 2 - 100, height / 2, 200, 20, Text.literal("Profile Menu"), textRenderer));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
    }
}
