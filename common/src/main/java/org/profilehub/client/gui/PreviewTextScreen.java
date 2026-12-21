package org.profilehub.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 长值、确认清单与错误说明共用原版可滚动文本。 */
public class PreviewTextScreen extends ProfileScreen {
    private final Component text;
    private FittingMultiLineTextWidget content;
    private MultiLineLabel label;

    public PreviewTextScreen(Screen parent, String title, String text) {
        super(parent, title);
        this.text = Component.literal(text);
    }

    @Override
    protected void init() {
        double offset = content == null ? 0 : content.scrollAmount();
        int size = Math.min(310, width - 32);
        label = MultiLineLabel.create(font, text, size);
        if (label.getLineCount() * 15 <= height - 68) {
            content = null;
        } else {
            content = addRenderableWidget(new FittingMultiLineTextWidget((width - size) / 2, 32,
                    size, height - 68, text, font));
            content.setScrollAmount(offset);
        }
        addButtons();
    }

    protected void addButtons() {
        button(parent instanceof ImportPreviewScreen ? "返回预览" : "返回", width / 2 - 100, height - 26, 200, this::onClose);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (content == null) {
            return super.keyPressed(key, scan, modifiers);
        }
        double offset = content.scrollAmount();
        switch (key) {
            case InputConstants.KEY_UP -> offset -= font.lineHeight;
            case InputConstants.KEY_DOWN -> offset += font.lineHeight;
            case InputConstants.KEY_PAGEUP -> offset -= content.getHeight() - 12;
            case InputConstants.KEY_PAGEDOWN -> offset += content.getHeight() - 12;
            case InputConstants.KEY_HOME -> offset = 0;
            case InputConstants.KEY_END -> offset = content.maxScrollAmount();
            default -> { return super.keyPressed(key, scan, modifiers); }
        }
        content.setScrollAmount(offset);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFFFF);
        if (content == null) {
            label.renderCentered(g, width / 2, (height - label.getLineCount() * 15) / 2, 15, 0xFFFFFFFF);
        }
    }
}
