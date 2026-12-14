package org.profilehub.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.profilehub.client.ProfileHubClient;

public final class ProfileHubFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ProfileHubClient.initialize(FabricLoader.getInstance().getGameDir());
    }
}
