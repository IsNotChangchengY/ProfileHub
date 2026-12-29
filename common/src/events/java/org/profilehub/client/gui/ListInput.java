package org.profilehub.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** 仅适配原版输入签名、焦点框和行坐标。选中与折叠状态由 PreviewList 统一维护。 */
abstract class ListInput<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
    ListInput(Minecraft client, int width, int height, int top, int rowHeight) {
        super(client, width, height, top, rowHeight);
    }

    abstract boolean clickRow(double x, double y, int button);
    abstract boolean navigateKey(int key);

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return clickRow(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return navigateKey(event.key()) || super.keyPressed(event);
    }

    @Override
    protected void renderSelection(GuiGraphics g, E entry, int color) {
        if (isFocused() && minecraft.getLastInputType().isKeyboard()) {
            super.renderSelection(g, entry, color);
        }
    }

    abstract static class Row<T extends Row<T>> extends ObjectSelectionList.Entry<T> {
        abstract void draw(GuiGraphics g, int x, int y, int width, int mouseX, int mouseY, float delta);

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            draw(g, getContentX(), getContentY(), getContentWidth(), mouseX, mouseY, delta);
        }
    }
}
