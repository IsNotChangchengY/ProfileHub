package org.profilehub.forge;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.profilehub.client.ProfileHubClient;

@Mod(ProfileHubClient.MOD_ID)
public final class ProfileHubForge {
    public ProfileHubForge() {
        if (FMLEnvironment.dist.isClient()) {
            ProfileHubClient.initialize(FMLPaths.GAMEDIR.get());
        }
    }
}
