package org.profilehub.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.profilehub.client.ProfileHubClient;

public final class ProfileHubFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        var loader = FabricLoader.getInstance();
        ProfileHubClient.initialize(loader.getGameDir(), "fabric", loader::isModLoaded,
                id -> loader.getModContainer(id).map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse(""),
                () -> ClientTickEvents.END_CLIENT_TICK.register(ProfileHubClient::onEndTick));
    }
}
