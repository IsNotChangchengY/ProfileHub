package org.profilehub.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** 详情、确认和未完成事务提示共用原版可滚动文本。 */
public class PreviewTextScreen extends ProfileScreen {
    private final Component text;
    private FittingMultiLineTextWidget content;

    public PreviewTextScreen(Screen parent, String title, String text) {
        super(parent, title);
        this.text = Component.literal(text);
    }

    @Override
    protected void init() {
        double offset = content == null ? 0 : content.scrollAmount();
        int size = Math.min(310, width - 32);
        content = addRenderableWidget(new FittingMultiLineTextWidget((width - size) / 2, 32,
                size, height - 68, text, font));
        content.setScrollAmount(offset);
        addButtons();
    }

    protected void addButtons() {
        button("返回", width / 2 - 100, height - 26, 200, this::onClose);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        double offset = content.scrollAmount();
        switch (event.key()) {
            case InputConstants.KEY_UP -> offset -= font.lineHeight;
            case InputConstants.KEY_DOWN -> offset += font.lineHeight;
            case InputConstants.KEY_PAGEUP -> offset -= content.getHeight() - 12;
            case InputConstants.KEY_PAGEDOWN -> offset += content.getHeight() - 12;
            case InputConstants.KEY_HOME -> offset = 0;
            case InputConstants.KEY_END -> offset = content.maxScrollAmount();
            default -> { return super.keyPressed(event); }
        }
        content.setScrollAmount(offset);
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, fit(title.getString(), width - 24), width / 2, 12, 0xFFFFFFFF);
    }
}
