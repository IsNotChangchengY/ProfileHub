package org.profilehub.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;

/** 每次客户端启动创建一份状态，标记只属于当前游戏实例。 */
final class FirstRunGuide {
    private static final Logger LOGGER = LoggerFactory.getLogger(FirstRunGuide.class);
    private static final int TITLE_TICKS = 40;

    private final Path marker;
    private int readyTicks;
    private boolean finished;

    FirstRunGuide(Path gameDirectory) {
        marker = gameDirectory.resolve("config").resolve("profilehub_init");
    }

    void tick(boolean titleReady, BooleanSupplier openGuide) {
        if (finished) {
            return;
        }
        if (!titleReady) {
            readyTicks = 0;
            return;
        }
        if (++readyTicks < TITLE_TICKS) {
            return;
        }

        // 其他模组拦截界面或标记写入失败时，本次启动不再抢占界面，下次启动可重试。
        finished = true;
        if (Files.isRegularFile(marker) || !openGuide.getAsBoolean()) {
            return;
        }
        try {
            Files.createDirectories(marker.getParent());
            Files.createFile(marker);
        } catch (IOException e) {
            LOGGER.warn("Failed to create ProfileHub guide marker: {}", marker, e);
        }
    }
}
