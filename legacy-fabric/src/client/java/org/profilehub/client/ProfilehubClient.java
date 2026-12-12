package org.profilehub.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import org.profilehub.client.gui.InitScreen;
import org.profilehub.file.RootFileGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * ProfileHub 客户端的入口点。
 *
 * 负责在客户端启动时执行以下操作：
 * 1. 确保 ProfileHub 的根目录（位于用户主目录下的 ProfileHub 文件夹）存在。
 * 2. 通过标记文件检测客户端是否"首次使用"ProfileHub。
 *    如果是首次使用，则在游戏加载完成后（约 2 秒 / 40 tick 后）弹出初始引导界面 {@link InitScreen}。
 *
 * 标记文件位于 .minecraft/config/profilehub_init，用于判断是否已经展示过初始引导。
 */
public class ProfilehubClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger(ProfilehubClient.class.getName());

    /** 是否已经弹出过初始引导界面，防止重复弹出 */
    private boolean initscreen = false;

    /** 帧计数器，用于延迟弹出初始界面（等待约 40 tick ≈ 2 秒） */
    private int ticks = 0;

    @Override
    public void onInitializeClient() {
        // 确保根目录存在（Files.createDirectories 在目录已存在时不会做任何操作）
        RootFileGenerator.createRootDirectory();

        // 检查标记文件，判断是否首次使用
        Path markerFile = MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("profilehub_init");
        if (!Files.exists(markerFile)) {
            // 创建标记文件，下次启动就不会再弹出引导界面
            try {
                Files.createDirectories(markerFile.getParent());
                Files.createFile(markerFile);
            } catch (IOException e) {
                LOGGER.error("Failed to create marker file", e);
            }

            // 延迟约 2 秒后弹出初始引导界面，避免在游戏加载过程中弹出
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!initscreen) {
                    ticks++;
                    if (ticks >= 40) {
                        initscreen = true;
                        client.setScreen(new InitScreen());
                    }
                }
            });
        }

        LOGGER.info("Profilehub loaded");
    }
}