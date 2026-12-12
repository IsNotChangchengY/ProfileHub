package org.profilehub.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

/**
 * 重启确认界面。
 *
 * 在 {@link SubMenu} 中点击"加载配置"后，配置会被写入本地 options.txt 文件，
 * 但 Minecraft 需要重启才能使新配置生效。
 * 此界面询问用户是否现在重启客户端：
 * - "确定"：调用 {@link MinecraftClient#scheduleStop()} 关闭客户端
 * - "取消"：关闭此界面，返回游戏（配置将在下次启动时生效）
 */
public class RestartConfirmScreen extends Screen {

    private static final MutableText TITLE = Text.literal("重启客户端");
    private static final MutableText MESSAGE = Text.literal("配置已加载，是否现在重启客户端？");

    protected RestartConfirmScreen() {
        super(TITLE);
    }

    @Override
    protected void init() {
        // 提示文字
        int messageWidth = textRenderer.getWidth(MESSAGE);
        this.addDrawableChild(new TextWidget(width / 2 - messageWidth / 2, height / 2 - 40, messageWidth, 20, MESSAGE, textRenderer));

        // 确定：关闭客户端
        this.addDrawableChild(ButtonWidget.builder(Text.literal("确定"), button -> MinecraftClient.getInstance().scheduleStop()).dimensions(width / 2 - 90, height / 2 + 10, 80, 20).build());

        // 取消：返回游戏
        this.addDrawableChild(ButtonWidget.builder(Text.literal("取消"), button -> this.close()).dimensions(width / 2 + 10, height / 2 + 10, 80, 20).build());
    }
}