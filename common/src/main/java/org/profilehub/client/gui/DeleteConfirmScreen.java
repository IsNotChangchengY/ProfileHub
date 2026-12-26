package org.profilehub.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import org.profilehub.client.ProfileHubClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

final class DeleteConfirmScreen extends ProfileScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeleteConfirmScreen.class);
    private final String name;
    private final String sourceHash;
    private boolean failed;

    DeleteConfirmScreen(ProfileScreen details, String name, String sourceHash) {
        super(details, "删除配置");
        this.name = name;
        this.sourceHash = sourceHash;
    }

    @Override
    protected void init() {
        button("确定删除", width / 2 - 102, height / 2 + 10, 100, this::delete).active = !failed;
        button("取消", width / 2 + 2, height / 2 + 10, 100, this::onClose);
    }

    private void delete() {
        try {
            ProfileHubClient.profiles().delete(name, sourceHash);
            parent.onClose();
        } catch (IOException e) {
            LOGGER.error("Failed to delete profile: {}", name, e);
            failed = true;
            rebuildWidgets();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, "确定删除「" + fit(name, width - 108) + "」吗？", width / 2,
                height / 2 - 38, 0xFFFFFFFF);
        graphics.drawCenteredString(font, "所有实例都将失去这份配置，删除后无法恢复。", width / 2,
                height / 2 - 16, 0xFFFFAA55);
        if (failed) {
            graphics.drawCenteredString(font, "删除失败，文件已变化或不可访问。请返回列表重新核对。", width / 2, height / 2 + 42, 0xFFFF7777);
        }
    }
}
