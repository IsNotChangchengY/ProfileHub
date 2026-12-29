package org.profilehub.client.gui;

import net.minecraft.client.gui.screens.Screen;

abstract class TextInputScreen extends ProfileScreen {
    TextInputScreen(Screen parent, String title) {
        super(parent, title);
    }

    abstract boolean scrollKey(int key);

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return scrollKey(key) || super.keyPressed(key, scan, modifiers);
    }
}
