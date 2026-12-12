package org.profilehub.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 三个加载器共用的客户端初始化入口。 */
public final class ProfileHubClient {
    public static final String MOD_ID = "profilehub";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private ProfileHubClient() {}

    public static void initialize() {
        LOGGER.info("ProfileHub client initialized");
    }

    public static void onTitleScreenReady(int guiWidth) {
        LOGGER.debug("ProfileHub title screen ready, GUI width: {}", guiWidth);
    }
}
