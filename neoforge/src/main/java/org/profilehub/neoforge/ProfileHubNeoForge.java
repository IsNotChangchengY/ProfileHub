package org.profilehub.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import org.profilehub.client.ProfileHubClient;

@Mod(value = ProfileHubClient.MOD_ID, dist = Dist.CLIENT)
public final class ProfileHubNeoForge {
    public ProfileHubNeoForge() {
        ProfileHubClient.initialize(FMLPaths.GAMEDIR.get());
    }
}
