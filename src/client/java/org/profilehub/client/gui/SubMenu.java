package org.profilehub.client.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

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
        this.addDrawableChild(new TextWidget(width / 2, height / 2 - 120, width1, 20, text, textRenderer));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("加载配置"), button -> {//TODO:加载配置逻辑
            this.close();
        }).dimensions(width / 2 - 140, height / 2 + 90, 80, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("删除配置"), button -> {//TODO:删除配置逻辑
            this.close();
        }).dimensions(width / 2 + 60, height / 2 + 90, 80, 20).build());
        super.init();
    }
}
