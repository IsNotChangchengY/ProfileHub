package org.profilehub.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** 长值、确认清单与错误说明共用原版可滚动文本。 */
public class PreviewTextScreen extends TextInputScreen {
    private final Component text;
    private ScrollText content;
    private List<FormattedCharSequence> lines;

    public PreviewTextScreen(Screen parent, String title, String text) {
        super(parent, title);
        this.text = Component.literal(text);
    }

    @Override
    protected void init() {
        double offset = content == null ? 0 : content.offset();
        int size = Math.min(310, width - 32);
        lines = font.split(text, size);
        if (lines.size() * 15 <= height - 68) {
            content = null;
        } else {
            content = addRenderableWidget(new ScrollText((width - size) / 2, 32,
                    size, height - 68, text, font));
            content.scrollTo(offset);
        }
        addButtons();
    }

    protected void addButtons() {
        button(parent instanceof ImportPreviewScreen ? "返回预览" : "返回", width / 2 - 100, height - 26, 200, this::onClose);
    }

    @Override
    boolean scrollKey(int key) {
        if (content == null) {
            return false;
        }
        double offset = content.offset();
        switch (key) {
            case InputConstants.KEY_UP -> offset -= font.lineHeight;
            case InputConstants.KEY_DOWN -> offset += font.lineHeight;
            case InputConstants.KEY_PAGEUP -> offset -= content.getHeight() - 12;
            case InputConstants.KEY_PAGEDOWN -> offset += content.getHeight() - 12;
            case InputConstants.KEY_HOME -> offset = 0;
            case InputConstants.KEY_END -> offset = content.endOffset();
            default -> { return false; }
        }
        content.scrollTo(offset);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFFFF);
        if (content == null) {
            int y = (height - lines.size() * 15) / 2;
            for (var line : lines) {
                g.drawCenteredString(font, line, width / 2, y, 0xFFFFFFFF);
                y += 15;
            }
        }
    }
}
