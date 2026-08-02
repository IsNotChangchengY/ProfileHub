package org.profilehub.client.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.parser.OptionsParser;

public class ProfileMenu extends Screen {
    private final OptionsParser.Result result;

    public ProfileMenu(OptionsParser.Result result) {
        super(Text.literal("Profile Menu"));
        this.result = result;
    }

    @Override
    protected void init() {
        //TODO:主界面元素
        this.addDrawableChild(ButtonWidget.builder(Text.literal("保存该客户端的配置"), button -> {
            //TODO:保存配置
        }).dimensions(10, 10, 120, 20).build());

        MutableText literal = Text.literal("选择要覆盖本客户端options的配置");
        int width1 = textRenderer.getWidth(literal);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height - 30, width1, 20, literal, textRenderer));

        TextFieldWidget textFieldWidget = new TextFieldWidget(textRenderer, 140, 10, 120, 20, Text.literal("配置名称"));
        this.addDrawableChild(textFieldWidget);
    }
}