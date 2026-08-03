package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.profilehub.file.RootFileGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 删除配置的确认界面。
 *
 * 在 {@link SubMenu} 中点击"删除配置"后会跳转到此界面，
 * 要求用户二次确认是否真的要删除该配置。
 * - "确定删除"：删除对应的 JSON 文件，然后返回 {@link ProfileMenu}
 * - "取消"：返回 {@link SubMenu}，不进行任何操作
 */
public class DeleteConfirmScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeleteConfirmScreen.class.getName());

    private static final MutableText TITLE = Text.literal("删除配置");
    private final String profileName;

    protected DeleteConfirmScreen(String profileName) {
        super(TITLE);
        this.profileName = profileName;
    }

    @Override
    protected void init() {
        // 确认提示文字
        MutableText message = Text.literal("确定要删除配置 \"" + profileName + "\" 吗？此操作不可撤销！");
        int messageWidth = textRenderer.getWidth(message);
        this.addDrawableChild(new TextWidget(width / 2 - messageWidth / 2, height / 2 - 40, messageWidth, 20, message, textRenderer));

        // 确定删除：删除文件后返回主菜单
        this.addDrawableChild(ButtonWidget.builder(Text.literal("确定删除"), button -> {
            Path targetPath = RootFileGenerator.ROOT_PATH.resolve(profileName + ".json");
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException e) {
                LOGGER.error("Failed to delete profile: {}", profileName, e);
            }
            MinecraftClient.getInstance().setScreen(new ProfileMenu());
        }).dimensions(width / 2 - 90, height / 2 + 10, 80, 20).build());

        // 取消：返回配置详情页
        this.addDrawableChild(ButtonWidget.builder(Text.literal("取消"), button -> MinecraftClient.getInstance().setScreen(new SubMenu(profileName))).dimensions(width / 2 + 10, height / 2 + 10, 80, 20).build());
    }
}