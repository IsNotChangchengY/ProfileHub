package org.profilehub.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.profilehub.client.gui.InitScreen;
import org.profilehub.file.ProfileFiles;
import org.profilehub.file.RootFileGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/** 三个加载器共用的客户端初始化入口。 */
public final class ProfileHubClient {
    public static final String MOD_ID = "profilehub";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static ProfileFiles profiles;
    private static FirstRunGuide guide;

    private ProfileHubClient() {}

    public static void initialize(Path gameDirectory) {
        profiles = new ProfileFiles(RootFileGenerator.ROOT_PATH, gameDirectory);
        guide = new FirstRunGuide(gameDirectory);
        LOGGER.info("ProfileHub client initialized");
    }

    public static ProfileFiles profiles() {
        return profiles;
    }

    /** 由平台在客户端 tick 结束时调用，等待启动流程和资源加载都结束。 */
    public static void onEndTick(Minecraft client) {
        boolean titleReady = client.screen instanceof TitleScreen && client.level == null
                && client.isGameLoadFinished() && client.getOverlay() == null;
        guide.tick(titleReady, () -> {
            var screen = new InitScreen(client.screen);
            client.setScreen(screen);
            return client.screen == screen;
        });
    }
}
