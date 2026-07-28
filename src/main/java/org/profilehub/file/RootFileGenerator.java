package org.profilehub.file;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class RootFileGenerator {
    private static final Logger LOGGER = LoggerFactory.getLogger(RootFileGenerator.class.getName());

    public static final Path ROOT_PATH = Paths.get(System.getProperty("user.home"), "ProfileHub");

    public static boolean isRootFileExist() {
        return Files.exists(ROOT_PATH);
    }

    public static void createRootDirectory() {
        try {
            Files.createDirectories(ROOT_PATH);
            LOGGER.info("ProfileHub root directory created at: {}", ROOT_PATH);
        } catch (Exception e) {
            LOGGER.error("Failed to create ProfileHub root directory", e);
        }
    }
}