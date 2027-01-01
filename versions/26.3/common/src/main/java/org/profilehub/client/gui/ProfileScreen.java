package org.profilehub.client.gui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.profilehub.client.GameApi;

/** 各界面共用原版按钮和返回行为，Esc 与取消按钮返回同一页。 */
abstract class ProfileScreen extends Screen {
    protected final Screen parent;

    protected ProfileScreen(Screen parent, String title) {
        super(Component.literal(title));
        this.parent = parent;
    }

    protected Button button(String label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(x, y, width, 20).build());
    }

    protected String fit(String text, int maxWidth) {
        return font.width(text) <= maxWidth ? text
                : font.plainSubstrByWidth(text, maxWidth - font.width("…")) + "…";
    }

    @Override
    public void onClose() {
        showScreen(parent);
    }

    protected void showScreen(Screen screen) {
        GameApi.show(minecraft, screen);
    }
}
