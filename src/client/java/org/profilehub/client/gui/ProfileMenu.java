package org.profilehub.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.parser.OptionsParser;

import java.util.Map;

public class ProfileMenu extends Screen {
    private final OptionsParser.Result result;

    public ProfileMenu(OptionsParser.Result result) {
        super(Text.literal("Profile Menu"));
        this.result = result;
    }

    @Override
    protected void init() {
        //TODO:主界面元素
        Map<String, String> video = this.result.video;
        MutableText literal = Text.literal(video.toString());
        int width1 = textRenderer.getWidth(literal);
        this.addDrawableChild(new TextWidget(width / 2 - width1 / 2, height / 2, width1, 20, literal, textRenderer));

    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
    }
}