package org.profilehub.neoforge;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.profilehub.client.ProfileHubClient;

@Mod(value = ProfileHubClient.MOD_ID, dist = Dist.CLIENT)
public final class ProfileHubNeoForge {
    public ProfileHubNeoForge() {
        ProfileHubClient.initialize(FMLPaths.GAMEDIR.get(), "neoforge", ModList.get()::isLoaded,
                id -> ModList.get().getModContainerById(id)
                        .map(mod -> mod.getModInfo().getVersion().toString()).orElse(""),
                () -> NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
                        ProfileHubClient.onEndTick(Minecraft.getInstance())));
    }
}
