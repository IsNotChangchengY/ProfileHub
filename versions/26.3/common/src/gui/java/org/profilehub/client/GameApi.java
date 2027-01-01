package org.profilehub.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** 26.2 起由 Gui 管理当前界面与覆盖层。 */
public final class GameApi {
    private GameApi() {}

    public static Screen current(Minecraft client) {
        return client.gui.screen();
    }

    public static boolean hasOverlay(Minecraft client) {
        return client.gui.overlay() != null;
    }

    public static void show(Minecraft client, Screen screen) {
        client.gui.setScreen(screen);
    }
}
