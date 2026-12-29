package org.profilehub.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;

/** 仅适配原版输入签名、焦点框和行坐标。选中与折叠状态由 PreviewList 统一维护。 */
abstract class ListInput<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
    ListInput(Minecraft client, int width, int height, int top, int rowHeight) {
        super(client, width, height, top, rowHeight);
    }

    abstract boolean clickRow(double x, double y, int button);
    abstract boolean navigateKey(int key);

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return clickRow(x, y, button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return navigateKey(key) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    protected boolean isSelectedItem(int index) {
        return isFocused() && minecraft.getLastInputType().isKeyboard() && super.isSelectedItem(index);
    }

    abstract static class Row<T extends Row<T>> extends ObjectSelectionList.Entry<T> {
        abstract void draw(GuiGraphics g, int x, int y, int width, int mouseX, int mouseY, float delta);

        @Override
        public void render(GuiGraphics g, int index, int y, int x, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float delta) {
            draw(g, x, y, width, mouseX, mouseY, delta);
        }
    }
}
