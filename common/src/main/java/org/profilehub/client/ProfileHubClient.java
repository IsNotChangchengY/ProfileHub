package org.profilehub.client;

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

    private ProfileHubClient() {}

    public static void initialize(Path gameDirectory) {
        profiles = new ProfileFiles(RootFileGenerator.ROOT_PATH, gameDirectory);
        LOGGER.info("ProfileHub client initialized");
    }

    public static ProfileFiles profiles() {
        return profiles;
    }
}
