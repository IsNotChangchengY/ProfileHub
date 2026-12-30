package org.profilehub.client.gui;

import net.minecraft.client.gui.components.Button;
import org.profilehub.client.ProfileHubClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** 只接受预览时的摘要。失败后回到原预览，不自动改用同名文件的新摘要。 */
final class DeleteConfirmScreen extends PreviewTextScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeleteConfirmScreen.class);
    private final String name;
    private final String sourceHash;
    private Button cancel;

    DeleteConfirmScreen(ImportPreviewScreen preview, String name, String sourceHash) {
        super(preview, "删除配置", "确定删除「" + name + "」吗？\n\n所有实例都将失去这份配置，删除后无法恢复。");
        this.name = name;
        this.sourceHash = sourceHash;
    }

    @Override
    protected void addButtons() {
        cancel = button("取消", width / 2 - 102, height - 26, 100, this::onClose);
        button("确定删除", width / 2 + 2, height - 26, 100, this::delete);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(cancel);
    }

    private void delete() {
        try {
            ProfileHubClient.profiles().delete(name, sourceHash);
            parent.onClose();
        } catch (IOException e) {
            LOGGER.error("Failed to delete profile: {}", name, e);
            showScreen(new PreviewTextScreen(parent, "删除失败", "文件已变化或不可访问。请返回列表重新核对。"));
        }
    }
}
