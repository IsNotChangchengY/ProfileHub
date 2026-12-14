package org.profilehub.file;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 同一用户的所有实例共享配置目录。引导标记由各实例单独管理。 */
public final class RootFileGenerator {
    private static final Logger LOGGER = LoggerFactory.getLogger(RootFileGenerator.class);
    public static final Path ROOT_PATH = Path.of(System.getProperty("user.home"), "ProfileHub");

    private RootFileGenerator() {}

    public static void createRootDirectory() {
        createRootDirectory(ROOT_PATH);
    }

    static void createRootDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
            LOGGER.info("ProfileHub root directory ready at: {}", directory);
        } catch (IOException e) {
            LOGGER.error("Failed to create ProfileHub root directory: {}", directory, e);
        }
    }
}
