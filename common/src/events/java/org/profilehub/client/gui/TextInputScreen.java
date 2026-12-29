package org.profilehub.client.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

abstract class TextInputScreen extends ProfileScreen {
    TextInputScreen(Screen parent, String title) {
        super(parent, title);
    }

    abstract boolean scrollKey(int key);

    @Override
    public boolean keyPressed(KeyEvent event) {
        return scrollKey(event.key()) || super.keyPressed(event);
    }
}
