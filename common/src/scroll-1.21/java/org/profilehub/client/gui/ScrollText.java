package org.profilehub.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.network.chat.Component;

/** 原版滚动文本及列表的版本差异只在此处处理。 */
final class ScrollText extends FittingMultiLineTextWidget {
    ScrollText(int x, int y, int width, int height, Component text, Font font) {
        super(x, y, width, height, text, font);
    }

    double offset() {
        return scrollAmount();
    }

    void scrollTo(double offset) {
        setScrollAmount(offset);
    }

    int endOffset() {
        return getMaxScrollAmount();
    }

    static void refresh(PreviewList list) {
        list.clampScrollAmount();
    }
}
