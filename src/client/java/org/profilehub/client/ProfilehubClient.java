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

public class ProfilehubClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger(ProfilehubClient.class.getName());
    private boolean initscreen = false;
    private int ticks = 0;

    @Override
    public void onInitializeClient() {
        if (!RootFileGenerator.isRootFileExist()) {
            RootFileGenerator.createRootDirectory();
        }

        Path markerFile = MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("profilehub_init");
        if (!Files.exists(markerFile)) {
            try {
                Files.createDirectories(markerFile.getParent());
                Files.createFile(markerFile);
            } catch (IOException e) {
                LOGGER.error("Failed to create marker file", e);
            }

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