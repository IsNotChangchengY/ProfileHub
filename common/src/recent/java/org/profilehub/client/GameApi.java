package org.profilehub.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 按目标映射编译，游戏版本仍取自运行中的客户端。 */
public final class GameApi {
    private GameApi() {}

    public static String version() {
        return SharedConstants.getCurrentVersion().name();
    }

    public static void tooltip(GuiGraphics graphics, Font font, Component text, int x, int y) {
        graphics.setTooltipForNextFrame(font, text, x, y);
    }
}
