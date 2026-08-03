package org.profilehub.file;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 负责管理 ProfileHub 的根目录。
 *
 * 根目录位于用户主目录下的 ProfileHub 文件夹（例如 Windows 上的 C:\Users\用户名\ProfileHub），
 * 所有同步的配置文件（JSON 格式）都存储在这个目录中。
 * 这样即使切换客户端/版本，配置文件也能被统一访问。
 */
public class RootFileGenerator {
    private static final Logger LOGGER = LoggerFactory.getLogger(RootFileGenerator.class.getName());

    /** ProfileHub 根目录路径，位于用户主目录下 */
    public static final Path ROOT_PATH = Paths.get(System.getProperty("user.home"), "ProfileHub");

    /**
     * 检查根目录是否已存在。
     */
    public static boolean isRootFileExist() {
        return Files.exists(ROOT_PATH);
    }

    /**
     * 创建根目录（如果不存在）。
     */
    public static void createRootDirectory() {
        try {
            Files.createDirectories(ROOT_PATH);
            LOGGER.info("ProfileHub root directory created at: {}", ROOT_PATH);
        } catch (IOException e) {
            LOGGER.error("Failed to create ProfileHub root directory", e);
        }
    }
}